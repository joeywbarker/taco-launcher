package com.pockettaco.salsa

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.content.pm.ApplicationInfo
import android.graphics.Bitmap
import android.util.LruCache
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap

/**
 * The apps drawer data layer, shared by Taco mode and the full-screen home.
 * One background load reads every launchable app once (label, Android category,
 * system flag, install date); icons load lazily into a bitmap cache as they
 * scroll into view, so opening Apps never freezes. Package installs and
 * removals refresh the list live. The category, sort, search and
 * favorites/hidden rules below are pure functions so they can be unit tested.
 */

/** Drawer categories. Favorites and All are tabs, not categories an app belongs to. */
enum class AppCategory(val label: String, val icon: String) {
    EMULATORS("Emulators", "🎮"),
    GAMES("Games", "🕹"),
    MEDIA("Media", "🎬"),
    SOCIAL("Social", "👥"),
    COMMUNICATION("Communication", "💬"),
    TOOLS("Tools", "🧰"),
    SYSTEM("System", "⚙"),
    OTHER("Other", "▦"),
}

/** The chips across the top of the drawer, in order. L and R step through these. */
enum class AppTab(val label: String, val icon: String, val category: AppCategory?) {
    ALL("All", "☰", null),
    FAVORITES("Favorites", "★", null),
    EMULATORS("Emulators", "🎮", AppCategory.EMULATORS),
    GAMES("Games", "🕹", AppCategory.GAMES),
    MEDIA("Media", "🎬", AppCategory.MEDIA),
    SOCIAL("Social", "👥", AppCategory.SOCIAL),
    COMMUNICATION("Chat", "💬", AppCategory.COMMUNICATION),
    TOOLS("Tools", "🧰", AppCategory.TOOLS),
    SYSTEM("System", "⚙", AppCategory.SYSTEM),
    OTHER("Other", "▦", AppCategory.OTHER),
}

/** How the drawer arranges its apps. Select cycles these inside the drawer. */
enum class AppDrawerView(val label: String) { GRID("Grid"), LIST("List"), COMPACT("Compact") }

/** Drawer sort orders. Usage comes from Taco Launcher's own launch counts. */
enum class AppSort(val label: String) {
    NAME("Name"), RECENT("Recently used"), MOST_USED("Most used"), INSTALLED("Recently installed"),
}

/** One launchable app, as read from the phone. Icons are loaded separately, on demand. */
data class AppInfo(
    val label: String,
    val pkg: String,
    /** Android's own category (ApplicationInfo.CATEGORY_*), or -1 when it has none. */
    val androidCategory: Int = -1,
    val isSystem: Boolean = false,
    val isEmulator: Boolean = false,
    val firstInstall: Long = 0L,
)

/** What you have done to your apps: favorites, hidden, category picks, renames, usage. */
data class AppPrefs(
    val favorites: Set<String> = emptySet(),
    val hidden: Set<String> = emptySet(),
    val overrides: Map<String, AppCategory> = emptyMap(),
    val renames: Map<String, String> = emptyMap(),
    val launchCounts: Map<String, Int> = emptyMap(),
    val lastLaunched: Map<String, Long> = emptyMap(),
)

/** One app ready to draw: display name, final category and your marks on it. */
data class AppItem(
    val info: AppInfo,
    val displayLabel: String,
    val category: AppCategory,
    val favorite: Boolean,
    val hidden: Boolean,
    val launchCount: Int,
    val lastLaunched: Long,
) {
    val pkg: String get() = info.pkg
}

// Android ApplicationInfo category values, named here so the mapping stays pure
// and testable without the Android SDK on the test classpath.
const val ANDROID_CATEGORY_UNDEFINED = -1
const val ANDROID_CATEGORY_GAME = 0
const val ANDROID_CATEGORY_AUDIO = 1
const val ANDROID_CATEGORY_VIDEO = 2
const val ANDROID_CATEGORY_IMAGE = 3
const val ANDROID_CATEGORY_SOCIAL = 4
const val ANDROID_CATEGORY_NEWS = 5
const val ANDROID_CATEGORY_MAPS = 6
const val ANDROID_CATEGORY_PRODUCTIVITY = 7
const val ANDROID_CATEGORY_ACCESSIBILITY = 8

/**
 * Apps Android files under Social (or nowhere) that are really for talking to
 * people. Matched on package name fragments, kept short and obvious.
 */
private val COMMUNICATION_HINTS = listOf(
    "whatsapp", "telegram", "signal", "messenger", "messages", "messaging",
    "gmail", "android.gm", "outlook", "protonmail", "thunderbird", "dialer", "contacts",
    "viber", "skype", "zoom", "teams", "slack", "element", "threema",
)

/**
 * Which drawer category an app lands in. Your own pick wins, then emulator
 * detection, then chat apps Android misfiles, then Android's own category,
 * then system apps, then Other.
 */
fun appCategoryFor(info: AppInfo, override: AppCategory?): AppCategory {
    if (override != null) return override
    if (info.isEmulator) return AppCategory.EMULATORS
    val pkg = info.pkg.lowercase()
    if (COMMUNICATION_HINTS.any { it in pkg }) return AppCategory.COMMUNICATION
    return when (info.androidCategory) {
        ANDROID_CATEGORY_GAME -> AppCategory.GAMES
        ANDROID_CATEGORY_AUDIO, ANDROID_CATEGORY_VIDEO, ANDROID_CATEGORY_IMAGE -> AppCategory.MEDIA
        ANDROID_CATEGORY_SOCIAL -> AppCategory.SOCIAL
        ANDROID_CATEGORY_NEWS, ANDROID_CATEGORY_MAPS,
        ANDROID_CATEGORY_PRODUCTIVITY, ANDROID_CATEGORY_ACCESSIBILITY -> AppCategory.TOOLS
        else -> if (info.isSystem) AppCategory.SYSTEM else AppCategory.OTHER
    }
}

/** Every app with your marks applied, before tab, search and sort filtering. */
fun appItems(apps: List<AppInfo>, prefs: AppPrefs): List<AppItem> = apps.map { info ->
    AppItem(
        info = info,
        displayLabel = prefs.renames[info.pkg]?.takeIf { it.isNotBlank() } ?: info.label,
        category = appCategoryFor(info, prefs.overrides[info.pkg]),
        favorite = info.pkg in prefs.favorites,
        hidden = info.pkg in prefs.hidden,
        launchCount = prefs.launchCounts[info.pkg] ?: 0,
        lastLaunched = prefs.lastLaunched[info.pkg] ?: 0L,
    )
}

/** Search matches every word against the shown name, the real name and the package. */
fun appMatches(item: AppItem, query: String): Boolean {
    val words = query.trim().lowercase().split(' ').filter { it.isNotEmpty() }
    if (words.isEmpty()) return true
    val hay = (item.displayLabel + " " + item.info.label + " " + item.pkg + " " +
        item.category.label).lowercase()
    return words.all { it in hay }
}

/** Sorts drawer items. Name breaks every tie so the order never jumps around. */
fun sortApps(items: List<AppItem>, sort: AppSort): List<AppItem> {
    val byName = compareBy<AppItem> { it.displayLabel.lowercase() }.thenBy { it.pkg }
    return when (sort) {
        AppSort.NAME -> items.sortedWith(byName)
        AppSort.RECENT -> items.sortedWith(
            compareByDescending<AppItem> { it.lastLaunched }.then(byName))
        AppSort.MOST_USED -> items.sortedWith(
            compareByDescending<AppItem> { it.launchCount }
                .thenByDescending { it.lastLaunched }.then(byName))
        AppSort.INSTALLED -> items.sortedWith(
            compareByDescending<AppItem> { it.info.firstInstall }.then(byName))
    }
}

/**
 * The apps one drawer tab shows: hidden apps stay out unless asked for, search
 * narrows within the tab, and a search from All or Favorites looks everywhere
 * visible so nobody has to guess which category an app was filed under.
 */
fun visibleApps(
    items: List<AppItem>,
    tab: AppTab,
    query: String,
    sort: AppSort,
    showHidden: Boolean,
): List<AppItem> {
    val searching = query.isNotBlank()
    val inTab = items.filter { item ->
        (showHidden || !item.hidden) &&
            when {
                searching && (tab == AppTab.ALL || tab == AppTab.FAVORITES) -> true
                tab == AppTab.ALL -> true
                tab == AppTab.FAVORITES -> item.favorite
                else -> item.category == tab.category
            }
    }
    return sortApps(inTab.filter { appMatches(it, query) }, sort)
}

/** How many apps each tab holds, for the counts on the chips. */
fun appTabCounts(items: List<AppItem>, showHidden: Boolean): Map<AppTab, Int> {
    val shown = items.filter { showHidden || !it.hidden }
    return AppTab.entries.associateWith { tab ->
        when (tab) {
            AppTab.ALL -> shown.size
            AppTab.FAVORITES -> shown.count { it.favorite }
            else -> shown.count { it.category == tab.category }
        }
    }
}

/** L and R move between tabs, wrapping at both ends. */
fun nextAppTab(current: AppTab, direction: Int): AppTab {
    val tabs = AppTab.entries
    return tabs[(tabs.indexOf(current) + direction).mod(tabs.size)]
}

/** Favorite apps in drawer order, for the pinned row and the home dock. */
fun favoriteApps(items: List<AppItem>): List<AppItem> =
    sortApps(items.filter { it.favorite && !it.hidden }, AppSort.NAME)

/** Apps you opened from Taco Launcher lately, newest first. */
fun recentApps(items: List<AppItem>, limit: Int = 12): List<AppItem> =
    items.filter { it.lastLaunched > 0 && !it.hidden }
        .sortedByDescending { it.lastLaunched }.take(limit)

/**
 * Your app marks, saved on the phone. Reading [version] in the UI redraws the
 * drawer and home dock the moment anything changes.
 */
object AppStore {
    private var prefs: SharedPreferences? = null
    val version = mutableIntStateOf(0)

    fun init(context: Context) {
        if (prefs == null) {
            prefs = context.applicationContext.getSharedPreferences("taco_apps", Context.MODE_PRIVATE)
        }
    }

    private fun p(): SharedPreferences = prefs!!
    private fun changed() { version.intValue++ }

    /** A snapshot of every mark, for the pure filtering functions. */
    fun snapshot(): AppPrefs {
        version.intValue // registers a read so the screen updates on change
        val all = p().all
        fun prefixed(prefix: String) = all.entries
            .filter { it.key.startsWith(prefix) }
            .associate { it.key.removePrefix(prefix) to it.value }
        return AppPrefs(
            favorites = p().getStringSet("favorites", emptySet())?.toSet() ?: emptySet(),
            hidden = p().getStringSet("hidden", emptySet())?.toSet() ?: emptySet(),
            overrides = prefixed("cat_").mapNotNull { (pkg, v) ->
                (v as? String)?.let { name ->
                    AppCategory.entries.firstOrNull { it.name == name }?.let { pkg to it }
                }
            }.toMap(),
            renames = prefixed("name_").mapNotNull { (pkg, v) ->
                (v as? String)?.takeIf { it.isNotBlank() }?.let { pkg to it }
            }.toMap(),
            launchCounts = prefixed("count_").mapNotNull { (pkg, v) ->
                (v as? Int)?.let { pkg to it }
            }.toMap(),
            lastLaunched = prefixed("last_").mapNotNull { (pkg, v) ->
                (v as? Long)?.let { pkg to it }
            }.toMap(),
        )
    }

    fun isFavorite(pkg: String): Boolean {
        version.intValue
        return pkg in (p().getStringSet("favorites", emptySet()) ?: emptySet())
    }

    /** Stars or unstars an app. Returns true when it is now a favorite. */
    fun toggleFavorite(pkg: String): Boolean {
        val now = (p().getStringSet("favorites", emptySet())?.toSet() ?: emptySet())
        val next = if (pkg in now) now - pkg else now + pkg
        p().edit().putStringSet("favorites", next).apply(); changed()
        return pkg in next
    }

    fun setHidden(pkg: String, hidden: Boolean) {
        val now = (p().getStringSet("hidden", emptySet())?.toSet() ?: emptySet())
        p().edit().putStringSet("hidden", if (hidden) now + pkg else now - pkg).apply(); changed()
    }

    /** Your category pick for one app, or null to go back to automatic. */
    fun setCategory(pkg: String, category: AppCategory?) {
        val ed = p().edit()
        if (category == null) ed.remove("cat_$pkg") else ed.putString("cat_$pkg", category.name)
        ed.apply(); changed()
    }

    /** The name you gave one app in the drawer, or null for its real name. */
    fun setRename(pkg: String, name: String?) {
        val clean = name?.trim()?.takeIf { it.isNotEmpty() }
        val ed = p().edit()
        if (clean == null) ed.remove("name_$pkg") else ed.putString("name_$pkg", clean)
        ed.apply(); changed()
    }

    /** Counts one launch from Taco Launcher, for Recently used and Most used. */
    fun recordLaunch(pkg: String) {
        val count = p().getInt("count_$pkg", 0) + 1
        p().edit().putInt("count_$pkg", count)
            .putLong("last_$pkg", System.currentTimeMillis()).apply(); changed()
    }

    /** The tab the drawer was left on, so it opens where you left it. */
    var lastTab: AppTab
        get() {
            version.intValue
            return AppTab.entries.firstOrNull { it.name == p().getString("tab", null) } ?: AppTab.ALL
        }
        set(v) { p().edit().putString("tab", v.name).apply() }
}

/**
 * Every app with a home-screen icon. Slow with hundreds of apps: call off the
 * main thread. Emulators are marked from the known-emulator detection so the
 * drawer and the game menus agree on what an emulator is.
 */
fun loadApps(context: Context): List<AppInfo> {
    val pm = context.packageManager
    val emulatorPkgs = runCatching { installedEmulators(context).map { it.pkg }.toSet() }
        .getOrDefault(emptySet())
    val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
    return pm.queryIntentActivities(intent, 0)
        .filter { it.activityInfo.packageName != context.packageName }
        .distinctBy { it.activityInfo.packageName }
        .map { info ->
            val pkg = info.activityInfo.packageName
            val app = info.activityInfo.applicationInfo
            AppInfo(
                label = info.loadLabel(pm).toString(),
                pkg = pkg,
                androidCategory = app?.category ?: ANDROID_CATEGORY_UNDEFINED,
                isSystem = app != null && (app.flags and ApplicationInfo.FLAG_SYSTEM) != 0,
                isEmulator = pkg in emulatorPkgs,
                firstInstall = runCatching { pm.getPackageInfo(pkg, 0).firstInstallTime }
                    .getOrDefault(0L),
            )
        }
        .sortedBy { it.label.lowercase() }
}

/**
 * The phone's app list, kept between visits and shared by every screen that
 * shows apps. It loads in the background at startup, refreshes when Android
 * says a package was installed, removed or replaced, and the UI reads [apps]
 * as Compose state so a refresh redraws on its own. Icons are cached as
 * bitmaps, loaded one at a time as they scroll into view.
 */
object AppCache {
    /** Null until the first load lands. */
    val apps = mutableStateOf<List<AppInfo>?>(null)
    val loading = mutableStateOf(false)

    private val iconCache = LruCache<String, ImageBitmap>(160)
    @Volatile private var watching = false
    @Volatile private var refreshing = false

    /** Reads the list again. Slow: call off the main thread. */
    fun refresh(context: Context): List<AppInfo> {
        val fresh = loadApps(context.applicationContext)
        apps.value = fresh
        return fresh
    }

    /** Loads in the background if needed, and starts watching for package changes. */
    fun warmUp(context: Context) {
        AppStore.init(context)
        watchPackages(context.applicationContext)
        if (apps.value != null || refreshing) return
        refreshInBackground(context)
    }

    fun refreshInBackground(context: Context) {
        if (refreshing) return
        refreshing = true
        loading.value = true
        val app = context.applicationContext
        Thread {
            runCatching { refresh(app) }
            refreshing = false
            loading.value = false
        }.apply { priority = Thread.MIN_PRIORITY; isDaemon = true }.start()
    }

    private fun watchPackages(app: Context) {
        if (watching) return
        watching = true
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context, i: Intent) {
                i.data?.schemeSpecificPart?.let { iconCache.remove(it) }
                refreshInBackground(app)
            }
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addAction(Intent.ACTION_PACKAGE_REPLACED)
            addAction(Intent.ACTION_PACKAGE_CHANGED)
            addDataScheme("package")
        }
        runCatching {
            if (android.os.Build.VERSION.SDK_INT >= 33) {
                app.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
            } else {
                @Suppress("UnspecifiedRegisterReceiverFlag")
                app.registerReceiver(receiver, filter)
            }
        }
    }

    /**
     * One app's real icon as a bitmap, from the cache when it is there.
     * Loading an icon can be slow, so call off the main thread. Null means the
     * icon could not be read and the letter tile stands in.
     */
    fun iconBitmap(context: Context, pkg: String, sizePx: Int = 144): ImageBitmap? {
        iconCache.get(pkg)?.let { return it }
        val bmp = runCatching {
            val drawable = context.packageManager.getApplicationIcon(pkg)
            drawable.toBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888).asImageBitmap()
        }.getOrNull() ?: return null
        iconCache.put(pkg, bmp)
        return bmp
    }

    /** The cached icon only, never loads. For drawing without waiting. */
    fun cachedIcon(pkg: String): ImageBitmap? = iconCache.get(pkg)
}

/** Opens an app full screen (the no-Taco home). Counts the launch for sorting. */
fun openApp(context: Context, pkg: String) {
    AppStore.init(context)
    context.packageManager.getLaunchIntentForPackage(pkg)?.let {
        AppStore.recordLaunch(pkg)
        context.startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}

/**
 * Opens any app (browser, music, settings...) from the Taco menu. While the Taco is on it opens
 * as a pop-up window filling the screen above the Taco Line; phones that don't allow pop-up
 * windows open it full screen instead.
 */
fun openAppAboveTaco(activity: MainActivity, pkg: String) {
    AppStore.init(activity)
    activity.packageManager.getLaunchIntentForPackage(pkg)?.let {
        AppStore.recordLaunch(pkg)
        openSystemScreen(activity, it)
    }
}

/** Android's own app info page for one app. */
fun openAppInfo(activity: MainActivity, pkg: String, aboveTaco: Boolean) {
    val intent = Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
        .setData(android.net.Uri.parse("package:$pkg"))
    if (aboveTaco) openSystemScreen(activity, intent)
    else runCatching {
        activity.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}

/** Android's uninstall prompt for one app. System apps simply refuse there. */
fun uninstallApp(activity: MainActivity, pkg: String, aboveTaco: Boolean) {
    val intent = Intent(Intent.ACTION_DELETE).setData(android.net.Uri.parse("package:$pkg"))
    if (aboveTaco) openSystemScreen(activity, intent)
    else runCatching {
        activity.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}

/**
 * Whether this phone lets apps open in a pop-up window, which is how Taco Launcher keeps
 * other apps above the Taco Line. Samsung phones do; most others need Android's
 * "Enable freeform windows" switch (Developer options) turned on once.
 */
fun canUsePopupWindows(context: android.content.Context): Boolean {
    if (android.os.Build.MANUFACTURER.equals("samsung", ignoreCase = true)) return true
    if (context.packageManager.hasSystemFeature(android.content.pm.PackageManager.FEATURE_FREEFORM_WINDOW_MANAGEMENT)) return true
    return runCatching {
        android.provider.Settings.Global.getInt(context.contentResolver, "enable_freeform_support", 0) != 0
    }.getOrDefault(false)
}

/** Plain-words steps for phones that need the pop-up window switch turned on. */
const val POPUP_WINDOWS_HOWTO =
    "This phone needs one switch turned on so apps can open above the Taco instead of full screen. " +
        "Do this once, before clipping the Taco on: Settings → About phone → tap \"Build number\" 7 times. " +
        "Then in Developer options turn on \"Enable freeform windows\" and \"Force activities to be resizable\", " +
        "and restart the phone."

/** Opens Developer options, or About phone if Developer options isn't switched on yet. */
fun openPopupWindowsSetting(activity: MainActivity) {
    val dev = Intent(android.provider.Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)
    val about = Intent(android.provider.Settings.ACTION_DEVICE_INFO_SETTINGS)
    val devOn = runCatching {
        android.provider.Settings.Global.getInt(activity.contentResolver,
            android.provider.Settings.Global.DEVELOPMENT_SETTINGS_ENABLED, 0) != 0
    }.getOrDefault(false)
    openSystemScreen(activity, if (devOn) dev else about)
}
