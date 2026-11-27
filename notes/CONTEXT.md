# Context: Fire TV home screen + IPTV player (handoff, 26 Nov 2026, night)

This file is everything a new session needs to continue. Read it fully, then `UPDATE-PROMPT.md` sections 1 to 3
and 13. `LAUNCHER.md` is the full running log (about 1,100 lines); only its last few sections are needed day to day.

## 1. Who and what

- The user is setting up his **brother's** Fire TV Stick 4K (first generation, model AFTMM, Fire OS 6.7.1.1,
  Android 7.1.2, 1920x1080 at density 320, so 960x540 dp). The brother has four sticks; the user will set up his
  own later and "will say more as he installs each". The stick is currently on an LG TV at `192.168.1.36`.
- The app is `com.gathin.tvhome`: an Apple-TV-like home screen (dock, Control Center, Watch Next, Daily Brief,
  profiles "Praveen" and a child's profile) with an IPTV player (Xtream Codes) inside it as a second activity.
- The real provider library: 14,898 channels in 158 categories, 66,656 films, 18,055 series. The account allows
  one stream at a time. Languages chosen on the stick: English, Hindi.

## 2. Where things are (all paths relative to the session's folder)

| Path | What |
|---|---|
| `fire-tv-cleanup/launcher/` | Android project. Java in `app/src/main/java/com/gathin/tvhome/`, tests in `app/src/test/…/LogicTest.java` (29 JVM tests) |
| `fire-tv-cleanup/install.sh <address>` | One command to install on any Fire TV (`--undo` removes). Ready-built app in `fire-tv-cleanup/dist/tvhome.apk` |
| `fire-tv-cleanup/tools/` | `tv.py` (ADB client: `--batch`, `--pull`), `b64push.py`, `fast-home.sh`, `fast-home-watch.sh`, `adbkey`, `venv` |
| `firetv-clean/build.sh` | Build + unit tests + install on `192.168.1.36` + restart the Home helper. Prints only errors and "Success" |
| `firetv-clean/audit.sh "label" [cmds]` | Runs commands on the stick, then the in-app screen checker; prints findings |
| `firetv-clean/APPLE-TV-NOTES.md` | What the real Apple TV app does on this stick (looked at twice on 26 Nov), with its pictures kept in `videos/`. All twelve ideas in it are built. `snap.sh name [cmds]` takes a picture of any app (no checker) |
| `firetv-clean/look.sh name [cmds]` | Commands on the stick, then the checker's findings and a picture in `videos/name.jpg` (needs no cv2) |
| `firetv-clean/shot.sh`, `vid.sh`, `frames.sh`, `smooth.sh` | Screen captures and frame timing. **Use only when the user asks** |
| `firetv-clean/UPDATE-PROMPT.md` | The 1,738-line brief for making everything perfect (rules, tokens, every screen, budgets, milestones M0..M9). Regenerate its appendices with `firetv-clean/prompt/build_prompt.py` |
| `firetv-clean/TEN-OUT-OF-TEN.md` | The earlier, shorter brief and the owner's decisions |
| `firetv-clean/LAUNCHER.md` | Running log. Append a dated section after every round |
| `firetv-clean/catalogue-copy/i.db` | A copy of the stick's IPTV catalogue (titles and categories only, no account) for trying SQL and edge cases on the Mac with `sqlite3` |
| `firetv-clean/transfer_standin.py` | Stand-in for "the other TV" to test the transfer with a test payload only |
| `fire-tv-cleanup-public/` | Public copy. **Do not touch** unless asked |
| `~/Library/Application Support/FireTVFastHome/` + `~/Library/LaunchAgents/com.gathin.firetv-fasthome.plist` | Background job on the user's Mac that restarts the Home helper on the stick. Its README says how to add a stick |

Build by hand: `JAVA_HOME=/opt/homebrew/opt/openjdk@17 ANDROID_HOME=/opt/homebrew/share/android-commandlinetools`,
then `./gradlew assembleDebug testDebugUnitTest --console=plain` in `fire-tv-cleanup/launcher`.
Stick commands: `cd fire-tv-cleanup && printf '%s\n' 'cmd1' 'cmd2' | TV_HOST=192.168.1.36 tools/venv/bin/python -I tools/tv.py --batch`.

## 3. Rules (the short form; the full form is UPDATE-PROMPT.md section 1)

1. Reversible only. No root. Never disable Amazon's launcher or updaters. Never uninstall the app or change
   its signing key (the typed IPTV login would be lost).
2. **Never type, print, copy or log the IPTV account.** Do not `cat` `shared_prefs/iptv.xml`; grep only named,
   harmless keys (`langs`, `auto_days`, `lang_unknown`, `hidden`, `connections`).
3. **Looking at the TV: only when the owner says it is free** ("TV free", "You can do whatever now"); then send
   him the pictures as you go (SendUserFile, he asked for that). Before every round check what is in front; if
   screens change between your own commands, or a new title appears in Continue Watching, someone is using it:
   stop driving at once. **Waking the stick switches the TV's input to it** (HDMI-CEC): when he is on another
   input do not wake it or press Home; work from the code. **Installing restarts the app**: never install while
   IPTV or the player is in front; install while the stick sleeps or the TV is free. Otherwise: unit tests,
   build, and say plainly what was not looked at.
4. When a check is asked for: confirm the stick is awake and what is in front (`dumpsys power`,
   `dumpsys window windows | grep mCurrentFocus`); use hooks, never guessed keys; never send OK to an unknown
   focus; `--es snapshot save` before and `restore` after; direction keys alone are safe.
5. Ask before: anything new on his Mac or another device, any new web service, removing a feature, anything
   that costs a re-login or a restart.
6. Decided: search results never open an app (they open the title's page in Watch Next); Left and Right never
   leave a screen's content; Filter menu stays open between choices; selected things are white with dark words;
   one poster per title with a Version button; only the public guide as a backup was approved as a new idea;
   declined: phone keyboard, automatic copy switching, franchise view, "Play something good", sports today,
   upscaling, app switcher, online subtitles, multi-view, an accessibility service for Alexa voice search
   (26 Nov 2026: voice search stays as it is), a PIN on categories, drawn monograms for channels with no logo
   (both 26 Nov: "Don't need the last couple"); new data sources and new features in general ("No new features
   needed", 26 Nov night). Netflix must not be used without the VPN (a check asks first, `MainActivity.vpnGate`).
   Like, Dislike and Watched stay visible with their names. Removed for good: the hidden revert feature, auto-focus
   on "Mark watched".

## 4. Code map (what lives where)

| File | Lines | Holds |
|---|---|---|
| `IptvActivity.java` | ~4,300 | All IPTV screens: the top-left capsule and its menu (`tabs`, `openNav`), Home (`homeTab`, `homeHero`, `stillCard`, Top 10), library (sidebar, grid, sort, filter), Live TV, search tab, settings (incl. Audio language, Subtitles), languages, hide categories, title page (`title`: picture stage, `playButton`, `roundButton` + `captioned`, Version button, episode cards, `personCircle`), transfer screens, menus (`menu`, anchored to their button), row headings (`head`, `shadeHeads`), hooks |
| `Today.java` | ~3,050 | Watch Next and Daily Brief pages; the title page (`renderTitle`: picture `stage`, `playWide`, `round`, `offerCard`, `face`, `card`), person pages, own lists, Taste/Year/Share |
| `MainActivity.java` | ~2,050 | Home screen, dock (`updateTray`: one glow changed in place), top bar (Tonight fitted by `fitTonight`), edit mode, key routing, hooks, the VPN check before Netflix (`vpnGate`, `NEEDS_VPN`) |
| `Sheet.java` | ~1,700 | Control Center and all its pages |
| `Ui.java` | ~300 | Design values (`FOCUS_MS` 140, `REVEAL_MS` 220, `MOVE_MS` 260, colours), the selected look for both activities (`select`, `keepInk`, `watch`, `ink`, `calm`, `inkOf`, `Tint`), the shared background worker (`work`) |
| `Kit.java`, `Art.java`, `Line.java`, `QuietText.java`, `Glyph.java` | small | Shared pieces: badges, round faces, IPTV's Continue Watching and episode cards; a picture view that never relays out (`shown` fades it in); the progress line; a label that changes words without a full layout; drawn marks (heart, star, plus, tick, cross, eye, dots, trailer, info, tabs…) |
| `IptvDb.java`, `Xtream.java`, `IptvStore.java`, `IptvPlayer.java`, `Transfer.java` | | Catalogue (SQLite), provider account and names (`WIDE`: backdrops), favourites/history/pictures/pure helpers (`episodeName`, `pickTrack`, `failWords`, `once`, `channelAt`), the player, stick-to-stick transfer |
| `Charts.java` | ~1,100 | Watch Next's catalogue (JustWatch): lists, `info`, `backdrop`, `portraits`, `top` |
| `Order.java` | ~80 | Edit-mode arithmetic (tested) |
| `UiAudit.java` | ~360 | The screen checker; pages tag themselves `PANE` / `PANE_NO_GROW` to silence its two known false alarms |
| `Frost`, `Vpn`, `Profiles`, `Library`, `Extras`, `AppAdapter`, `HomeCover`, `HomeWatchService`, `ShellMain`, `SearchOverlay`, `Weather`, `DockDecoration` | | Glass, VPN, profiles, watchlist/marks, switches, dock tiles, Home key, search pane, weather |

Hooks (full table in UPDATE-PROMPT.md Appendix C): `.IptvActivity` with `--ei section 0..4`, `--es item kind:id`,
`--es find "w"`, `--es menu sort|filter|category|version`, `--ez closemenu true`, `--es snapshot save|restore`,
`--es transfer receive|send`; `.MainActivity` with `--ez closepicker true` (now also works on a fresh start),
`--ez panel true`, `--ez today true` then `--ez title true`, `--es search "w"`, `--ez edit true`; no extras = Home.

## 5. State of the work (26 Nov, night)

Seen working on the TV today: the IPTV and home-screen look after the Apple TV app (full-picture title pages on
both sides with one Play and named round buttons, badges, cast photos, episode cards, Where to Watch cards; IPTV
Home picture, Continue Watching cards, Top 10; the top-left menu; grey row headings; Back to the top); white
selection with dark words everywhere (IPTV, Watch Next, Control Center, search, top bar, player rows); menus beside
their buttons; Version as its own button; the Tonight pill fitted beside the date; edit-mode moves in the dock;
text never under 11 sp; three set animation durations.

Measured (26 Nov, 21:10-21:40): IPTV cold start 791 ms, warm 75 ms; memory IPTV Home 82 MB, title page 131 MB, grid
120 MB, home screen 117 MB; scrolling medians: IPTV Home 14 ms, title 14, Movies grid 9, Watch Next 8, its title
page 10; dock 7-9 ms (95th 22-46, a rare 65-150 ms hitch).

Built, not yet seen on the TV: the VPN check before Netflix; the player keeping audio and subtitles and its failure
words; Audio language and Subtitles settings picking tracks; tiles drawn into a layer while they tip (dock); the
shared worker for background jobs (behaviour unchanged).

Waiting on the owner: a real transfer between two sticks; addresses of the other sticks; three unused older methods
(`nextNightChoice`, `hasTvInputs`, `Sheet.appTile`). The Home-button escape menu was deleted at his word: going
back to Amazon's home screen is done from the computer (`install.sh --undo`).


## 6. What to do next

1. When the TV is free: install the latest build if it is not on the stick (check `lastUpdateTime`), then look at
   the VPN check (VPN off, Netflix tile, OK, then Cancel), the player's audio/subtitle memory, and the dock timing.
2. Optional, only if asked: split the big files further (600 lines each is not realistic now, the owner agreed);
   move the remaining fixed colours into `Ui`.

The lesson that matters for smoothness: a view asks for a layout of the whole screen when its background goes
between none and a drawable, when a foreground is set, when an `ImageView` gets a picture of another size, and
when a wrap-content `TextView` changes its words. Attach once and change in place (`Art`, `QuietText`, `clear()`,
the dock's single glow).

## 7. Things that bit me (so they do not bite again)

- One ADB client at a time. A long `tv.py` call blocks the Mac job's check for that minute; that is fine.
- `pkill -f name` on the stick kills the shell running it if `name` is in its own command line. `ps` on this
  Android shows shell scripts as `sh`; read `/proc/<pid>/cmdline` to tell them apart.
- `am force-stop com.gathin.tvhome` closes the home screen and IPTV together (one package). The Home helper is
  a shell process and survives. Every install restarts the app too.
- Fire OS closes the app in the background when another app plays; `dumpsys meminfo` then prints nothing.
- The Write tool turns `\uXXXX` into the real character. Python patch scripts must then match the real
  character. After a file was changed by a script, Write refuses it: `rm` the file first, or patch with Python.
- Patch scripts: assert each pattern occurs exactly once before replacing; keep a backup; a replacement that
  spans "from marker A to marker B" deletes whatever sits between them (this once removed a method).
- `plain` in the catalogue has no spaces ("drishyam2"). SQLite returns the other columns from the row that has
  the `MIN()` when a query has exactly one min/max aggregate; version folding relies on that.
- `clipChildren` on a parent clips each child to the child's own box; a view is cut to its own bounds only
  when its parent clips. A padded row with `clipToPadding` (the default) cuts a selected button's rim.
- A blind key sequence once started a list refresh and changed three settings. Use hooks; restore settings.
- The screen checker's two false alarms are now silenced by page tags (`UiAudit.PANE`, `PANE_NO_GROW`); a new
  page drawn over the home screen should set one.
- After an install "Who's watching?" comes back; a hook sent before the home screen exists used to be ignored.
- On the home screen the row under the dock holds one app (Hulu): Left/Right there open Watch Next and the
  Control Center, so frame timings taken there measure page slides, not the grid.
- This folder was made by the app for the original session. **Deleting that session deletes the folder.**
