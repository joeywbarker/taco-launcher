# Taco Launcher: Play Store launch checklist

Plan: closed testing track first, recruited on Reddit, then production.
The app is completely free, no ads ever, and every feature stays free.
One optional one-time "Supporter pack" (the "Buy me a taco" button,
CA$0.99) adds thank-you extras only: retro UI sound packs and a gold star.

Legend: [done] code-side finished, [Joey] only Joey can do it,
[code] still to build, [verify] needs a real device or CI run.

## 1. Permissions audit

| Permission | Used for | Verdict | Play declaration / in-app explanation |
|---|---|---|---|
| INTERNET | Scraper artwork downloads, Play update check | Keep, normal permission | None needed. Explained in PRIVACY.md |
| BLUETOOTH (maxSdk 30) | Notice Taco connecting on old Android | Keep, capped at API 30 | None needed |
| BLUETOOTH_CONNECT | Notice Pocket Taco connecting so the app can open itself (TacoConnectReceiver, only when "Open when Taco connects" is on) | Keep, optional, runtime | No special Play declaration. Explained in Settings, Pocket Taco and in Setup check before the system prompt |
| SYSTEM_ALERT_WINDOW | Same auto-open feature: Android only lets a closed app start itself with "Appear on top". The app never draws overlays with it (verified: the only overlay window is TYPE_ACCESSIBILITY_OVERLAY in FolderPickerBar, which needs the accessibility service, not this permission) | Keep, optional, user grants in system settings | No Play declaration form, but reviewers test it. Explanation sits next to the grant button in Settings and Setup check. Risk: medium, keep wording exactly as is |
| KILL_BACKGROUND_PROCESSES | closeLeftoverEmulator in FittedLaunch, so a leftover emulator process does not black-screen the next game | Keep, normal protection level, no prompt | No declaration. Documented here |
| FOREGROUND_SERVICE + FOREGROUND_SERVICE_SPECIAL_USE | KeepAliveService: quiet ongoing note so Android/Samsung does not kill the launcher in the background, plus watching for the Taco as an input device. Toggleable in Settings, on by default | Keep, but this is the highest-risk declaration | Play Console foreground service declaration required: type specialUse, explain launcher must stay resident to respond to controller connect and return Home instantly, video demo may be asked. Subtype text already in manifest |
| POST_NOTIFICATIONS | The keep-running note only | Keep, optional, runtime | No declaration. Asked only from the Settings toggle with explanation (startup auto-ask removed in Phase 5) |
| Accessibility service (ButtonMapperService) | Controller hotkeys inside emulators (key event filtering), folder picker "Use this folder" bar (window content, FolderPickerBar only). canRetrieveWindowContent is genuinely used, only for the picker bar | Keep, optional, user enables in system settings | Play Accessibility declaration required. Prominent in-app disclosure already exists (AccessibilityDisclosureDialog, Taco Line aware) before sending user to settings. Declaration text: core purpose is controller hotkeys for a game launcher, not automation of other apps, no data collected or transmitted |
| QUERY_ALL_PACKAGES | Not declared. App list uses queries MAIN/LAUNCHER and MAIN/HOME | Good, do not add | None |
| Storage | No broad storage permission. SAF folder picks only | Good | None |

Phase 5 code change: MainActivity no longer requests BLUETOOTH_CONNECT or
POST_NOTIFICATIONS cold at startup. Both are asked from the feature's own
Settings row / Setup check, explanation first, above the Taco Line.

## 2. targetSdk, compileSdk, dependencies

Current: compileSdk 36, targetSdk 36, minSdk 29, AGP 8.13.2, Kotlin 2.0.21,
Compose BOM 2024.12.01, billing-ktx 8.0.0, app-update 2.1.0.
Gradle stays 8.14.3 (setup-gradle in the workflow), JDK 17.

- [done][verify] targetSdk 36 bump done in its own PR: AGP 8.7.3 to 8.13.2
  (newest stable 8.13 patch, verified on Google Maven; needs Gradle 8.13
  minimum and JDK 17, supports API 36.1, so compileSdk 36 is covered).
  Kotlin and the Compose plugin stay 2.0.21, AGP 8.13 does not require
  newer. Play requires targetSdk 36 for new apps and updates from
  Aug 31, 2026, so this clears the hard blocker once CI is green.
  Code inspected for Android 16 fallout before the bump: the app already
  calls enableEdgeToEdge and pads for status bar and display cutout in
  TacoLayout, back goes through OnBackPressedDispatcher (no deprecated
  onBackPressed override), and there is no edge-to-edge opt-out to lose.
  Still to verify on the phone after CI: edge-to-edge look, predictive
  back gesture, Bluetooth and foreground service behavior, folder picker,
  and the portrait lock being ignored on large screens (Android 16 drops
  orientation locks for apps targeting 36 on screens 600dp and wider;
  phones are unaffected).
- [code] Dependency updates (Compose BOM, activity, lifecycle, core-ktx)
  are about a year behind. Same treatment: one PR, CI, phone test.
  Billing 8.0.0 is current enough for launch.
- 16 KB page size: app ships no native libraries of its own. Billing and
  Play update libraries handle their own. Confirm in the bundle explorer
  when the first AAB is uploaded. [Joey][verify]

## 3. Lint

22 pre-existing lint errors, lint is report-only in CI
(.github/workflows/build.yml, continue-on-error).

- [done] FittedLaunch currentWindowMetrics (API 30) called with minSdk 29:
  guarded with a displayMetrics fallback. That was the first error in the
  Phase 2 CI log and appeared twice.
- [code] The remaining errors need the actual lint report. Next CI run:
  download the lint HTML/XML report from the run, fix by category, then
  remove continue-on-error so lint is a hard gate again. Do not baseline
  silently; a baseline file is acceptable only with the errors listed here.

## 4. Signing

Current setup: app/debug.keystore is committed in the repo and signs every
build, so GitHub APKs install over each other. The workflow already
supports a private key: if the RELEASE_KEYSTORE_B64 and
RELEASE_KEYSTORE_PASSWORD secrets exist, it unpacks the key and signs both
the APK and the Play bundle with alias "taco". Without secrets it falls
back to the debug key. The Play bundle (bundleRelease) is already built
in CI as a separate, non-blocking step.

Play App Signing facts Joey must decide on before first upload:
- The key that signs the first AAB uploaded becomes the upload key.
  Google holds the real app signing key if Play App Signing is accepted
  (recommended, and required for new apps in practice).
- Upload key can be reset by Google support if lost. The app signing key
  cannot change, ever. Users' installed apps trust it.
- The committed debug key must never be the upload key: anyone with the
  repo has it, and its password is public ("android").
- Switching GitHub APKs to a new key means existing installs cannot
  update over the debug-signed build without uninstalling (settings lost,
  backup export first). Play installs are a separate channel and are fine.

[Joey] Steps, in order:
1. Generate a release keystore on a computer or phone tool you trust,
   alias "taco", strong password. Never commit it, never paste it in chat.
2. Back it up in two places (password manager plus offline copy).
3. Add RELEASE_KEYSTORE_B64 (base64 of the file) and
   RELEASE_KEYSTORE_PASSWORD as GitHub Actions secrets.
4. First Play upload: accept Play App Signing, upload the CI-built AAB.
5. Keep GitHub APK releases debug-signed for existing testers, or announce
   the one-time reinstall if switching them to the release key.

## 5. Privacy policy and data safety

- [done] PRIVACY.md updated Dec 14, 2026: scraper downloads (libretro
  thumbnails and retrosystem logos, opt-in, console and game name only),
  folder import is local, Pro billing via Play, update check, every
  permission explained. No accounts, no ads, no analytics: verified in
  code, no analytics or ads SDK in dependencies.
- [Joey] Host PRIVACY.md at a public URL for Play Console. The GitHub raw
  or blob URL works. Put the same URL in the store listing.
- Data safety form draft answers:
  - Does your app collect or share any of the required user data types?
    No. (Artwork requests send only a console and game name to GitHub when
    the user taps scrape; that is not personal data collection by the app.
    If Google pushes back, declare "App activity: other" shared with
    GitHub, optional, user-initiated.)
  - Data encrypted in transit: yes (HTTPS).
  - Data deletion: nothing collected; uninstall deletes local data.
  - Ads: no. Account creation: none.

## 6. Store listing draft

Title (30 chars max): Taco Launcher for Pocket Taco
Check length in Console; fallback: Taco Launcher

Short description (80 chars max):
Free game launcher built for the GameSir Pocket Taco. No ads, ever.

Full description draft:

Taco Launcher turns your phone into a proper game console menu when you
clip on a GameSir Pocket Taco controller.

The Pocket Taco covers the bottom of your screen. Taco Launcher is built
around that: every menu, list and button lives in the part of the screen
you can actually see and touch, and games open fitted above the
controller. Nothing important ever hides underneath it.

- Five theme sets (Classic, Saturday Comics, Video Store, Neon Arcade,
  Black and Gold), each with three views. Pick a set in Settings, tap
  Select to change its view.
- Your games sorted by console, with box art, title screens and
  screenshots scraped only when you ask, only for your own library.
- A real apps drawer: categories, favorites, search, grid and list views,
  and a proper home screen when the Taco is off.
- Hotkeys inside emulators: exit game, menu, save states, from the
  controller, no touchscreen needed.
- Opens by itself when you clip the Taco on (optional).
- Completely free. No ads, no accounts, no analytics. Every feature is
  free. If you like it, you can buy me a taco: an optional one-time
  Supporter pack that adds retro sound packs and a gold star as thanks.

Bring your own games: Taco Launcher includes no ROMs, no game artwork and
no system logos. It organises the game files you already have and hands
them to the emulator apps you already use, like RetroArch. Artwork is
downloaded only when you run the scraper, for your own library.

Not affiliated with GameSir. Pocket Taco is their product; this is an
independent launcher made for it.

Screenshot shot list (real phone, Taco attached, above Taco Line only):
1. Classic list home. 2. Neon Arcade rings. 3. Video Store shelf.
4. Comics splash. 5. Black and Gold side rail. 6. Game list with box art.
7. Apps drawer grid with categories. 8. Scraper page with coverage.
9. Settings themes. 10. No-Taco home with dock. Feature graphic: Taco
clipped on phone showing Neon home, name and tagline, no game art.

Content rating notes: questionnaire answers are all no (no violence, no
user content, no sharing location). Expected Everyone. Note in the
questionnaire that users supply their own game files; the app contains
no games. Digital purchases: yes, optional in-app product.

## 7. Closed testing and Reddit post draft

[Joey] Console steps: create app, closed testing track, add tester email
list, upload AAB, complete declarations (foreground service, accessibility,
data safety, content rating, target audience), submit for review.
New personal developer accounts need 12 testers opted in for 14 continuous
days before production access. Recruit more than 12, people drop out.

Reddit post draft (r/GameSir, r/EmulationOnAndroid, check each sub's
self-promo rules first):

Title: I built a free launcher for the Pocket Taco that keeps everything
above the controller. Looking for closed testers.

Body: The Pocket Taco covers the bottom third of the screen, and every
launcher I tried put buttons under it. So I built Taco Launcher: menus,
game lists, apps drawer and settings all live in the visible part of the
screen, games open fitted above the controller, five theme sets, box art
scraping for your own library, hotkeys inside emulators. Free, no ads, no
accounts. Bring your own ROMs and emulators, it ships with none.

It is going on Google Play and I need closed testers for two weeks before
Google lets me release it properly. If you have a Pocket Taco and an
Android phone, comment or DM and I will add you. Feedback, especially
screenshots of anything that looks wrong on your phone, is the whole point.

## 8. Supporter pack billing audit

Jan 2027 change: "Taco Pro" became the "Supporter pack", sold by the
"Buy me a taco" button for CA$0.99. Every feature is free, including the
four backdrops that used to be Pro (Famicom, CRT Neon, Atomic, Emerald).
Supporters get the three retro UI sound packs and a gold star badge as
thanks. The product ID stays taco_pro_lifetime. More price levels can be
added later: create each product in Console, then add its ID to
ProBilling.SUPPORTER_PRODUCT_IDS (owning any one counts).

In Console: product ID taco_pro_lifetime, name "Supporter pack",
description "Thank you for supporting Taco Launcher. Adds 3 retro menu
sound packs and a gold star badge.", price CA$0.99 (Play adds sales tax
at checkout in Canada).

Earlier audit (pre-Jan 2027) follows.

Current state (ProBilling.kt): BillingClient 8, one-time product
"taco_pro_lifetime", pending purchases enabled, acknowledge on purchase,
restore via queryPurchases on init and resume, cached unlock in
SharedPreferences, price label from Play, graceful "not available yet"
message when the product does not exist in Console. Gated today: Pro sound packs (Feedback.kt, Settings.kt), Pro backdrops
(ConsoleTheme.kt falls back to the free backdrop when not Pro), and the
gold PRO badge (showBadge toggle). A one-time Pro invite dialog exists
(TacoProDialog, LauncherRoot).

Gaps:
- [Joey] Create the in-app product in Console with ID exactly
  taco_pro_lifetime, set price, activate it. Until then the upgrade
  button shows the not-available message, which is correct behavior.
- [Joey] License testers in Console, then test on the closed track:
  buy, refund, reinstall restore, pending payment, already owned.
- [code] Verify purchase acknowledgement within 3 days path and that a
  refund revokes isPro on next sync (queryPurchases already re-syncs).
- Pricing and gating unchanged in Phase 5, per instructions.

## 9. Blockers summary

Joey-only: release keystore and secrets, Play Console app creation,
declarations, data safety, content rating, product creation, tester
recruitment, privacy URL, screenshots.
Code: dependency bump PR, remaining lint errors from CI report, then
lint hard gate. (targetSdk 36 plus AGP bump is done, pending CI and
phone verify.)
Verify on phone: targetSdk 36 build, Pro purchase on closed track,
first AAB bundle explorer (16 KB, permissions list).
Done in Phase 5: permission audit, startup permission asks removed,
NewApi lint fix, privacy policy, this checklist, listing and Reddit drafts.
