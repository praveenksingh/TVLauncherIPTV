# Fire TV Stick 4K launcher log

Device: AFTMM (mantis), Fire TV Stick 4K 1st gen, 192.168.1.36
Undo everything in this file with `./restore-launcher.sh`.

## 2026-11-25 — Fire OS 6.7.1.1 (NS6711/5908), Android 7.1.2 (SDK 25)

### Result

- Dock launcher `com.gathin.tvhome` 2.0 is installed and works as a NORMAL APP.
- The Home redirect does NOT work on this firmware. Fire OS 6.7.1.1 erases
  `enabled_accessibility_services` the moment it is written (tried twice, read
  back `null` both times), so the launcher's `HomeRedirectService` never starts.
  Home pressed 5 times from Netflix: Amazon's home every time, no redirect.
- No workaround was attempted, by the owner's instruction.
- Projectivy was never installed (no earlier LAUNCHER.md, package absent), so
  there was nothing to stand down.

### What was installed

- Source: https://github.com/itsmeterrylin/fire-tv-cleanup at commit ab4d9bf
- Built locally with JDK 17, Android SDK platform 34, build-tools 34.0.0
- APK SHA-256 at install: see `fire-tv-cleanup/launcher/app/build/outputs/apk/debug/app-debug.apk`
- Local changes to the repo (see `git diff` in `fire-tv-cleanup/`):
  - `launcher/app/build.gradle`: `minSdk 26` -> `25` (the stick is SDK 25; the
    stock APK would not install)
  - `PhotoDream.java`: font loaded through `ResourcesCompat`, and the one
    Android 8-only call guarded by a version check
  - `config.xml`: dock = Netflix, Prime Video, YouTube, Disney+; Kodi hidden.
    Hulu and HBO Max show one click down.
  - `launcher/local.properties`: `tvhome.userName=Praveen`

### Settings changed on the stick

| Setting | Before | Now | Note |
|---|---|---|---|
| `secure screensaver_components` | `com.amazon.ftv.screensaver/.app.services.ScreensaverService` | `com.gathin.tvhome/com.gathin.tvhome.PhotoDream` | set by the repo script; not yet seen running |
| `secure enabled_accessibility_services` | null | null | written by the script, erased by Fire OS |
| `secure accessibility_enabled` | 0 | 0 | script set 1; put back to 0 since no service runs |
| permission `WRITE_SECURE_SETTINGS` | n/a | granted to `com.gathin.tvhome` | removed when the app is uninstalled |

Saved prior values: `launcher-backup/2026-11-25/`.

### Tests

| Test | Result |
|---|---|
| Home from inside Netflix, 5 times | Amazon home each time (about 250 ms to display); dock never opens |
| Open dock launcher as an app | OK: greeting, clock, dock of 4, Hulu and HBO Max below |
| OK on Netflix dock tile | Netflix opens |
| Sleep, then wake | Returns to whatever was open (dock launcher stayed in front) |
| Cold reboot | Boots to Amazon home; launcher still installed; debloat unchanged (38 disabled) |
| ADB after reboot | Still on (no need to re-enable on this stick) |

Screenshots: `screenshots/`.

### Undo commands

    ./restore-launcher.sh

or by hand:

    adb shell settings put secure screensaver_components com.amazon.ftv.screensaver/.app.services.ScreensaverService
    adb shell settings delete secure enabled_accessibility_services
    adb shell settings put secure accessibility_enabled 0
    adb shell pm uninstall com.gathin.tvhome

Amazon's launcher was never changed, so there is nothing to restore there.
If ADB ever stops connecting: Settings > My Fire TV > Developer Options > ADB debugging.

## 2026-11-25 (later) — Home redirect added by log watcher, Fire OS 6.7.1.1

Owner asked to override Home "somehow" and to show all installed apps.

### Result

- Home redirect WORKS. Pressing Home shows Amazon's home, then the dock launcher
  opens about 5 seconds later (measured 5.0 to 5.2 s on every press).
- The 5 seconds is Android's own hold on background apps opening themselves after
  a Home press. An alarm-delivered start and a full-screen notification start were
  both tried and were no faster; both were removed again.
- Settings still works: opening Settings is not redirected.
- After a reboot the watcher starts about 1.5 minutes after boot; until then Home
  goes to Amazon's home.
- The grid now lists every launchable app (TV and regular launcher entries),
  including Kodi, Appstore and system tools.

### How it works

- New `HomeWatchService` in the launcher reads the system log for the line written
  when the Home key starts Amazon's home screen, then opens the launcher.
- Needs one permission granted over ADB: `android.permission.READ_LOGS`.
- No root, no accessibility service, Amazon's launcher untouched, nothing disabled.
- Turn it off on the TV: Menu on the launcher's Settings button > Use Amazon Home Screen.

### Changes on the stick

| Change | Undo |
|---|---|
| `com.gathin.tvhome` updated (adds `HomeWatchService`, boot receiver) | `adb shell pm uninstall com.gathin.tvhome` |
| `READ_LOGS` granted to `com.gathin.tvhome` | `adb shell pm revoke com.gathin.tvhome android.permission.READ_LOGS` (or uninstall) |

### Extra local changes to the repo

- `HomeWatchService.java` (new), `AndroidManifest.xml` (READ_LOGS,
  RECEIVE_BOOT_COMPLETED, service, receiver)
- `MainActivity.java`: starts the watcher; the on-TV toggle controls it
- `AppAdapter.java`: lists LEANBACK_LAUNCHER and LAUNCHER apps
- `config.xml`: Kodi no longer hidden

### Tests

| Test | Result |
|---|---|
| Home from Netflix | Amazon home at once, dock launcher about 5 s later |
| Open Settings | Stays on Settings |
| Reboot | Watcher running about 1.5 min after boot; Home then opens the dock |
| Debloat | Unchanged (38 disabled) |

`./restore-launcher.sh` still undoes everything (uninstalling removes the permission).

## 2026-11-25 (later still) — six columns and weather, Fire OS 6.7.1.1

- `config.xml`: `columns` 4 -> 6; dock is now Netflix, Prime Video, YouTube,
  Disney+, Hulu, HBO Max.
- New weather line under the clock (`Weather.java`): current temperature and
  conditions for Leander, TX from Open-Meteo (no account; only the configured
  latitude and longitude are sent). Refreshes at most every 30 minutes when the
  home screen comes to the front. Place and units: `weather_*` in `config.xml`.
- Manifest: added `android.permission.INTERNET` for the weather request.
- Verified on the TV: "52°F Clear · Leander" shown; six tiles per row.
- Home delay unchanged at about 5 seconds. Owner declined the on-device ADB route.
- Undo is unchanged: `./restore-launcher.sh`.

## 2026-11-25 (afternoon) — fast Home helper, widgets, wallpapers, Fire OS 6.7.1.1

### Fast Home (about 0.4 to 0.6 s instead of 5 s)

- `ShellMain` is a small helper that runs on the stick as the adb shell user. It watches the
  system log for the Home key and opens the launcher directly; the shell user is exempt from
  Android's 5-second hold. Measured Home -> dock displayed: 0.39 to 0.67 s.
- Start it from a computer: `./start-fast-home.sh` (stop: `./start-fast-home.sh stop`).
- LIMIT: it does not survive a reboot. The launcher tries to start it through the stick's own
  ADB service (`LocalAdb`), but Fire OS 6.7.1.1 hangs up on ADB connections coming from the
  stick itself (both 127.0.0.1 and its Wi-Fi address; no approval prompt is shown). After a
  reboot, Home falls back to the 5-second redirect until `start-fast-home.sh` is run again.
- The helper exits by itself if the launcher is uninstalled or updated.

### Home screen changes

- Six tiles per row with wider spacing and slightly larger icons (64dp); dock of six.
- Downloaded apps listed before system apps.
- App icons that are already filled squares (Hulu, HBO Max, Disney+...) fill the tile.
- Under the clock: current weather with an icon, and an amber warning line only when rain,
  snow or storms are due in the next 6 hours. (5-day forecast and CNBC headlines were added
  and then removed at the owner's request.)
- Bottom left: India time, sunrise and sunset. Bottom right: network, free storage, free RAM.
  Both fade out after 12 s without a key press.
- No panels behind text; text colour (white or near-black) is picked from the wallpaper behind it.
- Top bar: "Resume <last app>" and "Sleep timer" (30/60/90 min). The timer pauses playback and
  asks the helper to sleep the stick; without the helper running it only pauses.
- Wallpaper rotates every 15 minutes through 14 photos: the 4 originals plus 10 free-licence
  landscapes (credits in `fire-tv-cleanup/CREDITS.md`, originals in `wallpapers-src/`).
- Added permissions: INTERNET (weather), READ_LOGS (granted over ADB), RECEIVE_BOOT_COMPLETED.

### Not verified

- Dark text on a bright wallpaper (only seen on dark photos so far).
- Sleep timer firing end to end.
- Photo screensaver (setting applied, never observed running).

### Undo

`./restore-launcher.sh` stops the helper, restores the saved settings and uninstalls the launcher.

## 2026-11-25 (late afternoon) — Apple TV style pass, Fire OS 6.7.1.1

Built at the owner's request (items 1 to 8 of the Apple TV comparison):

- Wide 16:9 tiles using each app's own TV banner; six per row with 20dp gaps.
- Focus tilt and a highlight sweep when a tile takes focus.
- Frosted-glass panels (a pre-blurred copy of the wallpaper) for every menu.
- Control Center: one glass panel from the right (Menu key or the gear). Holds India time,
  sun times, network, storage, RAM, Resume, Sleep timer, Inputs, Wi-Fi, Settings and the
  Home-button switch. The top bar is now the clock, weather line and one gear.
- "Utilities" folder at the end of the grid for system tools. `com.amazon.avod` ("FireTV
  Player", Prime Video's internal player) is forced in there because it carries Prime
  Video's banner and looked like a second Prime Video tile.
- Calmer home: no corner details on the wallpaper any more.
- Screensaver: slow pan and zoom across the wallpapers with a caption. Still unverified,
  because Fire OS has not been seen to run this screensaver.
- Top Shelf: first built as a branded backdrop with the app name in big type; the owner
  found it useless, so it is now a wash of the focused dock app's colour rising from the dock.
- Tile menu (pin, move, app info) is now hold OK only; Menu opens the Control Center.

Verified by screenshot: wide tiles and spacing, Control Center, Utilities folder.
Not verified: the colour tint (the owner was using the remote during the test, so the
captures show their navigation), the screensaver, and the sleep timer firing.

## 2026-11-25 (3 PM) — follow-ups, Fire OS 6.7.1.1

- Glass panels redraw while sliding, so the frosted fill covers the whole Control Center.
- Sleep timer row steps Off/30/60/90 in place; the panel stays open.
- Focus colour is now a muted, low-opacity glow pooled under the dock.
- Inputs row removed on devices without switchable TV inputs (a stick has none).
- Picture-in-picture for two arbitrary apps: NOT possible. The firmware declares the PiP
  feature but `am stack move-top-activity-to-pinned-stack` is not available (only stacks 0
  and 1 exist), and Netflix/YouTube do not offer PiP themselves on Fire OS.
- Ring doorbell video and an Alexa devices section: not built; both need Amazon's Alexa
  (see the conversation for options).

## 2026-11-25 (3:15 PM) — edit mode, picker, night dim, quiet mode, smoothness, Fire OS 6.7.1.1

- Edit mode: hold OK on a tile (or Control Center > Edit home screen). Tiles wobble; arrows move
  the focused tile (Up from the first grid row pins it to the dock, Down from the dock unpins);
  Play/Pause uninstalls a downloaded app (Android confirms) or hides a built-in one; Menu opens
  App info; OK or Back ends it. Order saved in `grid_order`; hidden apps in `hidden_extra`,
  restored with Control Center > Show hidden apps.
- Control Center rows that change in place: Wallpaper (rotate / photo n of 14 / plain dark),
  Night dim (off / from 8, 9, 10, 11 PM until 6 AM; home screen only), Quiet mode (on/off).
- Quiet mode: after 25 s without a key, everything but the greeting, clock and date fades;
  the first key press only wakes the screen.
- Smoothness: banner art cached between visits and stored at tile size; the grid only rebinds
  when tiles change; entrance animation only on a cold start; shorter focus animations; first
  show lands on the last-used app.
- Memory: launcher PSS 115 MB before, 66 MB after (Java heap 71 MB -> 16 MB).
- Added permission: REQUEST_DELETE_PACKAGES (to ask Android to uninstall).

Verified by screenshot: wobble and hint bar, Control Center rows, memory figures.
Not verified by me: moving tiles, uninstall/hide, night dim, quiet mode, wallpaper picker.

### Incident: Kodi uninstalled at 15:13:57

`org.xbmc.kodi` was uninstalled during testing. Log timeline: 15:13:43 edit mode opened by my
test with Kodi focused; 15:13:49 Amazon's App info screen for Kodi opened (Menu in edit mode,
not sent by me); 15:13:57 package deleted. In that window my test injected Right, Left and Back
and no OK, while the owner was also using the remote. The confirm therefore came from the
remote, but my arrow keys may have moved the selection. Kodi was sideloaded, so its add-ons and
settings are gone with it. Rule from now on: no injected key presses while the owner is using
the stick.

## 2026-11-25 (3:25 PM) — design pass on edit mode and the Control Center, Fire OS 6.7.1.1

- Wobble: about half a degree, ~1.4 s per cycle, tiles out of step (was 1.1-1.5 degrees, 0.3 s).
- Edit popover: a small glass bar just above the tile being moved, with the Fire TV remote's
  buttons drawn in code (direction ring, Play/Pause, Menu, OK) next to Move, Remove, Info, Done.
- Control Center rebuilt as iOS-style rounded-rectangle modules in sections: CONTROLS (Resume,
  Sleep, Wi-Fi, Settings), DISPLAY (Wallpaper, Night dim, Quiet), HOME SCREEN (Edit, Home key,
  Hidden), UTILITIES (built-in tools as small icon tiles). A module turns white while its
  setting is on. One line at the bottom explains the focused module.
- Night dim gained "On" (immediately), alongside Off and 8/9/10/11 PM.
- The Utilities folder tile is gone from the grid; those apps live in the panel.
- Right past the last app in a row slides the panel in; Left from its first column (or Back)
  slides it out. Menu and the gear still open it.
- Test hooks: `am start -n com.gathin.tvhome/.MainActivity --ez panel true` (or `--ez edit true`).

Verified by screenshot (no key presses): panel layout, edit popover position.
Not verified: Right-to-open and Left-to-close, moving tiles, night dim, quiet mode.

## 2026-11-25 (3:30 PM) — Control Center as an edge sheet, Fire OS 6.7.1.1

- The Control Center is now a full-height sheet attached to the right edge. It slides straight
  in from off-screen (no fade) while the apps slide left; Left from its first column or Back
  slides it out.
- Larger modules in a full 3 x 3 grid: Sleep, Wi-Fi, Settings / Wallpaper, Night dim, Quiet /
  Edit apps, Home key, Utilities. Resume and Hidden appear in a fourth row when relevant.
- Focused module: solid white, near-black text. A setting that is on shows its icon in an accent
  colour (Sleep indigo, Night dim amber, Quiet green, Home key blue).
- Utilities is one module; OK opens a second page listing the built-in tools.

## 2026-11-25 (3:40 PM) — glass Control Center, hold-for-options, Resume, Recent, Fire OS 6.7.1.1

- The sheet is now part of the home screen (not a popup window): full height, attached to the
  right edge, left corners rounded, light along its free edge. Opening it slides it in while
  the apps fade and drift left; Left from its first column, Back or Menu slides it out.
- Back inside a sheet page (Utilities, options, wallpaper picker) returns to the Control Center.
- Controls: OK switches on/off; holding OK opens options. Sleep timer (Off, 15, 30, 60, 90 min,
  Sleep now), Night dim (Off, On now, from 8-11 PM), Quiet (Off, after 15 s, 25 s, 1 min),
  Wallpaper (Rotate, Plain dark, or a thumbnail of each of the 14 photos).
- Wi-Fi and Settings are two small round buttons in the sheet header.
- Glass: lighter see-through sheet, modules with a bright refracted rim and top highlight;
  the gear, Resume button and app-name label on the home screen use the same glass.
- Icons: Material Symbols (Rounded, filled; Apache 2.0) as white symbols on round colour
  badges (grey while a control is off). Credits in `fire-tv-cleanup/CREDITS.md`.
- Night dim now covers the sheet as well.
- "Home key" module removed: Home always opens this launcher (redirect forced on at start).
  Amazon's own home screen is still reachable from Utilities.
- Resume button on the home screen (top right); coming back from an app lands focus on it.
- Recent row at the top of the sheet: the last three apps opened from here, as the app switcher.

Verified by screenshot (no key presses): sheet layout, badges, header buttons, apps cleared.
Not verified: hold-OK option pages, wallpaper picker, Recent row (empty until apps are opened),
Resume focus on return, Right-to-open and Left-to-close.

## 2026-11-25 (3:50 PM) — Liquid Glass renderer, dock tray, Fire OS 6.7.1.1

- `Frost.java` rewritten from frosted glass to clear "Liquid Glass": the wallpaper shows through
  lightly softened (480x270 copy) with saturation boosted; each piece magnifies the picture
  behind it and magnifies more in a band along its edge (refraction); a hairline rim bright at
  the upper left and lower right; light under the top edge, shade at the bottom; tint that
  deepens only over bright wallpapers. Used by the sheet, modules, round buttons, option rows,
  the gear, Resume, the app-name label and the edit bar.
- The dock rests on a glass capsule tray. The focused dock app's colour appears as a pool of
  light inside the tray under that app; the old colour wash over the wallpaper is gone.
- The edit bar is a glass capsule.

Verified by screenshot: sheet, modules and tray render as described.
Open questions put to the owner: Control Center layout options; a news and weather page to the
left of the dock (not built; questions asked first, as requested).

## 2026-11-25 (4:20 PM) — Today page, Control Center option A, wallpaper folders, Fire OS 6.7.1.1

Code structure: the sheet moved out of `MainActivity` into `Sheet.java`; new `Today.java`, `Ui.java`
(design tokens) and `launcher/DESIGN.md` (the design rules).

- **Today page (left edge).** Left past the first app slides in a full-screen glass page: a weather
  card (now, six hours, three days, warning) and one block per topic with four headlines per
  region side by side. Text only, nothing to click. Up/Down scroll, Right or Back returns, OK or
  Menu opens Customize. Headlines are fetched when the page opens.
- **Customize (one page, sections).** Weather place (automatic, or search a city), world clocks
  (any of 12), news regions (US, India), news topics (7), news sources (OK steps through the
  outlets for each topic and region). Reached from Today and from the Control Center's weather card.
- **Control Center.** Weather card at the top; six controls; Recent row once apps have been opened;
  help line; clocks and device status at the foot. Symbols are plain white on glass; a control that
  is on takes its colour (Apple's convention). Focus is coloured light in the glass and a lit rim,
  not a white fill. Right on the gear also opens it.
- **Wallpapers.** 29 photos (15 added, CC BY-SA 4.0, credits in CREDITS.md) in folders: All, Nature,
  City, Vibrant, Dark. Moving over a photo previews it on the screen and the sheet turns clear;
  OK keeps it; leaving restores the saved one. Rotation runs within the chosen folder.
- **Weather place.** Defaults to automatic (approximate city of the internet connection, via
  ipwho.is). It resolved to "Round Rock-Georgetown" here, not Leander.
- **Resume preview.** The Home helper saves the system's snapshot of the app just left; focus on
  Resume shows it. Not yet seen working (no snapshot file existed at test time).
- APK is now 14.3 MB (wallpapers account for most of the growth); launcher memory about 84 MB.

Verified by screenshot (no key presses): Control Center, Today page with live headlines, wallpaper
picker with folders and live preview, Customize page.
Not verified: Left-to-open and Right-to-open by key, location search, source stepping, world clock
toggles, Resume preview, hold-OK option pages.

## 2026-11-25, 4:40 PM — Control Center relayout, Today by country, adaptive glass

- Control Center: hourly weather strip with the day's high and low (moon icons after dark), help line directly
  under the buttons, "Today page" on/off and "World clocks" (limit 3) chips, device info at the foot; free height
  is shared between the groups. Pages remember which item had focus when they rebuild or are returned to.
- Today: grouped by country (US, India, UK, Canada, Australia), dividers, outlet logos, refresh hourly in the
  background plus Play/Pause for a manual refresh. Customize page chooses countries, topics and outlets.
- Glass: Gaussian-style blur, sheet shade follows the brightness, colour and busyness of the wallpaper behind it,
  softer rims; a focused piece gets a rim in its own colour instead of white.
- Removed: Resume last-screen preview (firmware returns no thumbnail).
- Test hooks: `--ei trywp N` shows wallpaper N until restart. Hooks only fire on a running launcher (onNewIntent).
- Checked by screenshot only (screenshots/70-73). Not checked: anything needing key presses.

## 2026-11-25, 5:00 PM — Ease-of-use pass and optimisation

- Control Center: one-line descriptions, Today chip shows a lamp and confirms what Left now does, recent-apps
  row removed, footer as three labelled lines (clocks, sun, device), softer light on wide focused pieces.
- World clocks toggle in place (no rebuild); other lists restore focus and scroll before the first frame.
- Weather pinned to the place in config.xml (Leander); automatic remains in the place picker.
- Today page: fading edge as a scroll cue. Side pages are dropped when the launcher leaves the screen.
- Size: wallpapers to WebP (10.0 MB to 4.9 MB, originals in firetv-clean/wallpapers-src/jpg-originals),
  four duplicate screensaver photos removed, R8 code and resource shrinking on (classes 3.9 MB to 0.7 MB).
  APK 14.3 MB to 8.6 MB. Glass gradients are cached per size instead of rebuilt every frame.
- Memory on the home screen: 66 MB PSS measured after this pass (104 MB measured before with Today open).
- Fast Home after reboot: unchanged. In-app log watcher still works after a reboot with Android's 5 s hold;
  the instant version still needs start-fast-home.sh from a computer.

## 2026-11-25, 5:35 PM — Movies and series charts on the Today page

- New section above the news: per country, "In theaters" plus each streaming service's top 3 films and top 3
  series (Charts.java). One small request per country to JustWatch's public popularity lists, hourly, cached.
- Customize: MOVIES AND SERIES countries (US and India on) and services (theaters, Netflix, Prime Video,
  Disney+, Hulu, HBO Max, JioHotstar on; Apple TV, Peacock, Paramount+ and local services off).
- Not screenshotted: the stick was asleep after install. Data was confirmed in the app's saved cache.

## 2026-11-25, 6:05 PM — Charts first, trailers, scores, wallpaper picker shade

- Today page order: movies and series, then weather, then news. Ten titles per list (cinema: ten in two columns).
- Each title shows its Rotten Tomatoes score (from JustWatch) and takes focus. OK finds the trailer (first
  YouTube search result for "title year official trailer") and opens it in the YouTube app; the page is kept
  for the way back. Menu opens Customize. Directions move between titles, then scroll.
- Wallpaper picker keeps 70% of the usual sheet shade instead of none.
- Screenshots 95-97 were taken with Night dim on. Trailer playback and focus movement not tested (need keys).

## 2026-11-25, 6:25 PM — See all, stray process cleanup

- Each service block on the Today page has a "See all" button: a page with that service's top 30 films and
  30 series (cinemas: 30 films), fetched on demand; Back returns to the Today page where it was.
  Test hook: `--ez seeall true` (with the Today page open) opens Netflix US.
- start-fast-home.sh now also stops the logcat readers a stopped helper leaves behind (four were found running).
- Measured: 66 MB PSS on the home screen, 0% CPU idle, APK 8.6 MB.
- Not seen on screen: the stick was asleep. No crash in the log, but the pages may not have drawn while asleep.

## 2026-11-25, 6:50 PM — Title pages, where to watch, lists, recommendations

- OK on a title opens its page: year, length, genres, score, description; buttons Play trailer, Watchlist,
  Like, Mark watched; then WHERE TO WATCH (included / rent / buy) using JustWatch's Fire TV intent links.
  Services not installed on the stick are listed but not selectable. Back returns to the list where it was.
- Library.java keeps watchlist / liked / watched on the stick with each title's genres. Lists show marks
  (tick = watched and dimmed, heart = liked, plus = on watchlist).
- FOR YOU section at the top of the Today page: WATCHLIST and RECOMMENDED (most popular titles on the enabled
  services in the viewer's top three genres; liked counts 3, watchlist 2, watched 1; saved titles left out).
- Long titles wrap to two lines. Test hooks: `--ez title true`, `--ez seeall true` (Today page open).
- NOT seen on screen: the stick was asleep. Build compiles, installs, and the two new requests were checked
  from the computer. Nothing here has been run on the TV yet.

## 2026-11-25, 7:00 PM — Separate pages, richer title page, Lite mode

- Two side pages: Movies & Series (Left from the first app) and News/Today (Left again). Each has its own
  switch in the Control Center (`movies_on`, `today_on`). Hooks: `--ez today true`, `--ez news true`.
- Title page: poster, age rating, scores (Rotten Tomatoes, IMDb with votes, TMDB, JustWatch, streaming chart
  rank, days in top 10), WHERE TO WATCH with STREAM always first, then RENT and BUY; apps on the stick first.
  A link only the browser would take counts as not installed. Lists show IMDb beside the Tomatometer.
- Back from a streaming app opened here: focus lands on "Mark watched" (apps do not share watch history).
- Lite mode (Control Center switch, pref `lite`, hook `--ei setlite 1|0`): plain dark background, flat panes,
  no weather, no side pages, no background fetching. Measured after forced GC: 61 MB vs 88 MB in full mode.
- Seen on screen: screenshots 110-116 (taken with Night dim on). Not tested: anything needing key presses,
  including opening a title in a streaming app.
- 7:10 PM: removed the "focus lands on Mark watched after returning from an app" behaviour at the owner's request; watched is only ever set by hand.
- 7:20 PM: edit mode, Fast-forward sends the app to Utilities (prefs to_utilities / to_home); in Utilities, hold OK moves an app to the home screen. Edit hint shows the new key. Moves themselves not tested (need key presses).
- 7:35 PM: Control Center rows reordered (Sleep timer, Utilities, Edit apps / Night dim, Quiet, Wallpaper).
  Lite mode now asks first; turning it on deletes saved headlines, charts, logos and posters, closes idle
  background apps (killBackgroundProcesses, not the Resume app; new permission KILL_BACKGROUND_PROCESSES) and
  rebuilds the home screen bare. Turning it off refetches. Turning Lite on was NOT run after this change.
- 7:45 PM: Lite mode background is black with a generated grain texture (liteTexture in MainActivity), not flat.

## 2026-11-25, 8:25 PM — Watch Next redesign, Daily Brief, More apps, notices

- Pages renamed: Watch Next (movies and series) and Daily Brief (news and weather). Slides use one hardware
  layer (no per-frame redraw); switching between the two slides both at once.
- Watch Next: FOR YOU (quick buttons for Watchlist / Liked / Watched / Disliked, Recommended, Watchlist,
  Liked), then per country TOP MOVIES and TOP SERIES (20 each), then SMART PICKS and GENRES (10 each, a title
  appears once). Lists come from Charts.CATS (30 lists, toggles `cat_<id>` in Customize), one request per
  country, limited to the viewer's services. Countries after the first get the top lists and cinemas only.
  Heading rows are selectable: OK opens the 60-title "See all" page. Long pages are built in steps.
- Dislike button on the title page: hides the title from lists and counts against its genres.
- Daily Brief: topic colours, larger lead headline with its picture when the feed has one (downsampled).
  Optional sources added for the US: NYT, WSJ, FT (public headline feeds, no login).
- Utilities renamed More apps: full app tiles with names below, scrolling. Edit mode key label updated.
- Toasts replaced by a glass notice capsule (MainActivity.notice).
- Fixed: screensaver crash at 18:52 (bundled font failed to load after shrinking; now falls back).
- Seen on screen: Watch Next top, Customize, the old Utilities page. NOT seen: Daily Brief pictures, More
  apps tiles, the notice, See all via heading, page-to-page slide. The owner was using the stick, so
  hook-driven captures were stopped.
- 8:45 PM: seasonal smart picks (Charts.CATS field 7, "MM-dd:MM-dd": holidays, spooky season, Valentine's,
  awards season, summer blockbusters) show only in season. Daily Brief: topic headings are selectable and
  open the outlet's 24 headlines; "IN THE NEWS NOW" row lists names covered by 2+ outlets in 3+ stories and
  opens the matching headlines. Sheet scrolling lists now clip and fade at their edges (More apps overlap).
  None of this was seen on screen (owner using the stick).
- 9:00 PM: focus on Watch Next / Daily Brief is lit glass (Frost.glass) for titles, buttons, pills and headings; a selectable heading is now a capsule around its words instead of a full-width band. Seen on a title-page button (screenshot 140); the heading capsule itself was not seen.

## 2026-11-25, 9:35 PM — Profiles, search, refined picks, keyword news

- Profiles (Profiles.java): "Who's watching?" screen on start and after sleep; each profile has its own
  settings file (main keeps `tvhome`, others `tvhome_<id>`), so wallpaper, dock, lists and toggles are
  separate. Global file `tvhome_global` holds the active profile and the PIN. Control Center: Profile chip,
  Kids lock chip (sets or removes a 4-digit PIN).
- Praveen: picture from the owner's photo (res/drawable-nodpi/profile_praveen.webp). Anaisha: child profile:
  home shows only apps put there (seeded with Netflix, Disney+, Prime Video if installed), no Daily Brief,
  Watch Next shows only the "kid" lists (TV-Y / TV-G / G: little ones' shows, Bluey, Dora, family films,
  cartoons, new, holiday cartoons), no recommendations. With a PIN set, leaving her profile or opening the
  Control Center from it needs the PIN.
- Watch Next: Search button (text page in the sheet, results as a list), recommendations now score candidates
  by all genre weights (likes add, dislikes subtract), ratings and popularity, with an IMDb floor of 6.5.
- Daily Brief: "My keywords" in Customize; a MY TOPICS row lists headlines mentioning each (whole words).
- Seen on screen: the picker (screenshot 151). NOT tested: switching profile, the kid home and lists, the PIN
  pad, search, keyword rows.
- 9:45 PM: Anaisha's profile picture added from the owner's photo (profile_anaisha.webp).
- 9:55 PM: round profile-picture button on the home top bar between Resume and the gear; OK opens the picker. Hook: --ez closepicker true.
- 10:05 PM: hidden revert option. Hold OK on the gear in the Control Center, enter the code (MainActivity
  REVERT_CODE), then choose: switch the launcher off (Home redirect and helper stop via log tag TvHomeCmd
  "stop-helper", Amazon screensaver restored if permitted, Amazon home opens), or the same plus Android's
  uninstall prompt. It does not re-enable the 14 debloated packages (that is restore.sh, from a computer).
  NOT tested: running it would switch the launcher off on the owner's stick.
- 10:15 PM: hidden revert option removed entirely at the owner's request (code, page, helper command).

## 2026-11-25, 10:40 PM — Public copy prepared (not uploaded)

- Separate git worktree `fire-tv-cleanup-public`, branch `launcher-plus`, from upstream HEAD ab4d9bf. The
  owner's stick keeps the personal build from `fire-tv-cleanup`; nothing from the public copy was installed.
- Public-only changes: profiles stored on the stick (add, rename, colour, child on/off, remove; photos only
  from git-ignored local files), a child's favourites typed in (no built-in names), PIN reset on the TV
  (Menu on the PIN pad, a multiplication sum), empty weather place and second clock defaults, README section
  and docs/launcher-plus.md. No names, photos, town or stick address remain (scanned).
- It builds; the build is copied to firetv-clean/public-release/tvhome.apk (debug-signed). It has NOT been run
  on a TV. Changes are staged but not committed: no git name or email is configured on this Mac.
- 10:50 PM: public copy committed on branch launcher-plus (author Rohan). Not pushed: no fork remote yet.
- 11:20 PM: voice search checked: the stick offers no speech recogniser or microphone to apps (no RECOGNIZE_SPEECH activity, no RecognitionService, no microphone feature). Text pages now open the keyboard by themselves so the Fire TV keyboard can take dictation from the remote; whether dictation works with the Alexa packages switched off is untested. Personal build only.

## 2026-11-25, 11:50 PM — Extras with switches (personal build only)

- Control Center chips are now Watch Next, Daily Brief, Profile, More settings. "More settings" page holds
  Kids lock, World clocks, Lite mode, Theme (Blue / Warm / Cool / Mono: the colour of focus light) and the
  extras (Extras.java), each a switch:
  on by default: Tonight button (from 6 PM: new episodes, else first unwatched watchlist title, else first
  recommendation), New-episode alerts (episode counts of liked/watchlisted series, checked hourly), Mood
  buttons (five random picks from the top forty for a mood), Family night list, Guest profile (cleared when
  the stick sleeps); off by default: Smart dock order (per time of day, from launch counts), Morning screen
  (Daily Brief after a wake before 10 AM), Sounds.
- Hooks: `--ez extras true`, `--ei mood N`. Seen on screen: home with Tonight button, Control Center, More
  settings, Watch Next with moods, a mood page, Daily Brief (screenshots 160-165). NOT tested: toggling,
  themes other than Blue, sounds, guest, smart dock, morning screen, new-episode flagging (needs a series to
  gain an episode).
- Nov 26, 12:05 AM: marking a title (watched, liked, disliked, watchlist) now removes it from Recommended immediately; the refreshed list follows from the network. Not tested with the remote.

## 2026-11-26, 12:40 AM — Second batch of extras (personal build only)

- New switches in More settings (Extras.java). On by default: More like this (title page button: same kind,
  shared genres, on your services), Follow people (director and leading cast on the title page; a person's
  page with Follow; FROM PEOPLE YOU FOLLOW in For You; person lists use personId "tp<id>"), Two-person match
  ("Match for two" at the top of Watch Next: ten titles, each viewer votes, then what both chose), Pick-up
  reminders (a series opened in a streaming app from here, 14 days later, shown for 3 days once), Glance
  board (while idle: coming hours, a rotating headline, tonight's pick under the clock).
  Off by default: Living wallpaper (skyline by time of day; a darker photo in rain, snow, storm or fog),
  Seasonal dress (SeasonView: snow Dec-Feb, leaves Sep-Nov).
- JustWatch's similarTitlesV2 returned nothing, so "More like this" is computed from genres.
- Hooks: `--ez match true`, `--ez glance true`.
- Installed, no crash in the log. NOT seen on screen: the stick was asleep. Nothing here has been run.
- Nov 26, 1:05 AM: people have their own page (portrait, year of birth, short biography, Follow, FILMS and SERIES lists) from JustWatch Person content; portrait fetched as WebP because the AVIF the source names cannot be decoded on Android 7. Hook: --ez person true (with a title page open).

## Taste profile, Year in review, Badges, Share watchlist (25 Nov 2026, late)
Four more extras, each with its own switch (More settings > Extras), all on by default, hidden on a child's profile.
Reached from a new "YOURS" row at the top of Watch Next.
- Library entries now also keep: when watched, when first marked, leading people, minutes, IMDb score. Older
  entries were dated on first load (pref `marks_since` holds the day the year page was first opened).
- `Taste.java`: stats, badges (16), watchlist code (`WN1-…`, base 36 of the source's ids), and the drawn charts
  (Wheel, Columns, Medal, Code).
- `Qr.java`: QR encoder (byte mode, lowest correction level). Checked module-for-module against the Python
  `qrcode` library at 15 sizes from version 1 to 40.
- Today modes: -7 taste (part 1 = badges first), -8 year (part = years back), -9 share. "Surprise me" uses mode -6.
- Test hook: `--ei own -7|-8|-9 [--ei part N]`. Screenshot helper: `firetv-clean/shots.sh name "cmd"…`.
- Not tried with the remote: Import a code, Surprise me, badge notices, scanning the QR with a phone.

## Quick menu on hold OK (26 Nov 2026)
Extra `x_menu` (on by default). Hold OK on an app tile opens `Sheet.appMenu(pkg)`: Open, Move (edit mode, as
before), Send to More apps, Stop it, Clear saved data (asks first), Uninstall (downloaded apps only; the system
asks), App info. Folders and a child's profile still go straight to edit mode; with the switch off, so does everything.
- Stop and Clear run `am force-stop` / `pm clear` through `LocalAdb` (`MainActivity.runShell`, 8 s). If that
  is refused: Stop falls back to killBackgroundProcesses, Clear opens the system's app page.
- Also fixed: Back on Watch Next now restores the page underneath exactly (snapshot stack in `Today.push/pop`).
- Test hook: `--ez appmenu true`. Installed with the stick asleep: not seen on screen, nothing tried with the remote.

## Working without a computer (26 Nov 2026)
The owner will not have a computer session once the app is final, so nothing may depend on one.
- Re-tested: the stick's ADB service answers a handshake from the Mac (AUTH) but sends nothing back to the same
  handshake from the stick itself, with or without a computer connected (raw CNXN via `toybox nc 127.0.0.1 5555`,
  run detached). So no app on this stick can run shell commands or start the helper. `LocalAdb.state` records it.
- Quick menu adapts: with no shell it offers "Close it in the background" (killBackgroundProcesses) and
  "Force stop or clear data…" (the system's page for the app) instead of doing those itself.
- More settings > HOME BUTTON shows Instant / About 5 seconds / Not checked yet, from the last Home press
  (pref `home_fast` in "tvhome", cleared at boot). OK opens `Sheet.homePage` with the one command.
- The start script is on the stick: `sh /data/local/tmp/fast-home.sh` (copy in `firetv-clean/fast-home.sh`).
  Any ADB app on a phone on the same Wi-Fi can run it after a restart. Not tried from a phone.
- Still computer-only: undoing the debloat (`restore.sh`), installing a new build.
- Glance board moved down 30dp: it overlapped the weather line. Test hook: `--ez homehelp true`.

## Instant Home cover, new More settings, video testing (26 Nov 2026, morning)
- Fast Home without a computer: three routes tested. (1) ADB from the stick over every address incl. IPv6: refused.
  (2) Asking for the launcher 9 ms after the Home press: still held 5 s. (3) `HomeCover`: a draw-over window that
  mirrors the launcher's own views and passes keys to them until the real activity arrives. Works: cover up 0.3 s
  after Home, focus moved on it, real screen took over at 5.3 s. Needs once: `appops set com.gathin.tvhome
  SYSTEM_ALERT_WINDOW allow` (done on this stick; survives restarts). Extra `x_cover`. Used only when the helper is
  not running. Not yet tried: opening an app from the cover, the Control Center on the cover, a real restart.
- More settings rebuilt: groups (General, Profiles, Look and sound, Home screen, Watch Next, Your pages) as even
  dark cards, two-line rows, drawn switches, values with chevrons; sheet widens to 560dp; Theme cycles in place
  (home screen rebuilt on closing). Glass in scrolling lists now repaints on scroll (was the pale-rows bug).
- Picker: nothing drawn over it; chosen picture grows, home settles in underneath; avatar no longer clipped.
- Watch Next: wide search field first; list headings no longer squeeze "See all". Daily Brief: a YouTube button
  per block (first video for "<outlet> <topic> news live"). Apps without artwork get a tile in their icon's colour.
- Testing: `firetv-clean/vid.sh name seconds "cmd"…` records the screen and makes a sheet of frames;
  `frame.py` pulls one frame. Always bring the launcher forward first (`am start` + closepicker) before keys:
  one recording sent keys to Amazon's home screen and opened an advert.

## Raising the weak rubric areas (26 Nov 2026, late morning)
- `firetv-clean/uat.sh [flow…]`: scripted acceptance run, 12 flows driven with key presses on video (quickmenu,
  settings, taste, badges, import, match, search, person, kid, cover, news) + crash and front-activity check.
  All ran with 0 crashes. Known script limits: a held OK cannot be injected (menu opened by hook); search/news/
  person key paths still need tuning; Home must be pressed from another app, not from Amazon's own screens.
- Cover proven end to end from YouTube with the helper killed: up 0.25 s after Home, dock moved on it, Prime Video
  chosen on it opened when the hold ended (5.4 s after Home). Not tested across a real restart.
- `./gradlew testDebugUnitTest`: 6 JVM checks (watchlist code round trip and limits, share text size, QR sizes and
  a reference row). `firetv-clean/smooth.sh`: frame times via gfxinfo.
- Smoothness, median / 99th ms per frame, before -> after: Watch Next 32/53 -> 19/28; Daily Brief ~21/85 -> 17/19;
  More settings 25/36 now; dock 12 median with 65-113 ms hitches. Causes fixed: fading edge on the pages (second
  surface every frame), a shadow under every line of text (cache thrash), every row repainted on scroll, and the
  seasonal particles redrawing the screen 60 times a second (now 20, and none under a full page).
- Still open: split Today.java; dock hitches; offline fallback if the charts source fails; restart test.

## IPTV player, first build (26 Nov 2026)
Lives in the launcher's APK as its own tile and task ("IPTV"), so it shares Watch Next's data, lists and look.
- `Xtream.java`: account (typed on the TV, kept in private prefs "iptv", sent only to the provider) and the three
  catalogues over the Xtream Codes player API; lists cached on disk and read as a stream; name cleaning and matching.
- `IptvActivity.java`: sign-in, home (Live TV / Movies / Series, Continue watching, Favourites), a section with
  categories and a list or poster grid, title pages, series seasons and episodes, search.
- `IptvPlayer.java`: Media3 ExoPlayer 1.4.1 (HLS, MPEG-TS, MP4/MKV). Glass controls over full-screen video:
  transport bar, accelerating scrub with a time bubble (seek on release), options sheet (audio, subtitles + size,
  picture, speed, timer, stop after episode, next/previous episode), channel list overlay, channel up/down,
  previous channel, resume, next-episode countdown, retry and plain-stream fallback for channels.
- `IptvStore.java`: favourites, resume positions and Continue watching per profile; picture cache.
- Link to Watch Next: an IPTV title page looks the title up in the launcher's source (scores, age, genres, plot,
  poster, director and cast; cast opens the launcher's person page), shares watchlist/like/dislike/watched, and has
  a Trailer button. The launcher's title page shows "Play on IPTV" when the account has that title.
- Testing: `firetv-clean/mock_xtream.py` (account test/test, public test videos) + intent extras `test_server`,
  `test_user`, `test_pass` (only when no account is saved) and `test_signout` (test account only); `--ei section N`,
  `--es find words`, `--es item kind:id`. Verified on video against the mock: sign-in, Live list with now/next,
  channel play, zap, channel list, subtitles shown, film page with launcher data, play, scrub, options sheet,
  resume, series page, episode play, next-episode card. No crashes.
- Not built yet: full guide grid, catch-up, multi-view, sports page, skip-intro markers, preview thumbnails,
  unified search from Watch Next, PIN on categories. Not tested: a real provider, large lists (10k+), MKV/MP4
  files, "Play on IPTV" from the launcher, cast link into the launcher, favourites via Menu, IPTV search screen.
- The Fire TV keyboard offers voice typing with the remote's microphone button (seen on the sign-in screen).

## IPTV, second build (26 Nov 2026, late morning)
The owner signed in with a real account: 14,898 channels, 66,656 films, 18,055 series. The first build held the
lists in memory and searched on the main thread: stuck "Loading", a not-responding dialog, a reset.
- `IptvDb.java`: SQLite store (items, categories, schedules). Import streams the provider's reply; all three
  libraries take about 90 s once. Lists are read as row numbers + 48-row pages. Version 4 adds quality (`q`),
  `genre` (series) and `lang` per title and per category.
- Refresh policy: on adding the account, on request, or when older than the chosen days (Never / 3 / 7). Never
  on opening. `Xtream.refresh/due/checkAccount`.
- `IptvActivity` rewritten: glass bar with Home / Live TV / Movies / Series, Search in its own capsule, the
  profile picture (opens Settings). Home rows: Continue Watching, Your Watchlist and Recommended for You (the
  launcher's lists, matched to the account), Favourites, New Films, New Series. Library: category sidebar,
  poster grid, Sort and Filter drop-downs (7 orders; quality, rating, year, genre), schedule pane for channels.
  Settings: refresh, languages, grouped Hide categories, previews, clear, account, Sign out.
- Languages: detected from bracket notes in titles and from category names (incl. network names); the owner's
  choice (English, Hindi, Bengali set on request) filters lists, rows, search and the sidebar; titles with no
  stated language are hidden unless switched on. Films shown: 44,419 of 66,656.
- Look: the launcher's own Frost glass for the bar, cards and selection (white light, not the theme colour);
  posters get a blurred halo in their own colour; screens slide and fade without blinking.
- Player: 5 s scrub steps (10/30/60/180 when held), preview pictures via MediaMetadataRetriever (only with 2
  streams or "try anyway"; this account allows 1), sound presets (Equalizer + LoudnessEnhancer).
- Launcher: Home pressed with a page open now slides it away (an intent with no extras = Home). Title page
  offers "Play on IPTV" or "On IPTV · N versions" (opens IPTV search). New IPTV banner and icon
  (`firetv-clean/make_iptv_logo.py`).
- Tests: 9 JVM checks. Videos in `firetv-clean/videos/iptv-*`. Not driven: filter menus, hide categories,
  search query, sound presets, previews, "Play on IPTV", Home-from-page, new logo on the tile.
- Open: same title in several languages shown as separate posters; smart genres; online subtitles (needs an
  OpenSubtitles key from the owner); upscaling; app switcher; guide grid; catch-up; edit-mode bug on the home
  screen reported by the owner, not investigated.

## 26 Nov 2026, afternoon: IPTV third build, universal search, VPN, screen checker, one-command install

Install or update any Fire TV: `fire-tv-cleanup/install.sh <tv address>` (run against this stick: worked).
A ready-built copy of the app is kept in `fire-tv-cleanup/dist/tvhome.apk`; `--undo` removes everything.

Tools added in `firetv-clean/`: `build.sh` (build, unit tests, install, restart helper), `audit.sh "label" [cmds]`
(asks the app to check the screen in front), `shot.sh name [cmds]`, `frames.sh name t1 t2…`, `iptv_uat.sh`.

`UiAudit.java` (in the app, all three activities): on `am broadcast -a com.gathin.tvhome.AUDIT` it walks the
screen in front and logs (tag UiAudit) text cut at the side or bottom, short labels shortened, words broken
across lines, text under 10sp, text on or touching other text, and selectable things whose rim would be cut by
a padded row or a clipping edge. Its "rim" warnings are false alarms where a button does not grow when selected
(the Watch Next pages). It found, and these were fixed: "Welc" on the welcome card, a cast name cut off, "Mark
watched" pushed off its row, a name broken across lines, CLOCKS touching its value, Profile squeezed by VPN.

IPTV (all seen on video or screenshots from the stick unless marked):
- One poster per title: the same film in several languages or qualities is folded into one (`IptvDb.select`
  with `Xtream.rank`: the owner's languages in their order, then quality). 66,656 films show as 36,548 with
  English + Hindi chosen. A poster says "3 versions"; the title page has a Version button.
- Watchlist and Recommended rows pick the best version by that rank (English titles no longer come up in
  Telugu or Turkish).
- Scores on posters (IMDb, Rotten Tomatoes) from Watch Next's source, looked up once per title when its poster
  rests on screen, kept in a `meta` table; the provider's own rating stands in until then or when the source
  does not know the title. The same lookup supplies a poster where the provider's is missing or dead.
- Title page is built once and filled in place (no redraw when scores, cast or episodes arrive); series get a
  "Play S1 · E1" / "Resume" button; cast row scrolls; choosing a version keeps the page.
- Library screen: the category sidebar slides away when the selector enters the list and back on Left or Back;
  six columns; lists are cut under the top bar by a clipping window; the buttons fade as the list scrolls.
- Sort and Filter: the Sort button names its order; Filter turns amber and counts what is on; a Language
  filter ("one language for now", also a pill on Home) stands in for the Settings choice; drop-downs show the
  screen behind them blurred, not the wallpaper.
- Live TV: sections instead of 158 categories (your languages first, then Sports, News, Kids, Movies, Music,
  Entertainment, Documentary, 4K, then regions, then Other), a Recent list, a Category button inside each
  section; rows of ##### are left out; adult categories are kept out of sections, and off entirely on a kid's
  profile.
- Home rows end in See all (watchlist, recommended, favourites as a grid; new films and series open the
  library newest first). A bug that sent See all to another tab is fixed (the selector fell onto a tab button).
- Welcome card for about a second on opening; neutral smoked-glass buttons (no colour from the wallpaper);
  nothing is cut at a padded row any more (the cropped selection rings); new glass icon with a colour glow.
- Player: controls now hide by themselves after a seek or after un-pausing (the timer was only started when
  the player was already "playing"). 5-second scrubbing confirmed on a real film.
- Not verified: the grouped Hide categories flow, Schedules download (this provider sends no schedule),
  preview pictures (account allows one stream), sound presets by ear.

Home screen:
- Search: a button on the home screen opens a centred pane (as a desktop's quick search). Before typing it
  lists Your watchlist, Watch Next, Daily Brief, IPTV sections, Control Center; with words it shows Your
  watchlist, Apps, IPTV, Films and series, then "Open your watchlist", "Search IPTV", "Search YouTube".
  The keyboard comes up, so the remote's microphone dictates. Hook: `--es search "words"`.
- Control Center: VPN tile (state, opens Surfshark or NordVPN, or their Appstore pages); Night dim moved to a
  round button in the header; weather line is text only; panel 424dp wide so three clocks fit.
- YouTube is opened the ordinary way and given the video 2.5 s later, so it has its signed-in account back
  before it plays. Not verified against a Premium account.
- A person's page asked for from IPTV opens directly even if the home screen had been closed meanwhile.
- Watch Next title page: play buttons on one line, marks on the next; cast names shown whole or not at all;
  no text under 10sp.

Mistakes made while testing, and the rule from them: blind key sequences strayed into Settings (started a list
refresh, changed "Refresh by itself", the unstated-language switch and the Movies order; all put back and
checked in the saved values), and commands were sent while the owner was using the TV. Open screens through
hooks (`--ei section`, `--es item`, `--es find`, `--es search`, `--ei newest`), never press OK on a guess, and
do not drive the stick while it is in use.

Open: filtering and sorting by IMDb / Rotten Tomatoes across the whole library (scores exist only for titles
already looked up); online subtitles (needs the owner's OpenSubtitles key); guide grid, catch-up, multi-view,
PIN on categories; the home-screen edit-mode bug (not investigated); release signing and splitting the largest
files (`IptvActivity`, `Today`) before calling the code production-ready. Dropped by the owner: upscaling, app
switcher.

## 26 Nov 2026, later: search routing (the Drishyam cases), scores for the whole library

Test set: "drishyam" = six real films (2013 Malayalam, 2015 Hindi remake, Drishyam 2 2021 and 2022, Drishyam 3
and Drishyam: The Conclusion 2026) and 19 provider entries. Faults found and fixed, checked on the stick:
- A title a year either side counted as the same film, so Drishyam 2 (2021) and (2022) swapped scores and
  "Play on IPTV" targets (416 film names in this library occur one year apart). Now the same year wins; a year
  out counts only when exactly one entry is that close (`IptvDb.matches`, `IptvActivity.pick`).
- Search obeyed the language filter, so with "English only" nothing Hindi or Malayalam was found. Search (home
  pane and IPTV tab) now looks at the whole library; the owner's languages only decide which version leads.
- Result rows were told apart by name, so the selector could land on the other "Drishyam" when the catalogue's
  answers arrived. Rows now carry their own identity.
- A channel chosen in search opened the IPTV search page; it now plays. "On IPTV · N versions" on a Watch Next
  page opened a search; it now opens the title's page on the best version.
- "Drishyam Hindi (2015)" was a title of its own. Names that end in a language and have a same-year twin
  without it are folded into that title at import (42 here), and once for the saved lists; stray " ." tails go.
- Scores saved under the old rule are discarded once (`folded_names2`).
13 JVM tests now (four from this family).

Scores for the whole library: while the IPTV screen is in front (not during playback) titles without scores
are looked up about one a second, newest first (`fillScores`, `IptvDb.lacking`); Settings shows the count and a
switch. Filter > Rating offers IMDb 6/7/8 and up (IMDb where known, provider's rating until then) and Rotten
Tomatoes 60%/80% and up (only where known); "Best rated" orders by the same. Queries tried on the catalogue
copy (about 60 ms); the Rating menu and the Settings row have not been looked at on the stick.

Catalogue sweep for other edge classes (counts in this library): 3,818 groups of exact copies (same language
and quality); 860 films and 3,741 series with no year; 12,281 of 14,898 channels with no logo; 3,888 films with
no poster; 3,184 films with no stated language; 7 names that reduce to nothing (non-Latin) and fold together;
83 names shared by a film and a series in one year; 4 impossible years. None of these is handled specially yet.

## 26 Nov 2026, evening: brief for 10/10, step 0 (safety net)

`firetv-clean/TEN-OUT-OF-TEN.md` is the brief. Owner's decisions: only the public guide as a backup; none of
the other five ideas; nothing that uninstalls the app (same signing key). This stick is the owner's brother's;
the owner will set up his own stick later with `install.sh`.

Step 0 done and used on the stick:
- `--es snapshot save|restore` on IptvActivity keeps and puts back the settings a test may disturb (languages,
  hidden categories, refresh interval, this profile's IPTV settings); never the account. Proved: a test that
  cleared the quick language was undone by restore (checked in the saved values).
- `--es menu sort|filter|category|version`, `--ei pick N`, `--ez closemenu true`: every drop-down opened and
  chosen from without a key press. With them the Rating menu (IMDb 6/7/8+, RT 60/80%+), the blue "on" filters,
  the red Clear, and the Settings scores row (129 looked up) were seen on screen; checker clean on each.
- The checker now also reports a screen where nothing is selected.
- `fire-tv-cleanup/tools/fast-home-watch.sh <address>…` keeps the fast-Home helper running on any number of
  sticks from a computer on the same Wi-Fi (not installed as a background job; needs the owner's yes).

## 26 Nov 2026, afternoon on the second TV: watcher, transfer, welcome, icon

- The stick is the owner's brother's (he has four); it was moved to an LG TV. The owner will set up his own later.
- Background job on the owner's Mac: `~/Library/LaunchAgents/com.gathin.firetv-fasthome.plist` runs
  `~/Library/Application Support/FireTVFastHome/tools/fast-home-watch.sh <stick address>` (a copy outside this
  session's folder; README there says how to add a stick or remove it). Proved: the helper was stopped on the
  stick and the job restarted it within a minute (`watch.log`).
- Stick-to-stick transfer (`Transfer.java`; IPTV Settings > Send this setup / Receive a setup; "Receive from
  another TV" on the sign-in screen). The receiver shows 8 digits; the sender locks the setup with a key made
  from them (PBKDF2 + AES-GCM) and delivers it to whichever TV on the /24 is waiting on port 47815. Carried:
  the IPTV account, languages, hidden categories, each profile's settings and lists; not carried: saved
  catalogues, pictures, weather, news, app habits. Sending is a copy; "Send, then sign out here" is separate.
  Tested: 3 JVM tests (opens only with its code; altered is refused); both directions on the stick against
  `firetv-clean/transfer_standin.py` with a test payload that carries nothing (right code accepted, wrong code
  refused, the stick found the Mac by scanning). Not tested: a real transfer between two sticks.
- IPTV Home has "From People You Follow" beside "Recommended for You" (not seen on screen this run).
- Scores: IMDb in its yellow, Rotten Tomatoes red (60%+) or green; the tab on a poster shortens itself to fit
  (seen in the grid as numbers only before the last change; the "IMDb 9.0 · 97%" middle form is not yet seen).
- Title page: the cast row is cut at its own edges, so names scrolled away no longer slide under the poster
  (seen unscrolled; not driven to scroll). The checker now reports a button lying over a picture.
- Welcome: no box; the mark arrives, "Welcome" and the name rise under it, then it opens onto the screen
  (one frame seen in a recording; the rest of that recording was the app's cold start, black for about 3 s).
- Icon: near-black field, smoked-glass screen edged in gold, thin wide capitals (`make_iptv_logo.py`).
- 16 JVM tests.

## 26 Nov 2026: Filter stays open, sideways stays in the content, ruby in the icon

- Filter menu: after a choice it reopens on the row just set, so several filters are set in one visit; Back out
  of a filter's choices returns to the Filter menu; Back from the Filter menu closes it and the selector is on
  the Filter button. Seen through hooks: Rating then Quality set in one visit (1,709 then 96 titles), "3 on".
  Not driven: Back from a sub-menu, and the Language choice (which redraws the library, then reopens the menu).
- Left and Right no longer leave the screen under the tabs (`root.focusSearch`): at the end of a row the selector
  stays. Seen: eight Rights in the Movies grid end on the sixth poster, still in Movies. Not driven: Home rows,
  Live TV, Settings.
- Score tab: all three forms seen ("IMDb 6.1 · RT 50%", "IMDb 6.6 · 37%", numbers only on the narrowest).
- Icon: ruby play mark in a hairline of gold, a low ember of ruby in one corner.
- Settings saved before the run and restored after (the owner's quick language was Hindi; confirmed back).

## 26 Nov 2026: search has a Watch Next section

The search pane's first section is now WATCH NEXT: it looks only inside Watch Next (your watchlist, liked and
watched, then recommendations, titles from people you follow, and the charts it is showing; `Charts.shown()`),
answers at once, and says where each title sits. The catalogue section is now "EVERYWHERE ELSE" and leaves out
what Watch Next already listed.
The search box inside Watch Next opens the same pane in a Watch Next-only mode (`show(words, true)`; hook
`--es searchnext "words"`): only the WATCH NEXT section (up to 30), then one row "Search everywhere for …" that
reopens the full search with the same words. A pane now always starts empty (no results left from the last search).

## 26 Nov 2026: search simplified; Apple TV focus look

- Search pane rewritten (`SearchOverlay.java`): the home screen's own glass; two sections only, IN WATCH NEXT and
  FILMS AND SERIES, each row a quiet round mark, the title and a short note. Choosing a title never opens an app:
  it opens the title's page in Watch Next, where the service (or IPTV) is chosen. No apps, no IPTV titles, no
  "Go to" list. At the foot, "SEARCH ELSEWHERE": YouTube and IPTV with the same words (the only rows that leave
  for an app, named as such). Seen on the stick before the last two changes.
- From tvOS guidance (focus gives depth and the focused item grows; lockups need room to grow; 60/80 pt safe
  margins): in IPTV a selected button, row, tab, category or card is now white with dark words (`lit` + `ink`,
  given back by `calm` when the selector leaves); text boxes keep a dark look with a bright edge; the poster halo
  is quieter. Installed, NOT looked at on the stick: the owner now checks changes himself and asked for no more
  screenshots or test runs unless he says so.

## 26 Nov 2026: update prompt; voice search test set up

- `firetv-clean/UPDATE-PROMPT.md` (1,768 lines): rules, design tokens, components, every screen, navigation
  rules, what research says about TV viewers, speed and memory budgets, code structure, edge cases, order of
  work, then appendices generated from the source by `firetv-clean/prompt/build_prompt.py` (269 code sites, a
  checklist for 45 screens, the hooks, and the colours, sizes and durations the code uses today).
- Voice search from the home screen: the microphone button belongs to Alexa. A detached job on the stick
  (`/data/local/tmp/voice-capture.sh`, about 30 minutes) saves the system log when Alexa's search results screen
  next opens, to `/data/local/tmp/voice.log`, to see whether the spoken words are visible. If they are, the Home
  helper can route them into the search pane; if not, it cannot be done without Amazon.

## 26 Nov 2026: update prompt started (M0 held, first of M3 and M6 done)

The owner said to start `UPDATE-PROMPT.md`. The stick had the Apple TV app in front, so nothing on screen was
measured or opened; M0's numbers are still to be taken when the TV is free. The app's process was not running
at the time (Fire OS had closed it in the background). Done without the screen, installed silently:
- Start: the welcome is now the first thing drawn; tabs, database and first rows are built right after that
  frame (`onCreate`). The window starts in the welcome's own near-black (`Theme.Iptv`). Not timed yet.
- Memory: pictures held in memory are released when the screen is hidden (`onTrimMemory` in both activities).
  Saved pictures are capped (past 60 MB the least recently used go, down to 40 MB; `IptvStore.tidy`).
- Data: index on (kind, plain, year); titles whose names have no Latin letters or digits keep an identity of
  their own (`Xtream.identity`) instead of folding into one; years outside 1900..next year count as no year.
  Saved lists are brought into line at each start, off the main thread (`IptvDb.ensureIndexes`).
- Scores: after three failed lookups in a row the background fill waits ten minutes.
- Grid: fixed size and a small view cache, for fewer layout passes.
- 18 JVM tests. No voice search had been captured (`/data/local/tmp/voice.log` absent).

## 26 Nov 2026, late afternoon: measured, grid made smooth, handoff written

- TV was free: M0 measured. Cold start 1,076 / 596 ms, warm 134 ms; memory 116 MB (IPTV Home), 130 MB (grid),
  122 MB (home screen). Poster grid before: 87 % late frames, median 20 ms, 95th 89 ms.
- Cause: every move of the selector and every arriving poster asked for a layout of the whole screen
  (background none↔drawable, `setForeground`, `ImageView` picture size). Fixed (always-attached edge and halo
  shown by alpha; `Art`; `clear()`; pages read ahead; glass scroll listeners removed). After: 14 % late going
  down, 8 % back up, median 10 ms, 95th 23 ms.
- Checker over ten screens: clean except a cut Version button on a film page with Resume and Start over; the
  action row now scrolls inside its own edges (not looked at).
- Voice search: a real one was captured. The log shows Alexa's results screen opening but never the words, so
  it cannot be routed into our search from the log. Only an accessibility service reading Amazon's screen could;
  not built, owner to decide. Capture script and log removed from the stick.
- `firetv-clean/CONTEXT.md` is the handoff for a new session; test recordings deleted (110 MB); a copy of the
  catalogue kept in `firetv-clean/catalogue-copy/i.db`.

## 26 Nov 2026, evening: moving apps on the home screen fixed; Watch Next focus without layouts

Edit mode ("moving apps didn't work perfectly") was read case by case. Found and fixed:
- **Smart dock order on**: a move in the dock snapped back at once, and the saved order was overwritten by the
  habit order. While editing, the dock now shows the saved order (`AppAdapter.reload`, `setEditMode`).
- **Selection hopped away on every move** (and on entering and leaving edit mode): all tiles were thrown away and
  rebuilt, so the selection went to another tile or the top bar for a moment and was fetched back after layout.
  Tiles now have stable ids, so the moved tile keeps the selection (`getItemId`; `onBindViewHolder` keeps the
  selected look; `focusAfterLayout` only re-dresses it).
- **An app moved out of the dock could vanish**: a built-in app, or any app in a child's profile, went straight to
  More apps when unpinned. A tile placed in the grid is now marked as belonging on the home screen.
- **Row ends**: Left and Right stopped at the ends of a grid row, and Down did nothing above a short last row.
  Left and Right now run along the whole grid; Down lands on the end of a short last row.
- **"Done" needed two presses of OK** when edit mode was opened from the app menu or the Control Center (only
  the hold-OK entry has an OK to let go first). `startEdit(boolean okHeld)`.
- **Apps not on screen lost their place**: any move forgot pinned apps that were hidden or not installed; hiding
  an app forgot its place. Both lists now keep such entries next to their old neighbour, so Unhide all puts an
  app back where it was.
- Returning to the home screen after the tiles were redrawn re-dresses the tile that kept the selection.
Reasoned through and left as they are: Back and Home mid-move (every move is saved as it happens, nothing is
pending); uninstall while editing (edit mode ends, the tile goes on return); an app installed mid-edit (appears
on the next return, at the end); order after a restart (saved per profile).
The arithmetic is now in `Order.java` (no Android): `step` (where a press sends a tile) and `place` (the two saved
lists). 5 new JVM tests, 23 in all, including 2,000 random moves that must keep every app exactly once.

Watch Next (`Today.java`): rows, list headings and badge cells no longer go between "no background" and a
drawable on focus (`clear()`); the poster, face and news pictures are `Art` views that do not ask for a layout
when their picture arrives. Not measured (TV not free).

Built, 23 tests green, installed once, no crash in the log (Amazon's home was in front). **Not looked at on the
TV.** `fire-tv-cleanup/dist/tvhome.apk` refreshed. Sources before this round: `launcher-backup/2026-11-26-edit/`.
Noted, not changed: in a child's profile, hold OK goes straight to edit mode, where Play/Pause can hide or
uninstall an app. The owner should say whether a child may do that.

## 26 Nov 2026, evening: white words on the white highlight in IPTV fixed with one rule

The owner: "Not readable in IPTV after you made changes. The highlight color is white so is the text."
Causes found in the code (the white look had been installed without ever being seen):
- Settings rows set their value's colour to white right after the row turned white (`setting row`, the worst).
- Words coloured after the highlight was applied (lists filled in late, scores arriving, repaints) stayed light.
- Score words (IMDb yellow, Rotten Tomatoes) are coloured runs inside the text, which a text colour cannot reach.
- Restoring relied on the selector's focus leaving, which a menu row lit by position never sees.
The rule now lives in one place (`IptvActivity.lit`, `keepInk`, `ink`, `calm`; arithmetic in `Ui`):
- The white background is its own class, `Ui.Lit`. Every view given it is remembered.
- Before every frame, each remembered view still wearing it has all words, drawn marks and score runs made
  dark (`Ui.inkOf`: near-black for white and grey words, a deep shade of its own colour for coloured ones);
  each view that lost it gets its colours back. No order of calls or late arrival can leave light on white.
- Score runs are `Ui.Tint` spans that switch to their deep shade on white.
- The checker has a new finding, "LIGHT WORDS ON A LIGHT BACKGROUND", for any words on a light solid background.
- 1 new JVM test (every colour used for words reads on white once inked), 24 in all.
Home screen, by the owner's word ("Block for child obviously"): in a child's profile edit mode only moves;
Play/Pause (remove or hide), Fast forward (to More apps) and Menu (app info) do nothing, and the hint shows
only Move and Done.
Built, 24 tests green, installed once (15:05), no crash in the log. **Not looked at on the TV**: the session that
started this one passed on that the owner allows looking again, but this session may not take that from another
session; it needs the owner to say so here.

## 26 Nov 2026, evening: player remembers audio and subtitles, says why a stream failed; copies shown once

- The owner, after the white-selection build: "Can't open the app no more" (it was restarting during the install,
  whose first attempt had timed out), then "Looks good". No crash or hang was in the log.
- Found while looking for a hang: the new rule coloured a selected button's mark before every frame, and each
  colouring asked for another frame, so a selected Play button redrew without end. Now done once per selection.
- Player: the audio track and the subtitles (or Off) chosen for a film or series are kept per title and put
  back the next time it plays (`onTracksChanged`, `keepChoice`; matching in `IptvStore.pickTrack`: language
  first, then the same place for unnamed tracks; nothing matching leaves the stream's own default).
- Player: a stream that will not play says why (`IptvStore.failWords`): refused by the provider (the account may
  be in use on another screen), gone from the provider, the provider's server, no internet, or a copy this TV
  cannot play (with a pointer to Version). No automatic switching.
- Resume was already saved every 5 seconds and on leaving; "previous channel" (Left) already existed.
- Version menu: copies with the same language and quality are offered once, keeping the one that is open
  (`IptvStore.once`).
- 27 JVM tests. Installed 15:10, no crash in the log. **Not looked at on the TV by this session.**
Not done this round: Live TV backup guide, monograms, channel number entry, PIN; no-year titles; the shared
`Ui` kit and file split; a move animation in edit mode; measuring Watch Next.

## 26 Nov 2026, 15:20: white selection looked at on the TV; stopped when someone picked up the remote

The owner said to look again ("Do all of this in one go"). Looked at, by hooks, with the checker on each
(pictures in `videos/`, new script `look.sh name cmds` = commands + checker + picture):
- IPTV Settings with a row selected (`s1`): dark words and dark value on white. This was the worst case before.
- Tabs and the profile pill (`w0`, `w1`), Sort menu (`s3`), Filter menu (`s4`), Version menu (`s6`), Live TV with
  Category selected (`s7`), search results (`s8`), IPTV Home with a Continue Watching card selected (`e3-left`),
  a film page with Play selected (`s5`): all dark on white, checker 0 "light words" findings on every screen.
- Seen wrong: the play mark on the selected Play button was nearly invisible (`Glyph` ignored recolouring).
  Fixed (`Glyph.setColorFilter`), installed 15:17. **The fixed mark has not been seen.**
- The Version menu showed four different versions with no "another copy" rows.
Then the home-screen edit-mode check was started, and the pictures showed someone using the TV at the same
time (the child's profile, Watch Next, Control Center, IPTV). Driving stopped at once. Three keys of mine landed
on their screens: Right, Left and Back; nothing was pressed with OK and no setting was changed, so the saved
snapshot was not restored (restoring would pull IPTV to the front under their hands).
Not looked at: edit mode, the play mark, the player's new messages and kept tracks, Watch Next timing.
The checker on Watch Next in the child's profile reported "FOR ANAISHA" touching "· UNITED STATES"; in the
picture they sit side by side with a gap, so that one is a false alarm.

## 26 Nov 2026, 15:30: channel numbers; no-year titles checked; install held

- Player, Live TV: typing a channel's number on a remote or keyboard that has number keys tunes to it after a
  pause of 1.5 s ("Channel 104", or "No channel 104 in this list"). `IptvStore.channelAt`. The Fire TV remote
  itself has no number keys, so on it nothing changes. 28 JVM tests.
- Titles with no year that share a name, counted in the catalogue copy: films, 2 groups out of 860 with no year,
  both the same film twice; series, 134 groups out of 3,741, and the samples are the same show in several
  languages (the name carries "(Hindi)", "(Tamil)"…). Folding them as versions is right; nothing changed.
- "Last channel" was already there (Left in the player). Resume was already saved every 5 s.
- **Built but NOT installed**: someone was using IPTV on the TV (15:30). The stick still has the 15:17 build;
  `fire-tv-cleanup/dist/tvhome.apk` is the newer one. Install with `firetv-clean/build.sh` when the stick is idle.
Left for the owner to decide before building: the backup guide's source (it means fetching from a new public
host); what a PIN on categories should lock and with which PIN; whether channels with no logo need a drawn
monogram (cards already show the channel's name where there is no picture; list rows show no logos at all).
Not started: the shared `Ui` kit and the file split (large, and must be checked screen by screen on the TV).

## 26 Nov 2026, 15:40: TV free; play mark and edit mode seen; smoothness measured; stopped again

The owner said the TV was free. Installed (channel numbers), then looked:
- Film page, Play selected (`t1-film`): the play mark is dark and clear on white. Fixed.
- Edit mode (`f1`..`f5`): entering shows the dock in its saved order (the smart dock order is on for this profile:
  outside edit mode Netflix comes before Prime Video, inside it Prime Video before Netflix); the IPTV tile moved
  two places right and back, kept the selection at every step and the hint followed it; Back ended edit mode and
  the dock was as before. Nothing was left moved.
- Seen wrong: the edit hook fired while "Who's watching?" was up and the edit hint drew over it. `startEdit` now
  does nothing while the picker, a pane, a page or search is open. Installed 15:27; not seen again.
- Smoothness (`smooth.sh`, second run): Watch Next median 16 ms, 90th 17, 99th 17 (was a 19 ms median; only
  20 frames, a small sample); Daily Brief 17 / 19 / 24; More settings 25 / 27 / 36 (unchanged from before).
  **Dock: median 53 ms, 90th 93, 99th 200**, against 12 ms in an old log entry. A clean re-measure failed:
  someone had opened the VPN app (Surfshark was in front), so driving stopped again. About twenty Left/Right
  presses of mine went to that app; no OK. The dock number is unconfirmed and is the next thing to look into
  (`updateTray` sets a new foreground on the tray at every move, which asks for a layout).
28 JVM tests, no crash in the log.
- Owner, 15:45: dock reading "It's fine"; PIN on categories and monograms not wanted. Recorded in CONTEXT.md.
- 16:00: at the owner's request, moved around the Apple TV app (direction keys and Back only) and wrote `APPLE-TV-NOTES.md`. Nothing built from it yet.
- 16:10: second look at the Apple TV app (TV had been switched off by mistake; woken with the wake key). Its player cannot be pictured (protected). Notes added to `APPLE-TV-NOTES.md`. Apple TV left on its Settings page.

## 26 Nov 2026, evening: IPTV rebuilt after the Apple TV app (all twelve ideas in APPLE-TV-NOTES.md)

The owner, on the list of ideas: "Why not all?" Built, installed, and looked at on the TV (pictures `videos/x5`,
`y1`..`y4`, `z1`..`z5`, `w1`..`w4`). 29 JVM tests, no crash in the log. Sources before: `launcher-backup/2026-11-26-appletv/`.
1. Title page: the title's wide picture fills the screen (Watch Next's catalogue, `Charts.backdrop`, same host as
   the posters; else the provider's `backdrop_path`, `Xtream.WIDE`; the poster, dimmed, until one arrives). Words at
   the lower left; the page darkens as it scrolls. The picture layers sit in a "stage" that `arrive()` leaves alone
   (its slide-in had set them all to full, which made the page black and hid the picture).
2. Buttons: one wide Play (time left and a progress line when begun; "S1 · E3" for a series) and round buttons:
   Trailer, Favourite (heart), Watchlist (plus, tick), Watched (eye, tick), More (Start over, Version, Like,
   Dislike). The selected round button's name shows under the row. `playButton`, `roundButton`, `Line`.
3. Row headings are grey until the selector is in their row (`head`, `shadeHeads`): title page, Home, all strips.
4. Badges: age rating, quality and language in small outlined boxes (`badge`).
5. Cast & Crew as round faces with initials (the catalogue has no photos), name and "Director" under them.
6. Back deep in a long page (a title, Home, Settings, Search) first returns to its top.
7. IPTV Home: a picture at the top, recommendations first, then newest films; Play (or Episodes), About, Next;
   dots; moves on every 9 s, never while the selector is on it. First picture takes a few seconds the first time.
8. Continue Watching: wide picture cards with the play mark, progress line and "S1, E3 · 12m" on the picture.
9. Top 10 Films and Top 10 Series rows (Watch Next's top lists, matched to the account) with the place, large.
10. The tab bar is gone: a capsule at the top left names the screen ("‹ Home"); OK on it, or Back on a screen's
    own level, opens a menu panel (who is watching, the time, Search, Home, Live TV, Movies, Series, Settings).
    Back on the menu leaves IPTV. Up at the top of any screen reaches the capsule. On Home it fades while scrolled.
11. Settings rows that open or change something end in ›.
12. Settings > Audio language and Subtitles: what every title starts with (`iptv_audio_lang`, `iptv_sub_lang`);
    a title's own remembered choice still wins.
Also: episode cards (wide stills from the provider, "EPISODE 2", name, three lines) in a sideways list; episode
names cleaned of the series name, languages in brackets and "S01E02" (`IptvStore.episodeName`, tested).
Not done: the player could not be studied (Apple's is protected from pictures); the Apple TV app's search keyboard
was not copied (ours is the system's). Not looked at: Search tab with results under the new top bar, the
languages and hide-categories pages, the transfer screens, the More menu on a title.

## 26 Nov 2026, night: Tonight pill no longer overlaps; cast and crew photos in IPTV

- Owner: "Home Screen has overlap when tonight teacher showed up". The Tonight pill on the home screen's top
  bar had a fixed limit (205 dp), so with Search, Resume and a long weekday it ran over the date. It now takes
  only the room left between the date and the other buttons (`MainActivity.fitTonight`, on every layout of the
  top row), up to 300 dp, and steps aside when less than 110 dp is left.
- Owner: "Director and actor pictures needed in the IPTV app too?" Yes: the round faces on a title page now show
  the person's portrait from Watch Next's catalogue (all of a title's people in one request, `Charts.portraits`,
  same host as the posters, WebP at s166), fading in over the initials; initials stay where there is no photo.
- Built, 29 tests, installed, no crash in the log. **Not looked at**: the TV was switched off (display off), so
  the pictures came back black and the stick was not woken.

## 26 Nov 2026, night: UI sweep

The owner: "Run a full UI Sweep to see what we can fix and improve similar to all my suggestions". Woke the stick
(it was asleep), saved IPTV settings, looked at 20 screens with the checker (`videos/u*`, `v*`, `k*`), restored.
Fixed and seen on the TV:
- **White selection everywhere.** Watch Next, its title and person pages, the search pane and the Control Center
  still lit the selected thing as blue glass. The rule now lives in `Ui` (`Ui.select`, `Ui.keepInk`, `ink`, `calm`),
  `Frost.glass(..., focused)` returns it, and both activities run it before each frame. Drawn marks (vector icons)
  turn dark on white too.
- **Menus grow from their button**: below it, or above it when there is no room (the More menu on a title page
  had opened at the far top right). Menus opened by a hook anchor to whatever is selected, not the button.
- **Tonight pill** now shows beside the date: while it is up, Search shrinks to its mark.
Seen working, no change needed: IPTV title page with cast photos and the More menu, IPTV search, transfer screen,
Sort menu, Live TV, Watch Next with the new selection.
Found, not changed (to decide or do next):
- Watch Next's own title page (home screen side) is still the old layout: small poster, eight text buttons, a
  row of score captions. The IPTV title page's look (full picture, one Play, round buttons) would suit it.
- New 2026 films in the Movies grid often have no poster from the provider (grey cards with the name).
- Opening a pane by hook right after an install shows it over "Who's watching?" (only in testing).
- The checker's RIM CUT / BUTTON OVER A PICTURE findings on Watch Next pages are its known false alarms.

## 26 Nov 2026, night: Watch Next title page rebuilt; Like, Dislike and Watched always shown

- Owner: "Work on the watch next page layout". Watch Next's own title page now matches IPTV's: the title's wide
  picture behind the page (`stage` in `Today.show`, the page header hidden on a title), the words at the lower
  left, one wide Play (on IPTV when the account has it, else the first streaming app installed here, else the
  trailer), round buttons, then rows: Where to Watch (cards; apps not on this TV listed, quiet), Cast & Crew (round
  faces with portraits), About (the whole story and the numbers: votes, TMDB, JustWatch, days in the top 10).
- Owner: "Keep the like and dislike and watched thing unhidden to promote usage of those". On both title pages
  every round button has its name written under it at all times. On IPTV, Like and Dislike came out of More
  (More now only has Start over and Version, and shows only when there is one of them); Favourite became a star
  so it does not look like Like. New marks: cross (Dislike), star.
- Built, 29 tests, installed, no crash. IPTV title page **seen** with the names under the buttons.
  **Watch Next title page not seen**: during the check someone was using YouTube (a search being typed), so driving
  stopped. Two Down presses of mine went to the home screen before that was noticed; no OK.

## 26 Nov 2026, night: functionality, glass and readability sweep from the code (TV in use on another input)

The owner asked for a thorough sweep, then: "I'm using the tv but not the firestick" and "you can't go to the
firestick by pressing the home button". Waking the stick switches the TV to it over HDMI-CEC; turning CEC off for
the sweep was refused by the permission system, so the stick was **not woken** and nothing was looked at. The
sweep was done in the code; the build was installed while the stick slept (it stayed asleep, not the active input).
Fixed:
- **White on white on the home screen's top bar**: Resume, Tonight and the gear had a state-list background whose
  selected state is the white look, but their words stayed white. `Ui.watch` now darkens them while selected.
- **The IPTV player's option and channel rows** were lit grey; they now use the white look with dark words.
- **Text under 11 sp**: 26 places (Watch Next captions and hints, Control Center weather hours and labels, an IPTV
  caption) raised to 11 sp, the design's floor. Nothing readable is fainter than 45 % white.
- **Wallpaper tiles** in the Control Center had a rim tinted by the theme colour; now plain white.
Checked in the code, no change needed: every other selected look goes through `Ui.select` (Frost.glass focused,
IPTV lit, Watch Next buttons, search rows); Watch Next's new title page buttons all carry a Runnable tag, so its
own key handling (step, OK) reaches them. 29 tests, no crash in the log.
Still to do on the TV when the stick may be woken: the Watch Next title page, the top bar's selected pills, the
player's rows, and a screen-by-screen readability and glass pass.

## 26 Nov 2026, night: on-screen sweep (pictures sent to the owner as it went)

Woken with the owner's leave ("You can do whatever now"); settings saved and restored (11). Fixed and seen:
- Home top bar: selected Tonight/Resume/gear now dark words on white; "Tonight: Reacher" fits whole (while Tonight
  is up, Resume shortens to "▶ YouTube" and Search to its mark).
- Watch Next title page seen: the selected Play's rim was cut at the left (room added); "Add to watchlist" and
  "Mark as watched" wrapped (now "Watchlist", "Mark watched"). Where to Watch lists every service again (a cap of
  10 had crept in), Cast & Crew photos, About cards all read well.
- Search pane: the typing box now looks selected (brighter field, white rim) instead of nothing being selected.
- Player options: rows white with dark words; the panel was see-through enough for a film's own titles to clash
  with "Off" — now nearly solid.
- IPTV title page: Version is a button of its own, named after the open copy ("Turkish", "English"); More now
  only holds Start over and shows only for a film begun. (Owner: "Still have the version selection option…?")
Seen fine: Control Center (white tiles), IPTV menu panel, IPTV Settings via the menu, Live TV, Movies, series page.
Feature check after the Apple-style changes (owner: "Don't lose any features"): every old action on both title
pages is still there (Play/Resume, Start over, Trailer, Favourite, Version, Watchlist, Like, Dislike, Watched, More
like this, people pages, all scores, every where-to-watch service, seasons and episodes with their state); IPTV's
tab bar became the menu (all six screens, Settings included); Home keeps every row and See all.
Side effect: the player test played The Mosquito Bowl for about half a minute, so it now shows in Continue
Watching (2h 8m left). Not removed (that would mean editing the watch history).
Known testing quirk: after an install, "Who's watching?" returns and a hook sent before the home screen exists is
ignored; two Right presses of mine moved its highlight to the child's profile without choosing it.

## 26 Nov 2026, late: sweep for features, speed, clean code, movement, transitions (owner: "No new features")

Measured on the TV (21:10):
| What | Now | Before |
|---|---|---|
| IPTV cold start | 791 ms | 1,076 / 596 ms |
| IPTV warm start | 75 ms | 134 ms |
| Memory: IPTV Home / title page / Movies grid | 82 / 131 / 120 MB | 116 / – / 130 MB |
| IPTV Home scrolling (8 down, 8 up) | median 14 ms, 95th 24, 99th 38 | – |
| IPTV title page scrolling | median 14 ms, 95th 19, 99th 22 | – |
| Movies grid scrolling | median 9 ms, 95th 21, 99th 27 | median 10, 95th 23 |
Then the TV was switched off (the log shows the TV powering off over HDMI), so the dock, Watch Next and the
on-screen movement and feature checks were not done; the stick was not woken again.
Cleaned: three methods left unused by the Apple-style changes removed (`rowLook`, `loadPoster`, `offerRow`); three
temporary diagnostic log lines removed. Older methods nothing calls, left for the owner to decide (one may be a
lost feature): `MainActivity.showHomeScreenMenu` (Menu on the gear: switch the Home redirect), `nextNightChoice`,
`hasTvInputs`, `Sheet.appTile`.
Transitions: IPTV, Watch Next and search now use the three set durations (`Ui.FOCUS_MS` 140, `Ui.REVEAL_MS` 220,
`Ui.MOVE_MS` 260; 35 places); only the welcome intro and the sidebar slide (320) stay longer, on purpose.
Found and fixed: IPTV Home's picture kept turning every 9 s, fetching a picture each time, while IPTV sat behind the
player or another app; it now turns only while IPTV is in front.
29 tests, installed while the stick slept, no crash in the log.
- 21:30, TV free again: home screen measured. Watch Next scrolling median 8 ms (95th 12); its title page 10 ms
  (95th 15). Moving along the dock was 32 ms with 150 ms hitches in one run: the dock tray got a new glow
  foreground on every move and the app-name label changed its words with a full layout. Now one glow changed in
  place (`updateTray`) and a label that sizes itself (`QuietText`): median 7-9 ms, 95th 22-46 ms.
  `QuietText` at first kept the last name's width ("Netfl", "Ap…" — the owner sent a photo); it now re-measures
  (`forceLayout`) and was seen whole ("YouTube", "Apple TV").
- The "app grid" reading was wrong: the grid holds one app (Hulu), so Left/Right there opened Watch Next and the
  Control Center as designed, and the frames counted were those pages sliding in.
- Movement seen on the TV: dock to top bar; Left past the first app opens Watch Next/Daily Brief, Right past the
  last opens the Control Center; Back returns. IPTV: Up reaches the capsule, OK opens the menu, Right closes it
  onto Play, Back opens the menu, Back on the menu leaves IPTV. Settings restored (11), no crash in the log.

## 26 Nov 2026, late: a VPN check in front of Netflix

Owner: "Add a splash screen saying vpn is not on? Are you sure you want to enter Netflix. Basically I don't want
to use Netflix without a vpn." Built: opening Netflix while no VPN is connected shows a glass card — a red shield,
"The VPN is off", "Are you sure you want to open Netflix without it?" — with three choices: **Turn on the VPN**
(selected first; opens Surfshark, else NordVPN), **Open Netflix anyway** (in red), **Cancel**; Left/Right choose,
OK does it, Back cancels. It guards every way in: the Netflix tile (dock or grid, `AppAdapter.launch`), the Resume
button, and Watch Next's "Watch on Netflix" and Where to Watch cards (`MainActivity.vpnGate`, list `NEEDS_VPN`).
With the VPN on, Netflix opens at once as before. 29 tests, installed, no crash.
**Not seen on the TV**: the stick showed no VPN connected, but while moving to the Netflix tile someone started
using the TV (IPTV opened by itself and a new film appeared in Continue Watching), so driving stopped. One Right
press of mine went to the home screen; no OK.

## 26 Nov 2026, night: review and clean-up round (owner: "Do them all"; 600 lines a file "probably not possible")

- One shared, low-priority background worker (`Ui.work`) instead of a new thread per job: 33 jobs in IPTV, Watch
  Next, Watch Next's catalogue, the home screen, the Control Center and weather. The Home helper's long-running
  threads and the transfer server keep their own.
- Watch Next's title page looks its IPTV copies up once per title, not on every redraw (a mark pressed redraws).
- Shared pieces moved out of the two big files: `Art` (one picture view, was two), `Line`, `Kit` (badges, round
  faces, IPTV's Continue Watching and episode cards and their small helpers). IPTV 4,433 → 4,304 lines.
- Screen checker: pages drawn over the home screen tag themselves (`UiAudit.PANE`, `PANE_NO_GROW`), which silences
  its two known false alarms. Menus opened by hook now open beside their own button; `--ez closepicker true` now
  also works when the app has just started.
- Dock tiles are drawn into a layer while they tip and grow.
- New hook `--es forget kind:id` takes one title out of Continue Watching; used to remove The Mosquito Bowl that a
  player test had put there.
- Handoff file rewritten (code map, state, next steps); the brief's generated appendices regenerated (236 code
  sites, was 269); 166 test pictures moved to the Trash (`~/.Trash/tvhome-test-pictures-2026-11-26`), the 36 used by
  `APPLE-TV-NOTES.md` kept.
- Found while testing, not a bug: the home screen's Quiet mode hides the apps after 25 s idle and the first press
  only wakes it. With pauses longer than that between pictures, every first press was used up; this looked like
  the screen ignoring keys. Keep presses within 25 s, or wake first.
- The VPN check: a VPN was connected on the stick, so Netflix opened at once (correct); the question itself is not
  yet seen (it needs the VPN off, which was not done).
29 tests, installed, no crash in the log.
- Owner: "Remove that" (the unused Home-button menu on the gear; he will use his computer if ever needed). `showHomeScreenMenu` and its two words deleted; installed, 29 tests, no crash.

## 27 Nov 2026: Continue Watching removal, live favourite

- **Remove from Continue Watching:** Menu on a Continue Watching card on IPTV Home opens "Remove from Continue Watching" (removes the whole title, every episode of a series). `IptvStore.forgetTitle`.
- **Mark watched** on an IPTV title page now also takes the title out of Continue Watching, even when Watch Next has no match for it.
- **Favourite while watching:** the player's options (Menu) has a CHANNEL section on live channels: "Add to favourites" / "♥ Favourite".
- Built and unit tests pass; **not yet installed or seen on the TV** (stick in use). Backup: `launcher-backup/2026-11-27-favs`.
- **Favourite channel logos** (IPTV Home "Favourite Channels" and search "Channels"): the logo is shown whole (fit, not cropped) on a wider tile; a channel with no logo shows its initials (`IptvStore.monogram`, tested). The row now holds every favourite (up to 60, was 14). Built, 30 tests pass; not installed (the stick was in use).
- Installed the Continue Watching / live favourite build at 00:56; seen only that it starts. Not yet checked on screen.
- **Back never leaves IPTV:** Back on the menu of screens now goes to IPTV Home (and on Home just closes the menu); only the Home button leaves. Owner's request. Installed with the logo change, 30 tests pass, no crash in the log.
- **Seasons:** episodes now take their season from the provider's own grouping (some providers mark every episode season 1, which hid seasons 2+). A series' title page says "Series · N Seasons · genres" once its episodes are in.
- **Search inside a section:** Live TV, Movies and Series each have a Search button at the start of their line of buttons; it opens a search of that section only (its last words kept apart). The Search screen still looks through everything.
- Built, 30 tests pass; **not installed yet** (IPTV was open on the TV).
- **Local git repo:** `fire-tv-cleanup` is now on local branch `family-build`, commit a2f990c, with notes copied into `notes/`. Pushing is switched off for both GitHub remotes (pushurl DISABLED-local-only); `dist/`, APKs and `tools/iconvenv/` ignored; the ADB key stays ignored.
- **Followed people (Watch Next):** the "From People You Follow" block now has an EDIT line of capsules, one per followed person; OK opens their page, where Following switches off. The block shows even before their titles arrive. Titles per person 3 → 6, and the row's cap 10 → 40 (`Charts.fromPeople`). Built, 30 tests pass.

## 27 Nov 2026: one navigation rule, everywhere

- **The rule (Watch Next, Daily Brief and IPTV):** Left and Right keep to the row (`IptvActivity.sameRow`); something further across in another row is not "to the right". At the end of a row: on Watch Next and Daily Brief the key moves to the page beside (Daily Brief | Watch Next | apps); on any page opened from them, and everywhere in IPTV, it does nothing. The one crossing kept: a section's categories and its list.
- **Back:** deep in a long page, first to its top; then one page back to exactly what was selected (Watch Next kept its place already; IPTV now does too: `leftOn`, `returnTo`, by the selected thing's words); on a page's own level: Watch Next closes to the apps, IPTV opens its menu, Back on the menu goes to IPTV Home; only Home leaves IPTV.
- **Header hint is live (Watch Next):** "Left: Daily Brief · Right: Apps" on the main page; on a title, person, list or news page it says "Back: <the page underneath>" (the person page used to say Left/Right, which did nothing). `wayHint()`, `backName()`.
- Checked on the TV: person page Right ×10 stays, Back ×3 = top, title, Watch Next (selector restored); Left to Daily Brief, Right from its top row to Watch Next and on to the apps; IPTV hero Right stops at ›, Continue Watching Right stops at its last card, title page Right stops at More, Back = Play, then Home on the card opened.

## 27 Nov 2026, later: Continue Watching rules, shortcut line, player quick row, banners, recommendations

- **Continue Watching:** an episode watched to its end leaves the series in the row as "Up next · S1, E3" (`IptvStore.UP_NEXT`, recorded by the player when the next episode of the same series is queued). Mark watched in Watch Next now also takes the title out of IPTV's Continue Watching. Remove (Menu) and Mark watched in IPTV as before.
- **Shortcut line (IPTV):** a small capsule at the bottom right says what Menu does on the selected thing ("☰ Add to favourites" / "Remove from favourites" / "Remove from Continue Watching"). Menu = favourite on every title and channel card now, wherever it is (`favouriteOnMenu`, in `bindPoster` and the channel tiles).
- **Player:** the text hint is now key pictures with a few words. Menu (and Down on a film) opens a quick row of round buttons over the picture: Subtitles and Audio (each OK steps to the next choice; the choice is remembered as before), Favourite on a channel, More = the full options.
- **Version caption** under the round button is two short lines ("English" / "4K") and never wider than its column.
- **Banners:** Home's picture and both title pages' backdrops crop mostly from the bottom (`Art.cropFromTop(0.2)`), so heads stay in. Selecting anything on Home's picture scrolls the page fully up.
- **Recommendations:** fetched as films and series apart, 30 of each (was 10 in all). Watch Next: "Recommended films" and "Recommended series" blocks; IPTV Home: two rows with See all.
- **Channel initials:** a short single name shows whole (CNBC, MUTV).
- Built, 30 tests, installed. **Not yet seen on the TV** (the stick went to sleep).

## 27 Nov 2026, night: channel tiles, old player kept, live preview

- **Player:** the owner found the quick row and key pictures "too in your face": back to the old player (text hint, Menu and Down open the options list). Kept from that round: the options list starts with CHANNEL: Add to favourites, Add to the home screen. The bar's glass is a little more solid (0xCC) so a channel's own captions stay behind the hint.
- **Channel tiles on the home screen** (`HomeChannels`): per profile, a channel's tile sits among the apps with its logo (or its initials), id "ch:<key>", moved and docked like an app. Opening it tunes the player to that channel (Up/Down step through the other home channels); Back from the player returns to the home screen. Its menu: Watch, Move on the home screen, Remove from Home Screen (no app actions). Added from the player's options. Not shown in a child's profile. Checked on the TV: CNBC added, tile with logo, opens, Back to home.
- **Live preview (Live TV):** resting a second on a channel plays it small and silent above its schedule; "Not working right now" / "Not responding right now" (8 s) if it fails; stops when the selector leaves the list, when a channel is opened, and when IPTV is left. Checked: Bnt 1, then Bnt 4, then opened full screen with no connection clash.
- **Initials:** a country code in front is dropped ("CA CNBC" is CNBC). 30 tests.
- **Check round fixes:** IPTV title pages list three genres at most (the line ran into the age badge). One circle per person in Cast & Crew (IPTV and Watch Next): a director who also voices a part was shown twice, and in IPTV the photos were matched by position, so after the duplicate was removed every later face got the photo before it (Sandra Bullock showed Pierre Coffin); now matched per person. Live TV rows without a logo show the channel's initials. Continue Watching leaves out titles the provider no longer lists (Inception: grey card, OK did nothing). IPTV's first selection waits up to 4.8 s for Home to fill, so it lands on the banner's Play, not the menu bubble. Checked on the TV: all of these, "Series · 1 Season", Watch Next title page.

## 27 Nov 2026, late morning: full check (part), follow limit, preview sound, frame rate

- Follow up to 50 people (was a silent 12); a message when full; the row takes one title from each person in turn (60 in all).
- Control Center: hint lines shortened so they fit (Night dim, Watch Next, Daily Brief). More settings: an off switch on a selected (white) row is drawn dark. Daily Brief: "Business and markets" heading shown as "Business" so its YouTube button is not cut.
- Weather place (and every one-box page in the Control Center): the selected box is white, so its words now turn dark (owner: readability issue).
- Live TV preview plays with sound (0.7 volume).
- Frame-rate matching in the player: the rate is measured from shown frames (CNBC: 25.0 fps), then `preferredDisplayModeId` is set to the mode at the same size whose rate is a whole multiple (IptvStore.modeFor, tested). On the stick, Display.getSupportedModes() offers only the current mode (1080p 59.94) although dumpsys lists 21, so nothing switches yet: needs Fire TV Settings > Display & Sounds > Display > Match Original Frame Rate on (to be confirmed).
- Checked on the TV: home, channel tiles, Control Center and More settings, Daily Brief, Watch Next and a title page with Back. Not checked: IPTV sections, player tracks, profiles/kids (the TV was in use).

## 27 Nov 2026, midday: small updates (built, committed 28573e7, NOT installed: IPTV player was in use)

- Watch Next: Menu on a name in the EDIT row unfollows at once ("Menu on a name unfollows" in the heading).
- Channel tiles: the selected tile's label is "CNBC · <programme on now>" (guide kept on the stick, fetched if missing); tiles ordered by how often each is watched (`ch_plays_<key>`, counted by the player).
- IPTV refresh: a capsule at the top centre with "Updating Live TV" and a progress bar (Xtream.progress; saving measured against the last count).
- Live TV preview: sound fades in over 1 s; a channel whose preview fails is shown faded with "· not working today" until it works again or the day ends (prefs iptv_dead).
- Skip intro: a forward jump from the first 2.5 min of an episode to within 5 min is remembered per series; later episodes show "OK: skip intro" while still in the intro.
- Daily Brief: every headline is selectable (words turn dark on the white selection); OK finds the outlet's clip of that story on YouTube.
- IPTV shortcut line (Menu: ...) moved from bottom right, where it sat on Live TV's schedule card, to the top right.
- Installed and checked on the TV (27 Nov, 12:40-1:00 PM): "CNBC · Power Lunch" under the selected tile; Watch Next heading hint and Menu-unfollow (Tom Hiddleston unfollowed, then followed again from his page); headlines selectable with dark words, OK opened the clip in YouTube; Live TV preview plays; refresh capsule "Updating Live TV/Movies" with a moving bar.
- Fixed during the check: the shortcut line moved again, to the top centre, and fades after 3 s (at the top right it covered Home's Language button and scrolled posters). Refresh capsule sits beside the menu bubble. Live TV rows whose logo address does not load show initials (CNBC had a gap). Home's Language button has a text shadow so it reads over a bright banner.
- Not checked on the TV: skip intro (needs an episode with a skip), dead-channel mark (needs a failing channel), preview sound level (screens record no sound).
- **Watch Next, trial of medium pictures (one section):** "From People You Follow" shows its titles as medium wide stills, five across, two rows (title under each, nothing else), the tenth place an "All 60 ›" card that shows the rest. The selected title's year, IMDb and Rotten Tomatoes sit in one line just above the pictures. Stills: `Charts.backdrop` per title (s640; s592 does not exist on images.justwatch.com). Selected: white rim, grows 6%. Other sections still text lists, waiting for the owner's verdict. Checked on the TV.
- **Watch Next, all sections as medium pictures (owner: "I like it, implement all"):** Pick Up Again, New Episodes, From People You Follow, Recommended Films/Series, Watchlist, Liked and the Top lists show 10 (two rows, the tenth place "All N ›" opens the rest in place); smart and genre lists one row of 5 with their name selectable for See all. Stills looked up 3 at a time (`stillWork`), skipped when the page was redrawn; picture cache 60. Selecting a picture scrolls so the picture, its title and the grid's details line stay on screen (`keepInView`).
- **Headings:** section names large in title case ("From People You Follow", 22sp medium) with a clear line between sections; block names 15sp medium ("Recommended Films"). Daily Brief uses the same ("News  United States").
- Checked on the TV: every section, Down/Up step by step, Right to a row's end and Left back, Back to the top, OK on a picture opens its page and Back returns to it. Not checked: motion as video (no recorder on this Mac), Right past a row's end (goes to the apps by the page rule).

## 27 Nov 2026, afternoon: Daily Brief markets row and the papers

- **Markets row** (under the weather): S&P 500, Nasdaq, Dow Jones, Nifty 50 by default, plus the viewer's stocks. Each card: name, price, day's change (green/red), the day's line with the previous close dotted (`Markets.java`, Yahoo Finance chart API, no account, 5 min). "+ Add a stock" opens a search by name or symbol in the sheet (Fire keyboard: Next is play/pause, Delete is rewind); Menu on a card takes it off. Switch: Customize > "Markets". Checked on the TV: prices, NVIDIA added from a search.
- **The Papers** section after the news: New York Times, Wall Street Journal (Dow Jones public feeds) and Financial Times, three columns, lead picture above its headline, names alone in the headings. Switch: Customize > "The papers". FT's old top-stories feed (ft.com/rss/home) returned nothing: now ft.com/news-feed. Checked on the TV.
- Asked, not built: auto captions for titles without subtitles (live speech-to-text is too heavy for this stick and would mean sending audio out; downloaded subtitles from OpenSubtitles would need a free account and API key the owner makes).

## 27 Nov 2026, night: the 19 approved ideas (plan in PLAN-NEXT.md), built, tested (45 unit tests), installed

- **Markets (Daily Brief):** open/closed dot on each card (green open, amber pre/after, grey closed, none for crypto); day's low–high bar under the line; the selected card spelled out in the heading line ("NVIDIA · Market closed · After hours 149.80 ▼ 0.46% · Day …"); indices first, then biggest movers (order held while the selector is in the row); OK opens the stock's news (Yahoo search news) on the See all page; "Add to Markets" page (search, your stocks, indices, crypto, currencies, commodities, ticks change in place; scrolls). A switched-on index goes back to its place among the indices. After the sheet closes the selector returns to the Add card (it used to go to the first card: a Menu press there removed S&P 500 during testing; restored).
- **Weather:** one rain finding (`wx_rain`); home line is one line, amber (storms orange-red) when rain is due within 6 h; Brief card: rain start at left, rain % under hours ≥30%, the start hour on a blue backing, footer TOMORROW · SUN · AIR (Open-Meteo air quality). Old saved weather is refetched once.
- **Watch Next:** runtime on the details line (`Charts.runtime`, asked with every list); Hide what I've watched (Customize > Watch Next; grids, See all, IPTV rows and banner; not Watchlist, Liked, person pages); person pages as pictures.
- **Customize:** four groups (Weather, Markets, News, Watch Next); opens on News from the Brief, Watch Next from Watch Next. Sports switch only in IPTV Settings.
- **IPTV:** Channels jump circle; team logos in the alert (`teamMark`); auto-track (IPTV Settings > Sport, off by default); basketball alerts at breaks and the final only; one sports watcher (`sportsWatch`); dead channels sink in Live lists (`IptvDb.select(..., sink)`) and the Favourite Channels row; Sports.where dead check by stream id (was by key).
- **Player:** `Skips` learns recap, intro (jumps 15 s–4 min in the first 10 min) and credits (a jump to the end from the last 5 min, or leaving with ≤5 min left after 85%); one prompt line ("OK: skip recap / skip intro / next episode"); next card 10 s; frozen streams (10 s live, 15 s film, 25 s starting) reconnect through the same path as errors (stop, prepare, seek), tries reset after 20 s steady; resume tick on the scrub bar.
- **Seen on the TV:** home line, weather card footer, markets (dot, range, heading, after hours), stock news, Add to Markets lists, Customize groups, runtime, person pictures, six circles + Channels jump, Sport settings, alert with logos (sample), resume tick. **Not seen:** a real rain warning, a live game alert, auto-track, a freeze, skip recap/credits (no learned series yet), dead-channel sinking (none dead today).

## 27 Nov 2026, late night: reviews, fixes, subtitles, Watch Next navigation, code reductions (NOT installed: TV in use)

Committed on family-build (53c1580..HEAD, 42 commits), 51 unit tests passing. Every change after the first review round was checked by a separate read-only verifier agent before moving on.
- **Reviews:** three review rounds (today's work, the whole app in five parts, then an adversarial pass on the fixes) found about 85 bugs; all confirmed ones fixed except: accented-title search (needs a re-key of stored titles), IptvActivity list rows after a refresh (redraw now retried after a menu closes; stale pager otherwise), Watch Next focus by index on title pages (now by key), profile switch during a background update, HomeWatchService resumed race.
- **Player:** live channel ENDED reconnects; frozen-stream reconnect stops the player first; Up next never wipes progress; sound modes re-attached on each new AudioTrack (Clear voices / silence after pause); credits learned only from Back.
- **OpenSubtitles:** IPTV Settings > Subtitles from OpenSubtitles, one key per profile (free key 5 downloads/day; paid more), typed on the TV by the viewer; player options "Find subtitles / Find other subtitles", asks before each download with downloads left; .srt kept per film/episode and attached next time. Not tested live (no key entered yet).
- **Watch Next:** Back = one step of the walk; closing keeps page, walk, scroll and selection per page (Watch Next and Brief separately) for 3 h, same profile; Jump to row; See all pages, own lists and search-in-Watch-Next pages as pictures with All / Films / Series; ranks on top lists; pictures fixed (IptvStore attach check regression); Home returns to Watch Next once.
- **IPTV:** film Genre filter from the score lookups (films re-asked once in the background for genres; old scores kept on failure).
- **Code size:** 26,529 → 26,208 lines (dead code, Kit.clip/oval/strip/readAll, IptvStore.decode, Today.sourcesOn/capsule/fetchDetail, Charts.row). The review found little duplication; bigger cuts would need rewrites.
- **Install check list:** Home twice from an app opened in Watch Next; Watch Next pictures in genres and See all; Back walk and reopen; Jump to; Films/Series pills; IPTV Filter > Genre on Films; Clear voices + pause/play; a channel and a film; Daily Brief markets and Add sheet; OpenSubtitles page.

## 28 Nov 2026, early morning: installed and checked; Movies page fixes

- **Installed** the late-night work (51 tests). **Checked on the TV:** Watch Next Jump to (Genres), genre rows and Action See all as pictures, All / Films / Series pills (Series), Back one step to the same place, reopening keeps the place, Home twice (IPTV opened from a Watch Next title → title → home), IPTV Settings > Subtitles from OpenSubtitles page, Films Filter > Genre (counts grow in the background), a live channel, Clear voices attaches Equalizer + Loudness Enhancer and keeps them across pause/play (dumpsys media.audio_flinger), sound put back to Normal. **Not checked:** a film playing, Daily Brief markets / Add sheet, OpenSubtitles download (no key).
- **Owner reports, fixed:** (1) the Movies/Series/Live categories opened by themselves: Down past the last row (or Up/Down where the list had nothing that way) fell into the slid-away category list, whose layout box sits under the grid (focus search ignores translation); the root focusSearch now redoes Up/Down searches without it and stays put if nothing else is that way. Reproduced and fixed on the TV. (2) Back from a title opened from the FIRST poster reopened the categories and lost the place (`leftPos` 0 meant "nowhere"; now -1). Checked on the TV. (3) Posters going blank: onTrimMemory cleared every picture at RUNNING_LOW while the screen was in front (now trims the least used, half / three quarters; full clear only when hidden); an address that failed once was skipped until the app restarted (now 2 min, 30 min when the second source served it). (4) Watch Next: a grid's details line kept the last title after the selector left the grid; now returns to the hint (`Today.aboutFollows`). Checked on the TV.
- Up from the top row's left columns of a section grid now lands on the section capsule (it used to fall into the categories).
