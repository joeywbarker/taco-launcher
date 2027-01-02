# 🌮 Taco Launcher

A home screen app for Android phones, made for the **GameSir Pocket Taco** clip-on controller.

Clip your phone into the Pocket Taco and Taco Launcher switches straight into a console-style
game menu. Everything fits in the part of the screen the Taco leaves visible, and you can
pick and play games using only the controller. Take the Taco off and you get a proper home
screen: clock, search, recent games and apps, category shortcuts and a favorites dock, with
the full apps drawer one swipe up away.

> **Beta:** so far only tested on a Samsung Galaxy S26 Ultra. Tried it on another phone?
> [Tell us how it went](../../issues/new/choose), even if everything worked.
>
> **Unofficial:** not affiliated with or endorsed by GameSir. See [Not affiliated](#not-affiliated).
>
> **No games are included.** Taco Launcher only shows and opens game files you already own.
> You also need an emulator app. **RetroArch** is recommended and gets the most built-in setup.

## Features

- **Taco mode turns on by itself** when the Pocket Taco connects, and can open the launcher for you.
- **Works on any phone size.** A first-run setup with a live preview asks how much of the screen
  the Taco covers. Menus, game windows and game pictures all fit above it.
- **Fully controller-driven.** Use the D-pad to move, A to pick and B to go back. You can teach
  it your buttons and map hotkeys like Exit game or Screenshot.
- **All your other apps too, in a real apps drawer.** The **Apps** tile opens a drawer in your
  theme's colours with real app icons and category chips (Favorites, Emulators, Games, Media,
  Social, Chat, Tools, System, Other; L and R jump between them). Search with the controller
  keyboard, switch grid, list and compact views with Select, and sort by name, recently used,
  most used or recently installed. Hold an app (or press Y on it) to favorite, hide, rename or
  move it to another category; favorites pin to the top of the drawer and fill the home dock.
  The same drawer, favorites and categories are shared with the no-Taco home screen.
  With the Taco on, each app opens in a window above the Taco Line, so you never have to take the Taco off.
  Samsung phones do this out of the box. Most other phones need one switch turned on once
  (Developer options → "Enable freeform windows"); the setup check spots this and takes you there.
- **Your games, sorted by console.** Pick your games folder once and it sorts GBA, GBC, GB,
  NES, SNES, Genesis, arcade and more.
- **RetroArch set up for you each launch, with no RetroArch settings to change:**
  - the game picture sits above the Taco (including a "Tall" mode for upright arcade games);
  - Select + Start opens the menu;
  - Select + R1 and Select + L1 save and load your spot;
  - one game runs at a time, with a "Still playing?" prompt.
- **Per-system and per-game choices:** emulator, RetroArch core, screen layout and how names show.
- **Five home screen themes:** Black & Gold (default), Neon Arcade, Video Store, Saturday Comics
  and Classic. The theme is chosen in Settings, Themes. Each theme has three home views in its
  own style (for example Neon Arcade: rings, cabinet grid, marquee list) and Select cycles the
  three views inside the chosen theme, never jumping to another theme. Each theme remembers
  its own view.
- **Find games fast:** search with the controller, favorites, last played, and lists that stay
  where you left them when you back out.
- **Settings for everything:** each option is explained and says when it takes effect.
- **Backup & restore** for all your settings in one file.
- **Free, no ads, and everything stays free.** If you like it, **Buy me a taco**: an optional
  one-time Supporter pack. As thanks you get retro UI sound packs and a gold supporter star.

## What you need

- An Android phone running Android 10 or newer.
- A GameSir Pocket Taco in **Android mode** (hold **M + A** for 2 seconds). Other controllers
  work too if you turn on "Treat any controller like a Pocket Taco" in Settings.
- An emulator app. RetroArch is recommended, and you'll need to download the cores you want
  inside it (for example mGBA for Game Boy Advance).
- Your own game files.

## Install

1. On your phone, open the [latest release](../../releases/latest) and download the
   `.apk` file under *Assets*. Its name includes the version, for example `TacoLauncher-v1.0.338.apk`.
2. Open it. If Android asks, allow installing apps from your browser or files app.
   If Google Play Protect says it doesn't recognise the app, tap **More details → Install anyway**.
   That's normal for apps that aren't from the Play Store.
3. Press Home, choose **Taco Launcher** and tap **Always**.
4. Follow the short first-time setup (below).

**Updating:** download the newer `.apk` and open it. It installs over the old one and keeps all your settings.

## First-time setup

The setup runs the first time you open Taco Launcher, and you can run it again any time from
Settings (**Run the setup again**). You can do all of it with the controller, with the Taco attached.

1. **Press A.** Taco Launcher learns which button is A on your controller.
2. **Set the Taco Line.** Drag the line to the top edge of the controller. Everything (menus, game
   windows and the game picture) stays above that line, so this is what makes it fit your phone.
3. **Check the game picture.** A live preview shows where games will appear.
4. **Pick your games folder.** One tap opens Android's folder picker, and Taco Launcher sorts
   everything inside by console. It adds its own **Use this folder** button above the Taco, so you
   never need to take the controller off.
5. **RetroArch and cores.** Taco Launcher tells you in plain words if RetroArch is missing, and lets
   you test each console with one of your games. If a core is missing, you get the exact steps to fix it.
6. **Setup check.** A final list spots anything else missing (home app, permissions, button helper)
   and fixes each in one tap.

To switch back to your phone's own home screen, go to Settings → Apps → Default apps → Home app.

**Hotkeys:** RetroArch's (Select + Start menu, Select + R1 / L1 save and load) work straight away.
Hotkeys in other emulators, such as Exit game or Screenshot, and your own button mappings need Taco
Launcher's optional button helper: Settings → Accessibility → Installed apps → Taco Launcher. The app
points you there when needed. If Android says the setting is restricted, open Settings → Apps →
Taco Launcher → ⋮ → **Allow restricted settings**, then try again.

## Building it yourself

Every push to `main` is built by GitHub Actions (see `.github/workflows`), and the APK is
attached to a release. To build locally, open the project in Android Studio, or run
`gradle :app:assembleDebug` with JDK 17.

| File | What it does |
|---|---|
| `ControllerWatcher.kt` | Notices the Taco connecting (it shows up as "Gamesir -Pocket 1"). |
| `ui/LauncherRoot.kt` | Chooses the normal or Taco layout and splits the screen. |
| `ui/FirstRunSetup.kt` | The first-run setup with the live preview. |
| `ui/GameBrowser.kt` | The controller menus: systems, games, emulators. |
| `RomLibrary.kt` | Finds your games and sorts them by console. |
| `Emulators.kt` | Known emulator apps and how to hand each one a game. |
| `RetroArchPlacement.kt` | The per-launch RetroArch settings (picture position, hotkeys). |
| `ButtonMapperService.kt` | Hotkeys that work while a game is open. |
| `Settings.kt` / `ui/SettingsScreen.kt` + `ui/Settings*.kt` | Your saved choices, and Settings: seven short categories in `SettingsNav.kt`, one file of pages per area. |
| `ui/GoldHome.kt` / `ui/ThemedHomes.kt` | The Black & Gold home screen and the other themes. |
| `ui/GameSearch.kt` | Controller-friendly game search. |
| `AppList.kt` / `ui/AppsDrawer.kt` / `ui/NormalLayout.kt` | The shared apps data layer, the themed apps drawer, and the no-Taco home screen. |
| `AutoOpen.kt` | Opens the launcher again when the Taco connects. |
| `ProBilling.kt` / `ui/TacoProDialog.kt` | The optional Supporter pack (Buy me a taco). |
| `Backup.kt` | Backup & restore. |

## Artwork

Taco Launcher ships no game or system artwork. A library with no art shows a
plain tile with each system's short name on its colours. Artwork is opt-in,
from the Scraper page in Settings, Batocera style. "Scrape all consoles"
runs system icons, then box art, title screens and screenshots for your
whole library in one go, with overall progress, cancel, and a report per
kind. Each kind can also be scraped on its own, and the page shows coverage
counts (have / total) so what is missing is plain before anything
downloads. Box art, title screens and screenshots come from
libretro-thumbnails for the games in your own library only, each into its
own slot; system icons come from the libretro retrosystem icon pack, again
only for systems in your library. A system icon is the small picture themes
show for a system: each retrosystem icon shows that system's console and
controller, and is not the system's logo wordmark. Options replace art the scraper itself
downloaded and retry pictures that were missing (missing pictures are
otherwise remembered for 30 days). Console pictures (the console hardware
itself) and controller pictures (the controller only), and a system logo or
icon you prefer, can be imported from a folder of art you already have,
from the same Scraper page, or picked per system. Imported logos and icons
go into the one system icon slot. Slots are never
substituted for each other, and a picture you picked yourself is never
overwritten by a scrape, or by an import unless you explicitly choose to
replace it.

## Not affiliated

Taco Launcher is an independent, fan-made app. It is not affiliated with, endorsed by, or sponsored by GameSir, the makers of the Pocket Taco, RetroArch / Libretro, or any other company. All product names and trademarks belong to their respective owners and are used only to describe compatibility.

## Project history

In December 2026 the app was developed in two repositories at once. The newer code base
(formerly `taco-laucher-hydrogen`) became the single `taco-launcher` repository, and version
numbers jumped by 300 so updates install cleanly over either older build with settings intact.

## License

[MIT](LICENSE)
