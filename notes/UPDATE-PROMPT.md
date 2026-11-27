# Update prompt: make the Fire TV home screen and IPTV player perfect, Apple-like, smooth, light and fast

Read all of this before changing anything. It is long because it is specific: every screen, every component,
every known fault and every measured number of this app is in it. Nothing here is generic advice.

## 0. How to use this prompt

1. You are continuing a working project. The app is `com.gathin.tvhome`: a home screen for Fire TV with an
   IPTV player inside it. Source: `fire-tv-cleanup/launcher`. Running log: `firetv-clean/LAUNCHER.md` (read
   its last five sections first). Earlier brief: `firetv-clean/TEN-OUT-OF-TEN.md`.
2. Work in the order of section 11. Each milestone has exit criteria; do not start the next until they are met
   or you have written down exactly which are not and why.
3. Appendix A is a list of code sites found by scanning the source. It is a worklist, not a suggestion: every
   line is either fixed, or answered in the log with a reason it stays.
4. Appendix B is a checklist per screen. Tick each line or write what failed.
5. When a decision belongs to the owner (section 1.4), stop and ask one short question with the choices.

## 1. Rules that do not bend

### 1.1 Safety
- Everything stays reversible. No root, no exploits. Never disable Amazon's launcher or updaters. Only
  `pm disable-user --user 0` for debloating, and only from a list.
- Never type, print, copy or log the IPTV account (server, user name, password). The owner types it on the TV.
  The stick-to-stick transfer is the only thing that moves it, sealed, between the owner's own TVs.
- No apps from unverified sources. PyPI packages already in `tools/requirements.txt` are fine.
- Never uninstall the app, never change its signing key: that would lose the typed IPTV login.
- The public copy (`fire-tv-cleanup-public`) is not touched unless asked. It must never contain names,
  photos, the town, a stick's address or the ADB key.

### 1.2 The TV is a living room
- The owner checks changes himself. Do not take screenshots or recordings, and do not drive the stick through
  screens, unless he asks for a check. After a change: build, unit tests, one install, confirm no crash in the
  log, and say plainly "not looked at on the TV".
- When he does ask for a check: confirm the stick is awake; open screens through hooks (Appendix C), never
  through guessed key presses; never send OK to a focus you have not confirmed; save settings first
  (`--es snapshot save`) and restore after; put the stick back to sleep if you woke it.
- One install per batch. Every install restarts the app under his hands.
- Work fast and report short: what changed, what was verified and how, what was not.

### 1.3 Decisions already made by the owner
- Search results never open an app. A result opens the title's page in Watch Next; the service is chosen there.
  Only the two rows named "YouTube: …" and "IPTV: …" under "Search elsewhere" may leave for an app.
- The search box inside Watch Next searches only Watch Next, with one row to widen.
- Left and Right never leave a screen's content. Tabs are reached with Up or Back.
- The Filter menu stays open between choices. Filters in force are blue; "Clear all filters" is red.
- Selected things are white with dark words (Apple TV's convention). No blue glass, no wallpaper tint on buttons.
- IMDb is yellow, Rotten Tomatoes red (60 % and up) or green. Scores are looked up in the background.
- One poster per title; versions (language, quality) live behind a Version button.
- Lists are not refreshed on opening the app: on request, or every few days.
- Approved idea: a public schedule as a backup guide where the provider sends none.
- Declined: phone as keyboard, automatic switching to another copy, franchise view, "Play something good",
  sports today, picture upscaling, an app switcher, online subtitles (for now), multi-view on a one-stream account.
- Removed and staying removed: the hidden revert feature; auto-focus on "Mark watched".
- The icon: near-black, a smoked-glass screen edged in gold, a ruby play mark, thin wide capitals.

### 1.4 Decisions that are the owner's (ask, do not assume)
- Anything that adds a job, file or setting on his Mac or another device.
- Anything that sends data anywhere new (a new web service, a new host).
- Removing a feature, or changing what a button he uses does.
- Anything that costs him a re-login, a re-download of lists he did not ask for, or a restart of the stick.

## 2. What "Apple-like" means in this app

These are the tests a change must pass. Each comes from something the owner said or from Apple's guidance for
TV: the focused item gains depth and grows; items need room to grow without moving their neighbours; content
keeps 60 pt from top and bottom and 80 pt from the sides of a 1920 x 1080 screen.

1. **One selector, never in doubt.** Exactly one thing on screen is selected and it is unmistakable from three
   metres: white with dark words (controls) or lifted and larger (pictures). No screen ever has nothing selected.
2. **Calm.** Few things per screen, generous space, one size of body text, no more than two weights. If a
   screen needs a legend to be understood, it has too much on it.
3. **Content is the colour.** The interface is neutral (white, greys, smoked glass). Colour comes from artwork.
   The only interface colours: blue for "on", red for "removes", yellow and red-or-green for the two scores,
   green for "done". Nothing else is tinted, and nothing takes its tint from the wallpaper.
4. **Glass is for chrome, not content.** Bars, panes and menus are glass over what is behind them. Lists,
   posters and text are never glass.
5. **Nothing jumps.** A page is laid out once. What arrives later appears in a place kept for it. Text never
   moves because other text loaded. The selector never moves by itself.
6. **Motion explains.** Going deeper moves in from the right, coming back from the left, a menu grows from its
   button, a pane settles from slightly small. One easing family, three durations. Nothing blinks, nothing
   slides for longer than a third of a second.
7. **Words are whole.** No label is cut, shortened, broken in the middle of a word, drawn over another, or
   smaller than 11 sp. Sentence case for everything a person reads; small capitals only for section captions.
8. **Fast is part of the look.** A press answers within 100 ms. A screen is usable within a second. Scrolling
   never hitches. If the stick cannot do something smoothly, do less of it.

## 3. Design tokens (use these; delete every other value)

All sizes in dp on a 960 x 540 dp screen (density 2.0). Appendix D lists what the code uses today; the work is
to bring that list down to this one.

### 3.1 Colour
| Token | Value | Use |
|---|---|---|
| ink-on-dark | #FFFFFF | titles, selected tab label when not focused |
| ink-on-dark-2 | #FFFFFF at 85 % | body text |
| ink-on-dark-3 | #FFFFFF at 65 % | secondary text, captions |
| ink-on-dark-4 | #FFFFFF at 45 % | disabled, hints (never below this) |
| ink-on-light | #16161A | words on a selected (white) thing |
| ink-on-light-2 | #16161A at 65 % | secondary words on a selected thing |
| selected | #FFFFFF to #E6E6EC, top to bottom | fill of whatever is selected |
| glass-rest | #FFFFFF 19 % to 11 %, rim #FFFFFF 24 % | buttons and capsules at rest |
| glass-pane | Frost glass + #0B0C12 at 30 % | panes, menus, the top bar |
| scrim | #050608 at 35 % | behind a pane |
| on | #4DA3FF | a filter in force, a switch that is on |
| removes | #FF6961 | clear, sign out, delete |
| done | #30B158 | watched, on the watchlist |
| imdb | #F5C518 | IMDb score |
| fresh / rotten | #FF6B5E / #8FD16A | Rotten Tomatoes 60 %+ / below |
| page | blurred wallpaper + #06060A at 30 % | page background in IPTV |

### 3.2 Type (Roboto on Fire OS; light for display sizes, regular for body, medium for buttons)
| Token | Size | Use |
|---|---|---|
| display | 32 sp light | page titles |
| title | 21 sp light | pane titles, search box |
| headline | 17 sp medium | row headings on Home, result titles |
| body | 15 sp regular | lists, settings rows, descriptions (line height 1.3) |
| label | 14 sp medium | buttons, tabs |
| note | 13 sp regular | poster titles, secondary lines |
| caption | 12 sp regular | hints, counts |
| micro | 11 sp medium, letter-spacing 0.12 | section captions in capitals; score tabs. Nothing smaller. |

### 3.3 Space, shape, depth
- Grid: 4 dp. Gaps between related things 8, between groups 16 or 24, page side margin 52 (IPTV) and 64 (pages).
- Safe margins: at least 30 dp top and bottom, 40 dp at the sides, for anything that must be read.
- Radii: 10 posters and small cards, 14 rows and fields, 16 cards, 20 menus, 28 panes, full capsule for buttons.
- Depth: only the selected poster or card casts a shadow (12 dp). Nothing else has elevation.

### 3.4 Motion
| Token | Duration | Curve | Use |
|---|---|---|---|
| quick | 140 ms | decelerate | focus scale, colour changes |
| move | 260 ms | decelerate(2) | page in and out, pane settle, sidebar slide (320 at most) |
| reveal | 220 ms | linear alpha | late content fading into its kept place |
- Focus growth: 1.05 capsules and cards, 1.07 posters, 1.03 wide strips. Tabs inside the bar do not grow.
- Never animate layout size on this stick; animate translation, scale and alpha only.
- Refresh glass after a move ends (`Frost.refreshGlass`), never during.

## 4. Components (one implementation each, shared by the home screen and IPTV)

Today `Today.java`, `Sheet.java` and `IptvActivity.java` each have their own `text()`, `button()`, `px()`,
`pill()`, row and caption builders. Build one `Ui` kit and delete the copies. For each component below: states,
then the rule that has been broken before.

- **Button (capsule).** Rest: glass-rest, label white. Selected: selected fill, label ink-on-light, scale 1.05.
  On (a mark that is set): a check before the label, never a colour fill. A button whose label changes keeps
  its width stable where possible. Broken before: text recoloured while selected became white on white.
- **Tab bar.** One glass capsule holding Home, Live TV, Movies, Series; Search in its own capsule; the profile
  picture at the right opens Settings. Current tab: a lighter fill. Selected tab: white. Moving onto a tab shows
  its screen after 180 ms. Broken before: the selector fell onto a tab when content was replaced, and the tab
  switched screens; a selected tab's rim was cropped by the bar.
- **Sidebar item.** Text only; current: light fill; selected: white. The sidebar slides away when the selector
  enters the list and back on Left or Back. Broken before: none since the slide; keep it.
- **Poster lockup.** Artwork 2:3, radius 10; title (note) and one line under it; a score tab at the foot of the
  artwork. Selected: scale 1.07, shadow, title white, a soft halo in the artwork's colour (alpha 120), fine
  white edge. The title text stands in until the artwork loads. Broken before: glow was a hard rectangle; score
  tab ran past the artwork; rims cropped by padded rows.
- **Wide card** (Continue Watching, channels). Small picture, title, line, progress. Selected: white.
- **Settings row.** Name left, value right, radius 14. Selected: white. A row that only informs is not selectable.
- **Drop-down menu.** Grows under its button at the right; glass showing the screen behind it blurred; the
  current choice ticked in blue; rows in force blue with a dot; "Clear" red, grey when there is nothing to
  clear. Up and Down move, OK chooses, Back returns one level, Left closes. Broken before: unreadable over
  posters; closed after one choice.
- **Text field.** Dark fill, bright edge when selected (never white fill). The keyboard opens on OK; the
  microphone button dictates while it is open.
- **Score tab.** "IMDb 7.1 · RT 83 %" in their colours; shortens to "IMDb 7.1 · 83 %", then "7.1 · 83 %", to
  fit the artwork. Provider's rating ("★ 7.2") only until the real scores are known.
- **Pane** (search, future dialogs). Glass, radius 28, settles from 0.97, scrim behind. At most two sections.
- **Notice.** One line at the bottom centre, glass capsule, 2.5 s. Never for something already visible.
- **Empty, loading, failed.** Every list has all three written out in words a person would say, with the one
  action that helps ("Fetch it now", "Try again"). No spinner without words after 1 s.

## 5. Every screen: what perfect looks like and what is known to be short of it

### 5.1 Home screen (launcher)
- **Home.** Greeting, clock, weather; dock with six tiles; Search, Resume, Tonight, profile, settings at top
  right. Perfect: the wallpaper is the picture, nothing else competes. Known gaps: moving apps in edit mode
  misbehaves (cases: first and last tile; crossing dock and grid; pin or unpin mid-move; hide then unhide;
  uninstall while editing; Back or Home mid-move; an app installed mid-edit; child profile; order after
  restart). The top bar can crowd the date when Search, Resume and Tonight all show: give it a rule for what
  yields first.
- **Profile picker.** Appears on start and after sleep. Must never cover a page opened on purpose from IPTV.
- **Control Center.** Night dim round button, Wi-Fi, Settings; weather as text; six tiles (VPN among them);
  Watch Next and Daily Brief switches; Profile, More settings; clocks and device. Width 424. Perfect: nothing
  cut at any name length; three clocks fit. Check with the longest city names.
- **More settings.** Cards by group with switches. Wider pane (560). Check every row at both widths.
- **Watch Next.** Search box (Watch Next only), own lists, moods, recommendations, charts. Known gaps: several
  caption sizes below 11 sp were raised to 10; raise to 11 and re-check widths. Its buttons do not grow when
  selected, so the checker's rim warnings there are false.
- **Title page (Watch Next).** Poster, facts, scores, two button rows (play; marks), people, where to watch.
  "Play on IPTV" opens the IPTV title page on the best version. Perfect: opens complete or with kept places.
- **Person page, own lists, Taste, Year in review, Share.** Each has a back stack entry; Back returns exactly.
- **Daily Brief.** News blocks with a YouTube button per source. YouTube opens the app first, the video 2.5 s
  later, so the signed-in account is used. Not confirmed with a Premium account: ask the owner.
- **Search pane.** Section 1.3. Check: results arriving in two steps never move the selector to another title.
- **Voice.** The remote's microphone button belongs to Alexa. Whether its spoken words can be seen by the app
  is being tested (a capture is waiting on the stick). If they can, route a voice search into the pane; if not,
  say so and stop.
- **Screensaver and Home cover.** Leave as they are; re-test only after changes to `MainActivity`.

### 5.2 IPTV
- **Welcome.** Icon arrives, "Welcome" and the name rise, opens onto the screen. Known gap: about 3 s of black
  before it on a cold start. Target: first frame within 1.2 s (section 6.1).
- **Sign-in.** Three fields, Sign in, "Receive from another TV". Errors in words. Never logs what was typed.
- **Home.** Language pill; Continue Watching; Favourite Channels; Your Watchlist; Recommended for You; From
  People You Follow; Favourites; New Films; New Series; each row ends in See all. Perfect: rows appear together,
  not one by one; a row with nothing is absent, not empty.
- **Live TV.** Sections (your languages, then kinds, then regions), Recent, a Category button, Sort, Schedules;
  a schedule pane. Known gaps: this provider sends no schedule (build the approved backup); 12,281 of 14,898
  channels have no logo (draw a monogram tile); 109 channel names occur twice (show the category beside them);
  no number entry; no "last channel".
- **Movies, Series.** Sidebar, six columns, Sort, Filter (quality, rating, year, language, genre). Known gaps:
  3,818 groups of exact copies show as "another copy" in the Version menu (show one; keep the other as a
  silent second address only if the owner changes his mind); 860 films and 3,741 series have no year (never fold
  two different no-year titles together: require the same category group or the same artwork); 7 names reduce
  to nothing (non-Latin; fall back to the raw name for identity); 4 impossible years (treat as no year).
- **See-all shelf.** Grid of a whole list; position kept on return.
- **Search tab.** Field, Films, Series, Channels rows. Searches the whole library whatever the language filter.
- **Settings.** Refresh, interval, languages, hide categories, scores, previews, clear, account, send, receive,
  sign out. Known gaps: Hide categories (three levels) not re-tested since its rewrite; add a PIN on categories
  (reuse the profile PIN).
- **Title page (film).** Built once; Play or Resume, Start over, Trailer, Favourite, Version; marks; plot;
  people (scrolls inside its own edges). Add: "original", "remake" or "dub" where the catalogue says.
- **Title page (series).** "Play S1 · E1" or Resume; seasons; episodes. Edge cases to prove: a season missing
  in the middle; season 0 specials; 200+ episodes; no episodes; episode titles that repeat the series name.
- **Player.** Controls hide 3 s after playback resumes; 5 s scrubbing (10, 30, 60, 180 when held); options
  (sound, audio, subtitles, picture, speed, timer, episodes); channel list; next-episode card. Add: remember the
  audio and subtitle choice per series; channel up and down, last channel; when a stream fails, say so plainly
  and offer the other versions (no automatic switching). Resume must be exact to 5 s.
- **Send and receive a setup.** Section 1.1. Not yet tried between two real sticks: ask the owner to try it.

## 6. Navigation: the rules every screen obeys

A remote has four directions, OK, Back, Home, Menu and three transport keys. Every rule below is testable.

1. **First selection.** Opening a screen puts the selector on the thing most people want next: the first
   unfinished item, the Play button, the current tab. Never on something destructive, never on "Refresh".
2. **Directions are literal.** A key moves the selector to the nearest thing in that direction inside the same
   region. Left and Right never leave a region; they stop at its edge (a soft "no" is fine, a jump is not).
   Up from the top row of content reaches the tab bar; Down from the tab bar returns to where the selector was.
3. **Back is a ladder, always one rung.** Menu closes → sub-page closes → list returns to its categories →
   content returns to its tab → the app closes. Back never skips a rung and never does two things.
4. **Home is absolute.** From anywhere in the home app: the home screen, pages slid away. From IPTV: Amazon's
   rule applies (the home screen opens; with the helper, at once).
5. **Return exactly.** Coming back from a title, the player or a menu puts the selector on what was opened,
   with the list scrolled where it was. A list that reloaded keeps the selector if the item still exists.
6. **No traps, no orphans.** Every selectable thing can be reached and left with the directions alone. No
   screen is ever without a selection (the checker reports this as "NOTHING IS SELECTED").
7. **Nothing moves the selector but the person.** Data arriving, pictures loading, a list refreshing: none of
   these may move it or change the screen. (Faults of this kind found so far: a tab stealing the selector when
   content was replaced; results redrawn under the selector; a remembered position pulling the selector into a
   grid while moving along the tabs.)
8. **OK answers at once.** Within 100 ms something visible happens: the control presses, a page starts to
   arrive, or words say what is happening ("Finding the trailer…"). Long work never freezes the selector.
9. **Hold and Menu are extras, never the only way.** Menu on a poster or channel toggles a favourite; holding
   OK opens a tile's menu. Everything they do is also reachable by ordinary presses.
10. **Transport keys work wherever something plays.** Play/Pause, Rewind and Fast-forward act on the player
    from any state of its controls; outside the player they do nothing.
11. **Edges tell the truth.** A row that continues shows part of the next item; a row that ends shows space.
    A list that is cut at a window's edge is cut cleanly, never over another control.
12. **One way to do each thing.** If two paths lead to the same place they must look the same when you arrive.

## 7. What is known about people in front of a TV, and what follows from it here

- **People take about ten minutes to choose, and a fifth give up.** Nielsen's Gracenote unit measured 10.5
  minutes per session spent deciding what to watch (2023); in Nielsen's surveys about one in five say they give
  up and do something else. Earlier (2019) Nielsen found adults browsing 7.4 minutes, most tuning to what they
  already know, and only about a quarter choosing from recommendations.
  *Here:* the first screen must offer something to press within one move: Continue Watching first, then the
  viewer's own watchlist, then recommendations. Never open on a catalogue. Keep "Resume" on the home screen.
  Measure it: from waking the TV to a film playing should take at most four presses for something already begun.
- **Fewer, clearer choices beat more.** Amazon's own guidance for Fire TV asks for low information density (two
  or three kinds of thing on a screen), sparse text, sizes readable from ten feet, and a layout whose up-down
  and left-right order is obvious. Google's TV guidance asks for instant, distinct feedback to every press.
  *Here:* one poster per title (done); rows of at most 18; at most seven rows on a home page; a pane with two
  sections; a menu with at most seven choices in view; no control whose meaning needs a legend.
- **The selector must always be visible and recoverable.** Amazon's accessibility guidance: focus always
  visible, high in contrast, and no screen may leave the user stuck. Apple: the focused item gains depth and
  grows, and neighbours leave it room.
  *Here:* white-on-dark selection with dark words; nothing selectable under 30 dp tall; section 6 rules 6 and 7.
- **Keep away from the edges.** Amazon: nothing important in the outer 5 % of the screen. Apple: 60 pt top and
  bottom, 80 pt sides at 1080p. *Here:* section 3.3 margins; check on the LG set the stick is now on, with its
  picture size setting at "Original".
- **Typing on a TV is the worst part of a TV.** Every text entry costs dozens of presses. *Here:* never ask
  for typing where a choice will do; remember the last search; let a second TV receive its setup from the
  first (done); keep the keyboard's microphone hint visible in every text box.
- **People return to the same few things.** Most sessions are a continuation. *Here:* resume points exact to
  5 s; "next episode" one press away; Recent channels; the last sort and language kept per profile.
- **Trust is lost in small breakages.** A cut word or a selector that jumps reads as "this is broken" even when
  everything works. *Here:* the screen checker and Appendix B exist for exactly this; run them before saying done
  whenever the owner asks for a check.

Sources: Nielsen figures as reported by NextTV, Fierce Video, TV Technology and Senal News; Amazon "Design and
User Experience Guidelines" for Fire TV and its app test criteria; Android "Design for TV"; Apple Human Interface
Guidelines (Focus and selection, Lockups, Layout); Smashing Magazine "Designing for TV" (2025).

## 8. Speed and smoothness

The stick is a Fire TV Stick 4K (first generation): four small cores, 1.5 GB of memory shared with Fire OS,
Android 7.1. Budget accordingly.

### 8.1 Budgets (measure before and after; write both in the log)
| What | Now | Target | How to measure |
|---|---|---|---|
| IPTV cold start to first frame | about 3 s of black | 1.2 s | `am start -W -n com.gathin.tvhome/.IptvActivity` (TotalTime) |
| IPTV cold start to usable Home | not measured | 2.0 s | log a line when Home's rows are attached |
| Home screen return after Home key | 0.5 s with helper | keep | existing `HomeWatchService` timing |
| Scrolling a poster grid | not measured since six columns | median 16 ms, 95th 33 ms | `firetv-clean/smooth.sh` (gfxinfo) |
| Watch Next scroll | median 19 ms | 16 ms | same |
| Sidebar slide, page change | not measured | no frame over 33 ms | gfxinfo during the move |
| Search: first results after typing stops | about 0.2 s | keep | log timestamps |
| Opening a title page | not measured | first frame 150 ms, complete 1.5 s | log timestamps |
| List import (99,609 titles) | about 90 s | 60 s, UI stays live | log |

### 8.2 Start-up
- `IptvActivity.onCreate` builds the tabs and Home synchronously and opens the database on the main thread.
  Draw the bar and the welcome first; open the database and build Home after the first frame (post it).
- Do not create both pools (pictures, lookups) and the blurred backdrop before the first frame.
- `Frost.page` blurs the wallpaper: reuse the home screen's already blurred bitmap; never blur twice.
- The one-time migrations (`foldLanguageNames`) must never run on a start that the owner is waiting on: they
  already run on a thread; keep it so, and never again add work to `fetchIfDue` that touches every row.

### 8.3 Scrolling and drawing
- A view is redrawn when anything it contains is invalidated. Never invalidate a container per frame
  (`SeasonView` once did). Animate only translation, scale, alpha.
- No shadow layers on text under 20 sp. No `saveLayer` (fading edges, alpha on groups with overlapping
  children) in anything that scrolls.
- Glass (`Frost.glass`) samples a bitmap at the view's screen position: it must not be used for list items.
  With the white selection, list rows no longer need it at all; remove it from rows and cards in IPTV.
- `RecyclerView`: `setHasFixedSize(true)`, a shared `RecycledViewPool` for poster cells, `setItemViewCacheSize`
  about one row, stable ids, and `notifyItemRangeChanged` instead of `notifyDataSetChanged` where the set did
  not change. Prefetch is on by default; keep the grid's rows the same height so it works.
- The global layout listener `free(root)` walks the whole tree on every layout pass. Replace it with setting
  `clipToPadding(false)` where rows are built (one helper), then delete the listener.

### 8.4 Pictures
- One decode size per use: 185 px wide for grid posters at 2x is too small on this screen; use 342 for the
  grid, 185 for search rows, 500 for the title page. Decode with `inSampleSize` to at most the view's size, in
  RGB_565, never larger.
- Memory cache by bytes, sized from `ActivityManager.getMemoryClass()` (an eighth of it, at most 24 MB). Trim on
  `onTrimMemory`. Disk cache capped (say 60 MB) with oldest-first deletion: today it only grows.
- Five download threads compete with playback start: drop to three, and pause them while the player is opening.
- Cancel a request when its cell is recycled (today it is skipped only when its turn comes).

### 8.5 Data
- Every query runs off the main thread except single-row lookups by key. `db.versions()` and `db.meta()` on
  the main thread are single-key and may stay; anything with GROUP BY may not.
- Folding versions groups the whole library on every list load (about 60 ms on a laptop, several hundred on
  the stick). Keep a column `lead` (1 for the best version of each title under the current language choice),
  recomputed when the languages change, so a list is a plain indexed query.
- Add an index on `(kind, plain, year)`. Check each query with `EXPLAIN QUERY PLAN` against the catalogue copy.
- The score fill writes one row a second: batch ten per transaction.

### 8.6 Network
- One shared connection policy: 6 s connect, 10 s read, three tries with back-off for lists, none for pictures.
- The film-catalogue lookups (scores, posters) must back off on failure (they stop after three in a row today:
  also wait ten minutes before starting again) and must never run during playback.
- Never fetch what is already known: scores are kept for 30 days, posters for good.

## 9. Memory

- Measure first: `dumpsys meminfo com.gathin.tvhome` on the home screen, on IPTV Home, in a grid after scrolling
  200 rows, and in the player. Write the four numbers (Total PSS) in the log. Targets: home 110 MB, IPTV grid
  150 MB, player 170 MB. If the numbers are already under, say so and move on.
- The home screen and IPTV live in one process. When IPTV is in front the home screen's wallpapers, its blurred
  copies and Watch Next's page stay in memory. On `onTrimMemory(TRIM_MEMORY_UI_HIDDEN)` in `MainActivity`: drop
  the Watch Next page, the wallpaper bitmaps that are not showing, and Frost's caches; rebuild on return.
- Wallpapers are 1920 x 1080 ARGB (8 MB each). Decode the showing one only; decode the next on a thread just
  before it is needed; keep at most two.
- `Frost` keeps blurred copies: one small (quarter size or less) copy is enough for every kind of glass.
- Static collections that only grow: `IptvStore.bad`, `metaNear` (capped at 600: fine), `Charts.cache`. Cap
  each, clear on sign-out and on trim.
- The player: release ExoPlayer in `onStop`, not only in `onDestroy`; null the surface; stop the preview
  retriever. Leaving the player must give its memory back before the list is redrawn.
- No `largeHeap`. No bitmap larger than the screen. No bitmap kept that is not on screen or in the bounded cache.
- Look for leaks once with the hooks: open and close each screen ten times and compare `meminfo` Views and
  Activities counts; they must not grow.

## 10. Code: structure that keeps it correct

- **Split by screen.** `IptvActivity` (3,500 lines) becomes: `IptvActivity` (stack, tabs, keys, hooks),
  `IptvHome`, `IptvLibrary` (sidebar, grid, sort, filter), `IptvLive` (sections, schedule), `IptvTitle`,
  `IptvSearch`, `IptvSettings` (with languages, hide categories, transfer screens), `IptvMenus`. `Today`
  (2,800 lines) becomes `Today` (page shell, back stack), `TodayLists`, `TodayTitle`, `TodayPerson`,
  `TodayNews`, `TodayOwn` (taste, year, share). One screen, one file, under 600 lines each.
- **One kit.** `Ui` holds tokens (section 3) and the component builders (section 4). `Today`, `Sheet`,
  `SearchOverlay` and the IPTV screens all use it. Delete the private `text()`, `button()`, `pill()`, `px()`,
  `shape()` copies. A colour or size written as a number outside `Ui` is a defect.
- **One place for each rule.** Matching a title to the catalogue: `pick()` only. Ranking versions:
  `Xtream.rank()` only. Opening YouTube: `Charts.openYouTube()` only. Focus containment: the root only.
- **Threads.** One shared executor for short work, one single thread for the database writer, the picture pool,
  the lookup pool. No bare `new Thread` (Appendix A lists every one).
- **Lifecycle.** Everything posted with a delay is cancelled in `onDestroy`; every listener added to a
  `ViewTreeObserver` is removed; every animator is cancelled when its view is detached.
- **Names and comments.** Keep the present style: comments say why, in plain words. No commented-out code.
- **Tests.** Every rule in section 6 that can be tested without a screen gets a unit test; every edge class in
  section 11 gets one built from the real names. Target: 60 tests (16 today).
- **No behaviour change during the split.** Split first with tests green and the checker's findings unchanged,
  then improve. Install over the top with the same signing key.

## 11. Edge cases: what each must do

| Case (real example from this library) | Expected |
|---|---|
| A film and its remake a year apart ("Drishyam 2" 2021 and 2022) | Two titles, each with its own scores; never matched to each other |
| Same name, a year between two candidates ("Drishyam" 2014 against 2013 and 2015) | No match rather than a guess |
| Many versions of one title ("Leo" 2023: 15) | One poster, "15 versions", Version menu in language order then quality |
| Exact copies (same language and quality: 3,818 groups) | One entry in the Version menu |
| A language written into the name ("Drishyam Hindi (2015)") | Folded into the title when its twin exists |
| No year (860 films, 3,741 series) | Never folded with a different title of the same name |
| Film and series with one name and year (83) | Kept apart everywhere, labelled Film or Series |
| Names that reduce to nothing ("(Tillu)²", Arabic titles: 7) | Keep their own identity; searchable by their raw name |
| Very short names ("V", "96", "1408") | Found by exact search; not matched to longer names |
| Impossible years ("LX (2048)", "Endgame (2050)") | Treated as no year; not sorted to the top of "newest" |
| Names with a bar ("Taylor Swift | The Eras Tour") | Shown whole; not mistaken for a category prefix |
| No artwork (3,888 films; 12,281 channels) | Title stands in; catalogue poster if found; channels get a monogram |
| No stated language (3,184 films) | Hidden while languages are chosen unless the owner allows them; never in a wrong section |
| Rows of ##### between channels | Never listed |
| Channel names used twice (109) | Category shown beside the name |
| Adult categories | In no smart section; absent on a child's profile; PIN when that exists |
| A series with no episodes | The page says so; the Play button says so when pressed |
| A stream that fails or never starts | Words within 10 s, the other versions offered, Back works at once |
| The account's one stream is in use elsewhere | Say that plainly; do not retry in a loop |
| Offline | Lists and the library still open; pictures show titles; scores and search say they need the network |
| The provider is slow or returns half a list | Keep the old list; say the refresh failed; never leave an empty library |
| A filter that leaves nothing | "Nothing here matches: …" with the filters named, and Clear one press away |
| A long title, a long cast name, a long city | Shown whole or ended with "…" at a word; never cut mid-letter, never over a neighbour |
| The profile is a child's | Only children's sections; no adult categories; PIN to leave when set |
| The stick restarts | Everything works; Home is slower until the helper returns (the Mac job restarts it) |
| Two TVs, one account | The transfer copies; playing on both at once fails with plain words |

## 12. Verifying, in the two modes the owner uses

**Default (no check asked for).** Unit tests green; build; one install; `logcat` shows no crash; the log entry
says "not looked at on the TV". Say what he should try.

**When he asks for a check.** Stick awake and free; `--es snapshot save`; open each changed screen by hook
(Appendix C); run the checker (`firetv-clean/audit.sh`) and read every finding; measure with `smooth.sh` if
motion changed; `--es snapshot restore` and confirm in the saved values; sleep the stick if you woke it. Only
then capture a screen, and only the screens he asked about.

The checker reports: text cut at the side or bottom; short labels shortened; words broken across lines; text
under 10 sp (raise its floor to 11 when section 3.2 is in place); text on or touching text; a rim that would
be cut by padding or an edge; a button over a picture; a screen with nothing selected. Its rim warnings are
false where a control does not grow when selected; make every control grow or teach the checker which do not.

## 13. Order of work

| Milestone | What | Done when |
|---|---|---|
| M0 Measure | The numbers in 8.1 and 9, written in the log; Appendix D regenerated | Every "not measured" has a number |
| M1 One kit | `Ui` tokens and components; home screen and IPTV use them | No colour or size literal outside `Ui`; checker findings unchanged |
| M2 Split | Files per screen (section 10) | No file over 600 lines; tests green; behaviour unchanged |
| M3 Start-up and memory | 8.2, 8.4, section 9 | Targets in 8.1 and 9 met or the gap explained |
| M4 Smooth | 8.3, 8.5; Appendix A items | Scroll and move targets met |
| M5 Navigation | Section 6 as tests and fixes; home-screen edit mode | Every rule has a test or a named check; edit-mode cases pass |
| M6 Edge cases | Section 11, each with a unit test | All rows pass |
| M7 Live TV | Backup guide, monograms, numbers, last channel, Hide categories re-test, PIN | Section 5.2 Live TV has no known gap |
| M8 Player | Remember audio and subtitles; failure words; resume to 5 s | Section 5.2 Player has no known gap |
| M9 Polish | Sections 2 to 4 on every screen; Appendix B | Every line ticked or answered |

After each milestone: one paragraph in the log, one install, and three lines to the owner (changed, verified
how, not verified). Ask before anything in section 1.4.

## 14. How to report

One table per milestone: part, before, after, evidence (test names, checker output, numbers), not verified.
Then one line: what the owner should try on the TV. No screenshots unless he asks.

## Appendix A. Code worklist (generated from the source)

Every line is a place in the code, with what to do about its kind. Tick it when fixed, or answer it in the log.

236 sites in 39 files.


### A1. Bare threads (6)

Run on the shared executor (section 10); name the work; make it cancellable when its screen closes.

- [ ] `HomeWatchService.java:47`  new Thread(() -> {
- [ ] `HomeWatchService.java:77`  new Thread(this::watch, "home-watch").start();
- [ ] `HomeWatchService.java:78`  new Thread(this::startHelper, "helper-start").start();
- [ ] `Transfer.java:217`  new Thread(() -> {
- [ ] `Ui.java:227`  Thread t = new Thread(() -> {
- [ ] `Xtream.java:210`  new Thread(() -> {

### A2. Bitmaps made or decoded (18)

Size to the view, RGB_565 unless it needs alpha, reuse or bound it (sections 8.4, 9).

- [ ] `AppAdapter.java:285`  Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
- [ ] `AppAdapter.java:302`  Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
- [ ] `AppAdapter.java:324`  Bitmap b = Bitmap.createBitmap(24, 24, Bitmap.Config.ARGB_8888);
- [ ] `AppAdapter.java:340`  android.graphics.Bitmap b = android.graphics.Bitmap.createBitmap(n, n, android.graphics.Bitmap.…
- [ ] `AppAdapter.java:639`  Bitmap bmp = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888);
- [ ] `Frost.java:115`  Bitmap out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
- [ ] `HomeCover.java:75`  picture = Bitmap.createBitmap(w, h, Bitmap.Config.RGB_565);
- [ ] `IptvActivity.java:1021`  android.graphics.Bitmap small = android.graphics.Bitmap.createBitmap(w, h, android.graphics.Bit…
- [ ] `IptvActivity.java:2874`  halo = android.graphics.Bitmap.createBitmap(160, 216, android.graphics.Bitmap.Config.ALPHA_8);
- [ ] `IptvStore.java:286`  BitmapFactory.decodeByteArray(all, 0, all.length, o);
- [ ] `IptvStore.java:291`  Bitmap got = BitmapFactory.decodeByteArray(all, 0, all.length, o);
- [ ] `MainActivity.java:1323`  dark = android.graphics.Bitmap.createBitmap(16, 9, android.graphics.Bitmap.Config.RGB_565);
- [ ] `MainActivity.java:1352`  return android.graphics.Bitmap.createBitmap(px, w, h, android.graphics.Bitmap.Config.ARGB_8888);
- [ ] `Sheet.java:897`  android.graphics.BitmapFactory.decodeResource(a.getResources(), MainActivity.WALLPAPERS[index],…
- [ ] `Today.java:1072`  BitmapFactory.decodeByteArray(data, 0, data.length, o);
- [ ] `Today.java:1077`  final Bitmap b = BitmapFactory.decodeByteArray(data, 0, data.length, o);
- [ ] `Today.java:2932`  Bitmap b = BitmapFactory.decodeFile(f.getPath());
- [ ] `Today.java:2978`  Bitmap b = BitmapFactory.decodeFile(f.getPath());

### A3. Shadows, layers, blur, elevation (29)

None in anything that scrolls; text shadows only at 20 sp and up; elevation only on the selected picture (3.3, 8.3).

- [ ] `IptvActivity.java:155`  mark.setElevation(px(18));
- [ ] `IptvActivity.java:1439`  panel.setElevation(px(16));
- [ ] `IptvActivity.java:1734`  place.setShadowLayer(10f, 0f, 2f, 0xB3000000);
- [ ] `IptvActivity.java:1807`  title.setShadowLayer(12f, 0f, 2f, 0x80000000);
- [ ] `IptvActivity.java:2841`  card.setElevation(f ? px(12) : 0);
- [ ] `IptvActivity.java:2876`  p.setMaskFilter(new android.graphics.BlurMaskFilter(22f, android.graphics.BlurMaskFilter.Blur.N…
- [ ] `IptvActivity.java:3928`  name.setShadowLayer(12f, 0f, 2f, 0x80000000);
- [ ] `IptvPlayer.java:157`  subtitles.setShadowLayer(8f, 0f, 2f, 0xFF000000);
- [ ] `MainActivity.java:322`  btnTonight.setShadowLayer(7f, 0f, 1f, 0x80000000);
- [ ] `MainActivity.java:398`  btnResume.setShadowLayer(7f, 0f, 1f, 0x80000000);
- [ ] `MainActivity.java:1101`  t.setShadowLayer(6f, 0f, 1f, 0x80000000);
- [ ] `MainActivity.java:1145`  popup.setElevation(0f);
- [ ] `MainActivity.java:1720`  t.setShadowLayer(8f, 0f, 1f, 0x99000000);
- [ ] `MainActivity.java:1858`  popup.setElevation(0f);
- [ ] `MainActivity.java:1961`  popup.setElevation(0f);
- [ ] `PhotoDream.java:77`  caption.setShadowLayer(10f, 0f, 1f, 0x99000000);
- [ ] `PhotoDream.java:161`  c.setShadowLayer(12f, 0f, 2f, 0x99000000);
- [ ] `Profiles.java:141`  t.setShadowLayer(8f, 0f, 1f, 0x80000000);
- [ ] `Sheet.java:77`  p.setElevation(0f);
- [ ] `Sheet.java:601`  n.setShadowLayer(0f, 0f, 0f, 0); // on an even dark card text needs no shadow, and shadows slow…
- [ ] `Sheet.java:605`  w.setShadowLayer(0f, 0f, 0f, 0);
- [ ] `Sheet.java:622`  r.value.setShadowLayer(0f, 0f, 0f, 0);
- [ ] `Sheet.java:1346`  t.setShadowLayer(6f, 0f, 1f, 0x66000000);
- [ ] `Taste.java:276`  label.setShadowLayer(6f, 0f, 1f, 0x73000000);
- [ ] `Taste.java:418`  if (earned) text.setShadowLayer(4f, 0f, 1f, 0x66000000);
- [ ] `Today.java:1146`  name.setShadowLayer(12f, 0f, 2f, 0x80000000);
- [ ] `Today.java:3054`  if (sp >= 20) t.setShadowLayer(7f, 0f, 1f, 0x73000000);
- [ ] `Weather.java:459`  v.setShadowLayer(bright ? 6f : 8f, 0f, 1f, bright ? 0x59FFFFFF : 0x99000000);
- [ ] `Weather.java:474`  v.setShadowLayer(8f, 0f, 1f, 0x99000000);

### A4. Work posted for later (63)

Must be cancelled when its screen or view goes away; check each has a matching removal.

- [ ] `Charts.java:347`  new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(() -> {
- [ ] `HomeCover.java:98`  main.postDelayed(DOWN, HOLD_MS);
- [ ] `HomeCover.java:153`  if (android.os.SystemClock.uptimeMillis() < drawUntil) main.postDelayed(this, 33);
- [ ] `IptvActivity.java:186`  main.postDelayed(() -> {
- [ ] `IptvActivity.java:310`  if (newestOf == Xtream.MOVIES || newestOf == Xtream.SERIES) main.postDelayed(() -> {
- [ ] `IptvActivity.java:341`  if (which != null) main.postDelayed(() -> {
- [ ] `IptvActivity.java:348`  if (pickRow >= 0) main.postDelayed(() -> {
- [ ] `IptvActivity.java:358`  main.postDelayed(() -> {
- [ ] `IptvActivity.java:394`  main.postDelayed(this, 500);
- [ ] `IptvActivity.java:908`  main.postDelayed(() -> {
- [ ] `IptvActivity.java:1521`  main.postDelayed(() -> {
- [ ] `IptvActivity.java:1593`  if (Xtream.busy) main.postDelayed(() -> {
- [ ] `IptvActivity.java:1899`  main.postDelayed(tick[0], 9000);
- [ ] `IptvActivity.java:1901`  main.postDelayed(tick[0], 9000);
- [ ] `IptvActivity.java:2215`  if (Xtream.busy) main.postDelayed(() -> {
- [ ] `IptvActivity.java:2742`  main.postAtTime(choose, side, android.os.SystemClock.uptimeMillis() + 220);
- [ ] `IptvActivity.java:3146`  main.postDelayed(() -> {
- [ ] `IptvActivity.java:3186`  main.postAtTime(() -> Ui.work(() -> {
- [ ] `IptvPlayer.java:369`  main.postDelayed(() -> {
- [ ] `IptvPlayer.java:456`  main.postDelayed(() -> {
- [ ] `IptvPlayer.java:527`  main.postDelayed(this, 500);
- [ ] `IptvPlayer.java:551`  main.postDelayed(this, 1000);
- [ ] `IptvPlayer.java:580`  main.postDelayed(hide, 3500);
- [ ] `IptvPlayer.java:589`  main.postDelayed(hide, 3000);
- [ ] `IptvPlayer.java:615`  main.postDelayed(commit, 900);
- [ ] `IptvPlayer.java:695`  main.postDelayed(tune, 1500);
- [ ] `IptvPlayer.java:885`  main.postDelayed(this::showSheet, 250);
- [ ] `IptvPlayer.java:903`  main.postDelayed(this::showSheet, 250);
- [ ] `MainActivity.java:153`  handler.postDelayed(this, MINUTE_MS);
- [ ] `MainActivity.java:445`  grid.postDelayed(() -> today.openPersonFromOutside(who), 500);
- [ ] `MainActivity.java:485`  handler.postDelayed(minuteTick, MINUTE_MS);
- [ ] `MainActivity.java:568`  if (intent != null && intent.getBooleanExtra("edit", false)) grid.postDelayed(this::startEdit, …
- [ ] `MainActivity.java:571`  if (intent != null && intent.getBooleanExtra("panel", false)) grid.postDelayed(this::showContro…
- [ ] `MainActivity.java:572`  if (intent != null && intent.getBooleanExtra("today", false)) grid.postDelayed(today::show, 400…
- [ ] `MainActivity.java:579`  if (intent != null && intent.getBooleanExtra("person", false)) grid.postDelayed(today::showFirs…
- [ ] `MainActivity.java:582`  grid.postDelayed(() -> today.showOwn(which, part), 400);
- [ ] `MainActivity.java:584`  if (intent != null && intent.getBooleanExtra("appmenu", false)) grid.postDelayed(() -> {
- [ ] `MainActivity.java:588`  if (intent != null && intent.getBooleanExtra("homehelp", false)) grid.postDelayed(() -> {
- [ ] `MainActivity.java:594`  grid.postDelayed(() -> today.openPersonFromOutside(who), 300);
- [ ] `MainActivity.java:600`  grid.postDelayed(() -> search.show(words, true), 400);
- [ ] `MainActivity.java:605`  grid.postDelayed(() -> search.show(words), 400);
- [ ] `MainActivity.java:607`  if (intent != null && intent.getBooleanExtra("match", false)) grid.postDelayed(today::showMatch…
- [ ] `MainActivity.java:608`  if (intent != null && intent.getBooleanExtra("glance", false)) grid.postDelayed(() -> setQuiet(…
- [ ] `MainActivity.java:609`  if (intent != null && intent.getBooleanExtra("extras", false)) grid.postDelayed(() -> {
- [ ] `MainActivity.java:614`  grid.postDelayed(() -> today.showMood(which), 400);
- [ ] `MainActivity.java:616`  if (intent != null && intent.getBooleanExtra("news", false)) grid.postDelayed(() -> today.show(…
- [ ] `MainActivity.java:617`  if (intent != null && intent.getBooleanExtra("seeall", false)) grid.postDelayed(today::showFirs…
- [ ] `MainActivity.java:618`  if (intent != null && intent.getBooleanExtra("title", false)) grid.postDelayed(today::showFirst…
- [ ] `MainActivity.java:619`  if (intent != null && intent.getBooleanExtra("wallpapers", false)) grid.postDelayed(() -> {
- [ ] `MainActivity.java:622`  if (intent != null && intent.getBooleanExtra("customize", false)) grid.postDelayed(() -> {
- [ ] `MainActivity.java:1112`  t.postDelayed(() -> t.animate().alpha(0f).translationY(-12 * density).setDuration(320).withEndA…
- [ ] `MainActivity.java:1417`  if (prefs().getBoolean("quiet_mode", true)) handler.postDelayed(goQuiet, prefs().getInt("quiet_…
- [ ] `PhotoDream.java:54`  handler.postDelayed(this, SLIDE_MS);
- [ ] `SearchOverlay.java:162`  main.postAtTime(() -> look(false), SearchOverlay.this, android.os.SystemClock.uptimeMillis() + …
- [ ] `SearchOverlay.java:163`  main.postAtTime(() -> look(true), SearchOverlay.this, android.os.SystemClock.uptimeMillis() + 7…
- [ ] `SearchOverlay.java:171`  main.postDelayed(() -> {
- [ ] `SearchOverlay.java:183`  main.postDelayed(() -> {
- [ ] `Sheet.java:187`  a.grid.postDelayed(a::startEdit, 380);
- [ ] `Sheet.java:683`  a.grid.postDelayed(a::startEdit, 380);
- [ ] `Sheet.java:1167`  box.postDelayed(() -> {
- [ ] `SleepTimer.java:38`  handler.postDelayed(pending, next * 60_000L);
- [ ] `SleepTimer.java:50`  handler.postDelayed(pending, minutes * 60_000L);
- [ ] `Today.java:662`  body.postDelayed(new Runnable() {

### A5. Network calls (7)

One shared policy for timeouts and retries; never on the main thread; never during playback unless it is the stream (8.6).

- [ ] `Charts.java:365`  HttpURLConnection c = (HttpURLConnection) new URL(search).openConnection();
- [ ] `Charts.java:1033`  HttpURLConnection c = (HttpURLConnection) new URL(address).openConnection();
- [ ] `IptvStore.java:267`  HttpURLConnection h = (HttpURLConnection) new URL(url).openConnection();
- [ ] `Today.java:1058`  HttpURLConnection c = (HttpURLConnection) new URL(address).openConnection();
- [ ] `Today.java:2922`  HttpURLConnection c = (HttpURLConnection) new URL("https://www.google.com/s2/favicons?sz=128&do…
- [ ] `Weather.java:484`  HttpURLConnection c = (HttpURLConnection) new URL(address).openConnection();
- [ ] `Xtream.java:597`  HttpURLConnection c = (HttpURLConnection) new URL(address).openConnection();

### A6. Database statements (35)

Off the main thread unless a single-key read; check with EXPLAIN QUERY PLAN; batch writes (8.5).

- [ ] `IptvDb.java:44`  db.execSQL("CREATE TABLE item(_id INTEGER PRIMARY KEY, kind INTEGER, sid TEXT, name TEXT, clean…
- [ ] `IptvDb.java:46`  db.execSQL("CREATE UNIQUE INDEX item_key ON item(kind, sid)");
- [ ] `IptvDb.java:47`  db.execSQL("CREATE INDEX item_cat ON item(kind, cat)");
- [ ] `IptvDb.java:48`  db.execSQL("CREATE INDEX item_plain ON item(kind, plain)");
- [ ] `IptvDb.java:49`  db.execSQL("CREATE INDEX item_added ON item(kind, added)");
- [ ] `IptvDb.java:50`  db.execSQL("CREATE TABLE cat(kind INTEGER, cid TEXT, name TEXT, pos INTEGER, n INTEGER DEFAULT …
- [ ] `IptvDb.java:51`  db.execSQL("CREATE TABLE epg(sid TEXT, start INTEGER, stop INTEGER, title TEXT, about TEXT, fet…
- [ ] `IptvDb.java:52`  db.execSQL("CREATE INDEX epg_sid ON epg(sid, start)");
- [ ] `IptvDb.java:57`  db.execSQL("DROP TABLE IF EXISTS item");
- [ ] `IptvDb.java:58`  db.execSQL("DROP TABLE IF EXISTS cat");
- [ ] `IptvDb.java:59`  db.execSQL("DROP TABLE IF EXISTS epg");
- [ ] `IptvDb.java:116`  try (Cursor c = db.rawQuery("SELECT cid, name, lang FROM cat WHERE kind=" + kind, null)) {
- [ ] `IptvDb.java:182`  db.execSQL("UPDATE cat SET n=(SELECT COUNT(*) FROM item WHERE item.kind=cat.kind AND item.cat=c…
- [ ] `IptvDb.java:199`  db.execSQL("UPDATE item SET clean = rtrim(substr(clean, 1, length(clean) - 2)) WHERE kind=" + k…
- [ ] `IptvDb.java:202`  db.execSQL("UPDATE item SET clean = rtrim(substr(clean, 1, length(clean) - " + n + ")), plain =…
- [ ] `IptvDb.java:278`  try (Cursor c = getReadableDatabase().rawQuery("SELECT COUNT(*) FROM item WHERE kind=" + kind, …
- [ ] `IptvDb.java:286`  try (Cursor c = getReadableDatabase().rawQuery("SELECT cid, name, n, lang FROM cat WHERE kind="…
- [ ] `IptvDb.java:382`  try (Cursor c = getReadableDatabase().rawQuery(sql, args.toArray(new String[0]))) {
- [ ] `IptvDb.java:403`  try (Cursor c = getReadableDatabase().rawQuery("SELECT " + COLS + " FROM item WHERE _id IN (" +…
- [ ] `IptvDb.java:419`  try (Cursor c = getReadableDatabase().rawQuery("SELECT " + COLS + " FROM item WHERE kind=? AND …
- [ ] `IptvDb.java:436`  try (Cursor c = getReadableDatabase().rawQuery("SELECT genre FROM item WHERE kind=" + kind + " …
- [ ] `IptvDb.java:458`  try (Cursor c = getReadableDatabase().rawQuery("SELECT lang, COUNT(*) FROM item WHERE kind>0 AN…
- [ ] `IptvDb.java:478`  try (Cursor c = getReadableDatabase().rawQuery(sql, new String[]{"%" + want + "%", want + "%"})…
- [ ] `IptvDb.java:491`  try (Cursor c = getReadableDatabase().rawQuery("SELECT " + COLS + " FROM item WHERE kind=? AND …
- [ ] `IptvDb.java:503`  if (!db.isReadOnly()) db.execSQL("CREATE TABLE IF NOT EXISTS meta(key TEXT PRIMARY KEY, imdb TE…
- [ ] `IptvDb.java:508`  try (Cursor c = getWritableDatabase().rawQuery("SELECT imdb, tomato, poster FROM meta WHERE key…
- [ ] `IptvDb.java:519`  db.execSQL("CREATE INDEX IF NOT EXISTS item_title ON item(kind, plain, year)");
- [ ] `IptvDb.java:521`  db.execSQL("UPDATE item SET plain = lower(trim(clean)) WHERE plain = '' AND kind > 0");
- [ ] `IptvDb.java:523`  db.execSQL("UPDATE item SET year = 0 WHERE kind > 0 AND year <> 0 AND (year < 1900 OR year > " …
- [ ] `IptvDb.java:538`  try (Cursor c = getWritableDatabase().rawQuery("SELECT COUNT(*) FROM meta", null)) {
- [ ] `IptvDb.java:551`  try (Cursor c = getWritableDatabase().rawQuery(sql, null)) {
- [ ] `IptvDb.java:576`  try (Cursor c = getReadableDatabase().rawQuery("SELECT " + COLS + " FROM item WHERE kind=? AND …
- [ ] `IptvDb.java:607`  try (Cursor c = getReadableDatabase().rawQuery("SELECT " + COLS + " FROM item WHERE kind=? AND …
- [ ] `IptvDb.java:661`  try (Cursor c = getReadableDatabase().rawQuery("SELECT MAX(fetched) FROM epg WHERE sid=?", new …
- [ ] `IptvDb.java:669`  try (Cursor c = getReadableDatabase().rawQuery("SELECT start, stop, title, about FROM epg WHERE…

### A7. Whole-list redraws (3)

Use a range or item change where the set did not change; keep the selector (6.5, 8.3).

- [ ] `AppAdapter.java:268`  notifyDataSetChanged();
- [ ] `AppAdapter.java:484`  } else notifyDataSetChanged();
- [ ] `IptvActivity.java:2489`  titles.notifyDataSetChanged();

### A8. Listeners on the view tree (10)

Each needs its removal; the layout listener that un-clips the tree is to be replaced (8.3).

- [ ] `IptvActivity.java:98`  root.getViewTreeObserver().addOnGlobalLayoutListener(() -> free(root));
- [ ] `IptvActivity.java:99`  root.getViewTreeObserver().addOnGlobalFocusChangeListener((old, now) -> shadeHeads());
- [ ] `IptvActivity.java:100`  root.getViewTreeObserver().addOnPreDrawListener(() -> {
- [ ] `IptvActivity.java:2383`  v.getViewTreeObserver().addOnGlobalFocusChangeListener(follow);
- [ ] `IptvActivity.java:2392`  if (row.isAttachedToWindow()) row.getViewTreeObserver().addOnGlobalFocusChangeListener(follow);
- [ ] `IptvPlayer.java:171`  root.getViewTreeObserver().addOnPreDrawListener(() -> {
- [ ] `MainActivity.java:174`  root.getViewTreeObserver().addOnPreDrawListener(() -> {
- [ ] `MainActivity.java:410`  getWindow().getDecorView().getViewTreeObserver().addOnGlobalFocusChangeListener((oldF, newF) ->…
- [ ] `MainActivity.java:1160`  grid.getViewTreeObserver().addOnGlobalLayoutListener(new ViewTreeObserver.OnGlobalLayoutListene…
- [ ] `Sheet.java:1322`  sc.getViewTreeObserver().addOnPreDrawListener(new android.view.ViewTreeObserver.OnPreDrawListen…

### A9. Hand-made animators (5)

Use the three motion tokens (3.4); cancel on detach; never animate layout size.

- [ ] `AppAdapter.java:549`  android.animation.ObjectAnimator a = android.animation.ObjectAnimator.ofFloat(
- [ ] `IptvActivity.java:2346`  android.animation.ValueAnimator a = android.animation.ValueAnimator.ofFloat(open[0], show ? 1f …
- [ ] `Sheet.java:483`  widening = android.animation.ValueAnimator.ofInt(p.getLayoutParams().width, to).setDuration(Ui.…
- [ ] `Sheet.java:557`  android.animation.ValueAnimator an = android.animation.ValueAnimator.ofFloat(at, on ? 1f : 0f).…
- [ ] `Taste.java:278`  ValueAnimator a = ValueAnimator.ofFloat(0f, 1f).setDuration(900);

### A10. Glass drawn per view (21)

Glass is for chrome. Remove it from list rows and cards; keep it for bars, panes and the home screen's own controls (2.4, 8.3).

- [ ] `IptvActivity.java:2321`  guide.setBackground(Frost.glass(guide, px(18), false, Ui.FOCUS));
- [ ] `MainActivity.java:402`  st.addState(new int[]{android.R.attr.state_focused}, Frost.glass(pill, -1, true, Ui.FOCUS));
- [ ] `MainActivity.java:403`  st.addState(new int[]{}, Frost.glass(pill, -1, false, Ui.FOCUS));
- [ ] `MainActivity.java:1562`  b.setBackground(Frost.glass(b, -1, i == vpnAt, Ui.FOCUS));
- [ ] `SearchOverlay.java:333`  r.setOnFocusChangeListener((v, f) -> r.setBackground(f ? Frost.glass(r, px(16), true, 0xFFFFFFF…
- [ ] `Sheet.java:298`  final Runnable paint = () -> card.setBackground(Frost.glass(card, Ui.MODULE * d, card.isFocused…
- [ ] `Sheet.java:380`  c.setBackground(Frost.glass(c, -1, c.isFocused(), color, lit));
- [ ] `Sheet.java:629`  r.setOnFocusChangeListener((v, f) -> r.setBackground(f ? Frost.glass(r, px(13), true, Ui.FOCUS)…
- [ ] `Sheet.java:632`  if (r.isFocused() && r.getParent() != null) r.setBackground(Frost.glass(r, px(13), true, Ui.FOC…
- [ ] `Sheet.java:1153`  box.setBackground(Frost.glass(box, -1, false, Ui.CYAN));
- [ ] `Sheet.java:1154`  box.setOnFocusChangeListener((v, f) -> box.setBackground(Frost.glass(box, -1, f, Ui.CYAN)));
- [ ] `Sheet.java:1193`  search.setBackground(Frost.glass(search, -1, false, Ui.CYAN));
- [ ] `Sheet.java:1194`  search.setOnFocusChangeListener((v, f) -> search.setBackground(Frost.glass(search, -1, f, Ui.CY…
- [ ] `Sheet.java:1463`  final Runnable paint = () -> r.setBackground(Frost.glass(r, -1, r.isFocused(), color));
- [ ] `Sheet.java:1495`  final Runnable paint = () -> c.setBackground(Frost.glass(c, -1, c.isFocused() || current, c.isF…
- [ ] `Sheet.java:1519`  final Runnable paint = () -> b.setBackground(Frost.glass(b, -1, b.isFocused(), Ui.FOCUS));
- [ ] `Sheet.java:1617`  tile.setBackground(Frost.glass(tile, Ui.MODULE * d, tile.isFocused(), toggle ? color : Ui.FOCUS…
- [ ] `Sheet.java:1669`  final Runnable paint = () -> tile.setBackground(Frost.glass(tile, Ui.MODULE * d, tile.isFocused…
- [ ] `Today.java:913`  return Frost.glass(v, radiusPx, true, glow);
- [ ] `Today.java:2796`  card.setBackground(Frost.glass(card, Ui.MODULE * d, false, Ui.CYAN));
- [ ] `Today.java:2841`  h.setBackground(Frost.glass(h, -1, false, Ui.FOCUS));

### A11. Text smaller than 11 sp (0)

Raise to 11 sp (micro) and re-check the width it sits in (2.7, 3.2).


### A12. Selector moved by code (39)

Each must be a response to a press or the first selection of a new screen, never to data arriving (6.7).

- [ ] `HomeCover.java:96`  cover.requestFocus();
- [ ] `IptvActivity.java:449`  if (first != null) first.requestFocus();
- [ ] `IptvActivity.java:482`  if (first != null) first.requestFocus();
- [ ] `IptvActivity.java:1103`  if (menuFrom != null && menuFrom.isAttachedToWindow()) menuFrom.requestFocus();
- [ ] `IptvActivity.java:1133`  capsule.requestFocus();
- [ ] `IptvActivity.java:1507`  (here != null ? here : panel.getChildAt(1)).requestFocus();
- [ ] `IptvActivity.java:1518`  if (capsule != null) capsule.requestFocus();
- [ ] `IptvActivity.java:1526`  if (first != null) first.requestFocus();
- [ ] `IptvActivity.java:1752`  if (again != null) again.requestFocus();
- [ ] `IptvActivity.java:1961`  if (tabButtons[kind + 1] != null) tabButtons[kind + 1].requestFocus();
- [ ] `IptvActivity.java:1972`  if (tabButtons[tab] != null) tabButtons[tab].requestFocus();
- [ ] `IptvActivity.java:2047`  if (h != null) h.itemView.requestFocus();
- [ ] `IptvActivity.java:2396`  if (h == null || !h.itemView.requestFocus()) side.requestFocus();
- [ ] `IptvActivity.java:2499`  if (h != null) h.itemView.requestFocus();
- [ ] `IptvActivity.java:2505`  if (h != null) h.itemView.requestFocus();
- [ ] `IptvActivity.java:2548`  catButton[0].requestFocus();
- [ ] `IptvActivity.java:2577`  sortButton[0].requestFocus();
- [ ] `IptvActivity.java:2677`  filterButton.requestFocus();
- [ ] `IptvActivity.java:2749`  sortButton[0].requestFocus();
- [ ] `IptvActivity.java:2753`  if (to == null || !to.itemView.requestFocus()) list.requestFocus();
- [ ] `IptvActivity.java:3345`  if (firstHit != null) firstHit.requestFocus();
- [ ] `IptvActivity.java:4055`  if (again != null) again.requestFocus();
- [ ] `IptvActivity.java:4249`  if (again != null) again.requestFocus();
- [ ] `IptvActivity.java:4370`  if (again != null) again.requestFocus();
- [ ] `IptvPlayer.java:990`  if (focus != null) focus.requestFocus();
- [ ] `MainActivity.java:500`  btnResume.requestFocus();
- [ ] `MainActivity.java:1152`  rows.getChildAt(0).requestFocus();
- [ ] `MainActivity.java:1172`  if (!c.isFocused()) c.requestFocus();
- [ ] `MainActivity.java:1183`  vh.itemView.findViewById(R.id.card).requestFocus();
- [ ] `MainActivity.java:1194`  if (target != null) target.requestFocus();
- [ ] `MainActivity.java:1882`  if (rows.getChildCount() > 0) rows.getChildAt(0).requestFocus();
- [ ] `MainActivity.java:2006`  rows.getChildAt(0).requestFocus();
- [ ] `SearchOverlay.java:176`  box.requestFocus();
- [ ] `SearchOverlay.java:218`  results.getChildAt(i).requestFocus();
- [ ] `SearchOverlay.java:407`  if (again != null) again.requestFocus();
- [ ] `Sheet.java:1169`  box.requestFocus();
- [ ] `Sheet.java:1320`  keep.requestFocus();
- [ ] `Today.java:492`  items.get(Math.max(0, at)).requestFocus();
- [ ] `Today.java:2466`  next.requestFocus();

## Appendix B. Checklist for every screen

45 screens, 13 checks each. Open each as shown, only when the owner has asked for a check.


### Home screen
Open: Home key

- [ ] On arrival exactly one thing is selected, and it is the thing most people want next (6.1).
- [ ] Every control can be reached and left with the four directions alone (6.6).
- [ ] Left and Right stop at the edges of the screen's own content (6.2).
- [ ] Back goes exactly one step back, every time (6.3).
- [ ] Coming back to it, the selector is on what was opened and the list is where it was (6.5).
- [ ] With the longest real content, no text is cut, shortened, broken in a word, or on other text (2.7).
- [ ] Nothing is smaller than 11 sp (3.2).
- [ ] What is selected is white with dark words, or lifted if it is a picture; nothing else is tinted (2.1, 2.3).
- [ ] Loading, empty and failed are each written out in words, with the one action that helps (section 4).
- [ ] Nothing moves and the selector stays put when late content arrives (2.5, 6.7).
- [ ] It opens within its budget and moves without a hitch (8.1).
- [ ] Only tokens from section 3 are used: colours, sizes, radii, durations.
- [ ] The screen checker reports nothing real (section 12).

### Home screen, edit mode
Open: `--ez edit true`

- [ ] On arrival exactly one thing is selected, and it is the thing most people want next (6.1).
- [ ] Every control can be reached and left with the four directions alone (6.6).
- [ ] Left and Right stop at the edges of the screen's own content (6.2).
- [ ] Back goes exactly one step back, every time (6.3).
- [ ] Coming back to it, the selector is on what was opened and the list is where it was (6.5).
- [ ] With the longest real content, no text is cut, shortened, broken in a word, or on other text (2.7).
- [ ] Nothing is smaller than 11 sp (3.2).
- [ ] What is selected is white with dark words, or lifted if it is a picture; nothing else is tinted (2.1, 2.3).
- [ ] Loading, empty and failed are each written out in words, with the one action that helps (section 4).
- [ ] Nothing moves and the selector stays put when late content arrives (2.5, 6.7).
- [ ] It opens within its budget and moves without a hitch (8.1).
- [ ] Only tokens from section 3 are used: colours, sizes, radii, durations.
- [ ] The screen checker reports nothing real (section 12).

### Profile picker
Open: after sleep, or the profile picture

- [ ] On arrival exactly one thing is selected, and it is the thing most people want next (6.1).
- [ ] Every control can be reached and left with the four directions alone (6.6).
- [ ] Left and Right stop at the edges of the screen's own content (6.2).
- [ ] Back goes exactly one step back, every time (6.3).
- [ ] Coming back to it, the selector is on what was opened and the list is where it was (6.5).
- [ ] With the longest real content, no text is cut, shortened, broken in a word, or on other text (2.7).
- [ ] Nothing is smaller than 11 sp (3.2).
- [ ] What is selected is white with dark words, or lifted if it is a picture; nothing else is tinted (2.1, 2.3).
- [ ] Loading, empty and failed are each written out in words, with the one action that helps (section 4).
- [ ] Nothing moves and the selector stays put when late content arrives (2.5, 6.7).
- [ ] It opens within its budget and moves without a hitch (8.1).
- [ ] Only tokens from section 3 are used: colours, sizes, radii, durations.
- [ ] The screen checker reports nothing real (section 12).

### Control Center
Open: `--ez panel true`

- [ ] On arrival exactly one thing is selected, and it is the thing most people want next (6.1).
- [ ] Every control can be reached and left with the four directions alone (6.6).
- [ ] Left and Right stop at the edges of the screen's own content (6.2).
- [ ] Back goes exactly one step back, every time (6.3).
- [ ] Coming back to it, the selector is on what was opened and the list is where it was (6.5).
- [ ] With the longest real content, no text is cut, shortened, broken in a word, or on other text (2.7).
- [ ] Nothing is smaller than 11 sp (3.2).
- [ ] What is selected is white with dark words, or lifted if it is a picture; nothing else is tinted (2.1, 2.3).
- [ ] Loading, empty and failed are each written out in words, with the one action that helps (section 4).
- [ ] Nothing moves and the selector stays put when late content arrives (2.5, 6.7).
- [ ] It opens within its budget and moves without a hitch (8.1).
- [ ] Only tokens from section 3 are used: colours, sizes, radii, durations.
- [ ] The screen checker reports nothing real (section 12).

### More settings
Open: `--ez extras true`

- [ ] On arrival exactly one thing is selected, and it is the thing most people want next (6.1).
- [ ] Every control can be reached and left with the four directions alone (6.6).
- [ ] Left and Right stop at the edges of the screen's own content (6.2).
- [ ] Back goes exactly one step back, every time (6.3).
- [ ] Coming back to it, the selector is on what was opened and the list is where it was (6.5).
- [ ] With the longest real content, no text is cut, shortened, broken in a word, or on other text (2.7).
- [ ] Nothing is smaller than 11 sp (3.2).
- [ ] What is selected is white with dark words, or lifted if it is a picture; nothing else is tinted (2.1, 2.3).
- [ ] Loading, empty and failed are each written out in words, with the one action that helps (section 4).
- [ ] Nothing moves and the selector stays put when late content arrives (2.5, 6.7).
- [ ] It opens within its budget and moves without a hitch (8.1).
- [ ] Only tokens from section 3 are used: colours, sizes, radii, durations.
- [ ] The screen checker reports nothing real (section 12).

### Wallpaper page
Open: Control Center > Wallpaper

- [ ] On arrival exactly one thing is selected, and it is the thing most people want next (6.1).
- [ ] Every control can be reached and left with the four directions alone (6.6).
- [ ] Left and Right stop at the edges of the screen's own content (6.2).
- [ ] Back goes exactly one step back, every time (6.3).
- [ ] Coming back to it, the selector is on what was opened and the list is where it was (6.5).
- [ ] With the longest real content, no text is cut, shortened, broken in a word, or on other text (2.7).
- [ ] Nothing is smaller than 11 sp (3.2).
- [ ] What is selected is white with dark words, or lifted if it is a picture; nothing else is tinted (2.1, 2.3).
- [ ] Loading, empty and failed are each written out in words, with the one action that helps (section 4).
- [ ] Nothing moves and the selector stays put when late content arrives (2.5, 6.7).
- [ ] It opens within its budget and moves without a hitch (8.1).
- [ ] Only tokens from section 3 are used: colours, sizes, radii, durations.
- [ ] The screen checker reports nothing real (section 12).

### Sleep timer page
Open: hold OK on Sleep timer

- [ ] On arrival exactly one thing is selected, and it is the thing most people want next (6.1).
- [ ] Every control can be reached and left with the four directions alone (6.6).
- [ ] Left and Right stop at the edges of the screen's own content (6.2).
- [ ] Back goes exactly one step back, every time (6.3).
- [ ] Coming back to it, the selector is on what was opened and the list is where it was (6.5).
- [ ] With the longest real content, no text is cut, shortened, broken in a word, or on other text (2.7).
- [ ] Nothing is smaller than 11 sp (3.2).
- [ ] What is selected is white with dark words, or lifted if it is a picture; nothing else is tinted (2.1, 2.3).
- [ ] Loading, empty and failed are each written out in words, with the one action that helps (section 4).
- [ ] Nothing moves and the selector stays put when late content arrives (2.5, 6.7).
- [ ] It opens within its budget and moves without a hitch (8.1).
- [ ] Only tokens from section 3 are used: colours, sizes, radii, durations.
- [ ] The screen checker reports nothing real (section 12).

### Night dim page
Open: hold OK on the Night dim button

- [ ] On arrival exactly one thing is selected, and it is the thing most people want next (6.1).
- [ ] Every control can be reached and left with the four directions alone (6.6).
- [ ] Left and Right stop at the edges of the screen's own content (6.2).
- [ ] Back goes exactly one step back, every time (6.3).
- [ ] Coming back to it, the selector is on what was opened and the list is where it was (6.5).
- [ ] With the longest real content, no text is cut, shortened, broken in a word, or on other text (2.7).
- [ ] Nothing is smaller than 11 sp (3.2).
- [ ] What is selected is white with dark words, or lifted if it is a picture; nothing else is tinted (2.1, 2.3).
- [ ] Loading, empty and failed are each written out in words, with the one action that helps (section 4).
- [ ] Nothing moves and the selector stays put when late content arrives (2.5, 6.7).
- [ ] It opens within its budget and moves without a hitch (8.1).
- [ ] Only tokens from section 3 are used: colours, sizes, radii, durations.
- [ ] The screen checker reports nothing real (section 12).

### VPN page
Open: Control Center > VPN

- [ ] On arrival exactly one thing is selected, and it is the thing most people want next (6.1).
- [ ] Every control can be reached and left with the four directions alone (6.6).
- [ ] Left and Right stop at the edges of the screen's own content (6.2).
- [ ] Back goes exactly one step back, every time (6.3).
- [ ] Coming back to it, the selector is on what was opened and the list is where it was (6.5).
- [ ] With the longest real content, no text is cut, shortened, broken in a word, or on other text (2.7).
- [ ] Nothing is smaller than 11 sp (3.2).
- [ ] What is selected is white with dark words, or lifted if it is a picture; nothing else is tinted (2.1, 2.3).
- [ ] Loading, empty and failed are each written out in words, with the one action that helps (section 4).
- [ ] Nothing moves and the selector stays put when late content arrives (2.5, 6.7).
- [ ] It opens within its budget and moves without a hitch (8.1).
- [ ] Only tokens from section 3 are used: colours, sizes, radii, durations.
- [ ] The screen checker reports nothing real (section 12).

### App menu
Open: `--ez appmenu true`

- [ ] On arrival exactly one thing is selected, and it is the thing most people want next (6.1).
- [ ] Every control can be reached and left with the four directions alone (6.6).
- [ ] Left and Right stop at the edges of the screen's own content (6.2).
- [ ] Back goes exactly one step back, every time (6.3).
- [ ] Coming back to it, the selector is on what was opened and the list is where it was (6.5).
- [ ] With the longest real content, no text is cut, shortened, broken in a word, or on other text (2.7).
- [ ] Nothing is smaller than 11 sp (3.2).
- [ ] What is selected is white with dark words, or lifted if it is a picture; nothing else is tinted (2.1, 2.3).
- [ ] Loading, empty and failed are each written out in words, with the one action that helps (section 4).
- [ ] Nothing moves and the selector stays put when late content arrives (2.5, 6.7).
- [ ] It opens within its budget and moves without a hitch (8.1).
- [ ] Only tokens from section 3 are used: colours, sizes, radii, durations.
- [ ] The screen checker reports nothing real (section 12).

### Watch Next
Open: `--ez today true`

- [ ] On arrival exactly one thing is selected, and it is the thing most people want next (6.1).
- [ ] Every control can be reached and left with the four directions alone (6.6).
- [ ] Left and Right stop at the edges of the screen's own content (6.2).
- [ ] Back goes exactly one step back, every time (6.3).
- [ ] Coming back to it, the selector is on what was opened and the list is where it was (6.5).
- [ ] With the longest real content, no text is cut, shortened, broken in a word, or on other text (2.7).
- [ ] Nothing is smaller than 11 sp (3.2).
- [ ] What is selected is white with dark words, or lifted if it is a picture; nothing else is tinted (2.1, 2.3).
- [ ] Loading, empty and failed are each written out in words, with the one action that helps (section 4).
- [ ] Nothing moves and the selector stays put when late content arrives (2.5, 6.7).
- [ ] It opens within its budget and moves without a hitch (8.1).
- [ ] Only tokens from section 3 are used: colours, sizes, radii, durations.
- [ ] The screen checker reports nothing real (section 12).

### Watch Next title page
Open: `--ez title true`

- [ ] On arrival exactly one thing is selected, and it is the thing most people want next (6.1).
- [ ] Every control can be reached and left with the four directions alone (6.6).
- [ ] Left and Right stop at the edges of the screen's own content (6.2).
- [ ] Back goes exactly one step back, every time (6.3).
- [ ] Coming back to it, the selector is on what was opened and the list is where it was (6.5).
- [ ] With the longest real content, no text is cut, shortened, broken in a word, or on other text (2.7).
- [ ] Nothing is smaller than 11 sp (3.2).
- [ ] What is selected is white with dark words, or lifted if it is a picture; nothing else is tinted (2.1, 2.3).
- [ ] Loading, empty and failed are each written out in words, with the one action that helps (section 4).
- [ ] Nothing moves and the selector stays put when late content arrives (2.5, 6.7).
- [ ] It opens within its budget and moves without a hitch (8.1).
- [ ] Only tokens from section 3 are used: colours, sizes, radii, durations.
- [ ] The screen checker reports nothing real (section 12).

### Person page
Open: `--ez person true`

- [ ] On arrival exactly one thing is selected, and it is the thing most people want next (6.1).
- [ ] Every control can be reached and left with the four directions alone (6.6).
- [ ] Left and Right stop at the edges of the screen's own content (6.2).
- [ ] Back goes exactly one step back, every time (6.3).
- [ ] Coming back to it, the selector is on what was opened and the list is where it was (6.5).
- [ ] With the longest real content, no text is cut, shortened, broken in a word, or on other text (2.7).
- [ ] Nothing is smaller than 11 sp (3.2).
- [ ] What is selected is white with dark words, or lifted if it is a picture; nothing else is tinted (2.1, 2.3).
- [ ] Loading, empty and failed are each written out in words, with the one action that helps (section 4).
- [ ] Nothing moves and the selector stays put when late content arrives (2.5, 6.7).
- [ ] It opens within its budget and moves without a hitch (8.1).
- [ ] Only tokens from section 3 are used: colours, sizes, radii, durations.
- [ ] The screen checker reports nothing real (section 12).

### Own list (watchlist)
Open: search pane > a watchlist title > Back

- [ ] On arrival exactly one thing is selected, and it is the thing most people want next (6.1).
- [ ] Every control can be reached and left with the four directions alone (6.6).
- [ ] Left and Right stop at the edges of the screen's own content (6.2).
- [ ] Back goes exactly one step back, every time (6.3).
- [ ] Coming back to it, the selector is on what was opened and the list is where it was (6.5).
- [ ] With the longest real content, no text is cut, shortened, broken in a word, or on other text (2.7).
- [ ] Nothing is smaller than 11 sp (3.2).
- [ ] What is selected is white with dark words, or lifted if it is a picture; nothing else is tinted (2.1, 2.3).
- [ ] Loading, empty and failed are each written out in words, with the one action that helps (section 4).
- [ ] Nothing moves and the selector stays put when late content arrives (2.5, 6.7).
- [ ] It opens within its budget and moves without a hitch (8.1).
- [ ] Only tokens from section 3 are used: colours, sizes, radii, durations.
- [ ] The screen checker reports nothing real (section 12).

### Taste profile
Open: `--ei own -7`

- [ ] On arrival exactly one thing is selected, and it is the thing most people want next (6.1).
- [ ] Every control can be reached and left with the four directions alone (6.6).
- [ ] Left and Right stop at the edges of the screen's own content (6.2).
- [ ] Back goes exactly one step back, every time (6.3).
- [ ] Coming back to it, the selector is on what was opened and the list is where it was (6.5).
- [ ] With the longest real content, no text is cut, shortened, broken in a word, or on other text (2.7).
- [ ] Nothing is smaller than 11 sp (3.2).
- [ ] What is selected is white with dark words, or lifted if it is a picture; nothing else is tinted (2.1, 2.3).
- [ ] Loading, empty and failed are each written out in words, with the one action that helps (section 4).
- [ ] Nothing moves and the selector stays put when late content arrives (2.5, 6.7).
- [ ] It opens within its budget and moves without a hitch (8.1).
- [ ] Only tokens from section 3 are used: colours, sizes, radii, durations.
- [ ] The screen checker reports nothing real (section 12).

### Year in review
Open: `--ei own -8`

- [ ] On arrival exactly one thing is selected, and it is the thing most people want next (6.1).
- [ ] Every control can be reached and left with the four directions alone (6.6).
- [ ] Left and Right stop at the edges of the screen's own content (6.2).
- [ ] Back goes exactly one step back, every time (6.3).
- [ ] Coming back to it, the selector is on what was opened and the list is where it was (6.5).
- [ ] With the longest real content, no text is cut, shortened, broken in a word, or on other text (2.7).
- [ ] Nothing is smaller than 11 sp (3.2).
- [ ] What is selected is white with dark words, or lifted if it is a picture; nothing else is tinted (2.1, 2.3).
- [ ] Loading, empty and failed are each written out in words, with the one action that helps (section 4).
- [ ] Nothing moves and the selector stays put when late content arrives (2.5, 6.7).
- [ ] It opens within its budget and moves without a hitch (8.1).
- [ ] Only tokens from section 3 are used: colours, sizes, radii, durations.
- [ ] The screen checker reports nothing real (section 12).

### Share watchlist
Open: `--ei own -9`

- [ ] On arrival exactly one thing is selected, and it is the thing most people want next (6.1).
- [ ] Every control can be reached and left with the four directions alone (6.6).
- [ ] Left and Right stop at the edges of the screen's own content (6.2).
- [ ] Back goes exactly one step back, every time (6.3).
- [ ] Coming back to it, the selector is on what was opened and the list is where it was (6.5).
- [ ] With the longest real content, no text is cut, shortened, broken in a word, or on other text (2.7).
- [ ] Nothing is smaller than 11 sp (3.2).
- [ ] What is selected is white with dark words, or lifted if it is a picture; nothing else is tinted (2.1, 2.3).
- [ ] Loading, empty and failed are each written out in words, with the one action that helps (section 4).
- [ ] Nothing moves and the selector stays put when late content arrives (2.5, 6.7).
- [ ] It opens within its budget and moves without a hitch (8.1).
- [ ] Only tokens from section 3 are used: colours, sizes, radii, durations.
- [ ] The screen checker reports nothing real (section 12).

### Daily Brief
Open: `--ez news true`

- [ ] On arrival exactly one thing is selected, and it is the thing most people want next (6.1).
- [ ] Every control can be reached and left with the four directions alone (6.6).
- [ ] Left and Right stop at the edges of the screen's own content (6.2).
- [ ] Back goes exactly one step back, every time (6.3).
- [ ] Coming back to it, the selector is on what was opened and the list is where it was (6.5).
- [ ] With the longest real content, no text is cut, shortened, broken in a word, or on other text (2.7).
- [ ] Nothing is smaller than 11 sp (3.2).
- [ ] What is selected is white with dark words, or lifted if it is a picture; nothing else is tinted (2.1, 2.3).
- [ ] Loading, empty and failed are each written out in words, with the one action that helps (section 4).
- [ ] Nothing moves and the selector stays put when late content arrives (2.5, 6.7).
- [ ] It opens within its budget and moves without a hitch (8.1).
- [ ] Only tokens from section 3 are used: colours, sizes, radii, durations.
- [ ] The screen checker reports nothing real (section 12).

### Search pane
Open: `--es search "words"`

- [ ] On arrival exactly one thing is selected, and it is the thing most people want next (6.1).
- [ ] Every control can be reached and left with the four directions alone (6.6).
- [ ] Left and Right stop at the edges of the screen's own content (6.2).
- [ ] Back goes exactly one step back, every time (6.3).
- [ ] Coming back to it, the selector is on what was opened and the list is where it was (6.5).
- [ ] With the longest real content, no text is cut, shortened, broken in a word, or on other text (2.7).
- [ ] Nothing is smaller than 11 sp (3.2).
- [ ] What is selected is white with dark words, or lifted if it is a picture; nothing else is tinted (2.1, 2.3).
- [ ] Loading, empty and failed are each written out in words, with the one action that helps (section 4).
- [ ] Nothing moves and the selector stays put when late content arrives (2.5, 6.7).
- [ ] It opens within its budget and moves without a hitch (8.1).
- [ ] Only tokens from section 3 are used: colours, sizes, radii, durations.
- [ ] The screen checker reports nothing real (section 12).

### Search pane, Watch Next only
Open: `--es searchnext "words"`

- [ ] On arrival exactly one thing is selected, and it is the thing most people want next (6.1).
- [ ] Every control can be reached and left with the four directions alone (6.6).
- [ ] Left and Right stop at the edges of the screen's own content (6.2).
- [ ] Back goes exactly one step back, every time (6.3).
- [ ] Coming back to it, the selector is on what was opened and the list is where it was (6.5).
- [ ] With the longest real content, no text is cut, shortened, broken in a word, or on other text (2.7).
- [ ] Nothing is smaller than 11 sp (3.2).
- [ ] What is selected is white with dark words, or lifted if it is a picture; nothing else is tinted (2.1, 2.3).
- [ ] Loading, empty and failed are each written out in words, with the one action that helps (section 4).
- [ ] Nothing moves and the selector stays put when late content arrives (2.5, 6.7).
- [ ] It opens within its budget and moves without a hitch (8.1).
- [ ] Only tokens from section 3 are used: colours, sizes, radii, durations.
- [ ] The screen checker reports nothing real (section 12).

### IPTV welcome
Open: first open after install

- [ ] On arrival exactly one thing is selected, and it is the thing most people want next (6.1).
- [ ] Every control can be reached and left with the four directions alone (6.6).
- [ ] Left and Right stop at the edges of the screen's own content (6.2).
- [ ] Back goes exactly one step back, every time (6.3).
- [ ] Coming back to it, the selector is on what was opened and the list is where it was (6.5).
- [ ] With the longest real content, no text is cut, shortened, broken in a word, or on other text (2.7).
- [ ] Nothing is smaller than 11 sp (3.2).
- [ ] What is selected is white with dark words, or lifted if it is a picture; nothing else is tinted (2.1, 2.3).
- [ ] Loading, empty and failed are each written out in words, with the one action that helps (section 4).
- [ ] Nothing moves and the selector stays put when late content arrives (2.5, 6.7).
- [ ] It opens within its budget and moves without a hitch (8.1).
- [ ] Only tokens from section 3 are used: colours, sizes, radii, durations.
- [ ] The screen checker reports nothing real (section 12).

### IPTV sign-in
Open: only with no account (never sign out to see it)

- [ ] On arrival exactly one thing is selected, and it is the thing most people want next (6.1).
- [ ] Every control can be reached and left with the four directions alone (6.6).
- [ ] Left and Right stop at the edges of the screen's own content (6.2).
- [ ] Back goes exactly one step back, every time (6.3).
- [ ] Coming back to it, the selector is on what was opened and the list is where it was (6.5).
- [ ] With the longest real content, no text is cut, shortened, broken in a word, or on other text (2.7).
- [ ] Nothing is smaller than 11 sp (3.2).
- [ ] What is selected is white with dark words, or lifted if it is a picture; nothing else is tinted (2.1, 2.3).
- [ ] Loading, empty and failed are each written out in words, with the one action that helps (section 4).
- [ ] Nothing moves and the selector stays put when late content arrives (2.5, 6.7).
- [ ] It opens within its budget and moves without a hitch (8.1).
- [ ] Only tokens from section 3 are used: colours, sizes, radii, durations.
- [ ] The screen checker reports nothing real (section 12).

### IPTV Home
Open: open IPTV

- [ ] On arrival exactly one thing is selected, and it is the thing most people want next (6.1).
- [ ] Every control can be reached and left with the four directions alone (6.6).
- [ ] Left and Right stop at the edges of the screen's own content (6.2).
- [ ] Back goes exactly one step back, every time (6.3).
- [ ] Coming back to it, the selector is on what was opened and the list is where it was (6.5).
- [ ] With the longest real content, no text is cut, shortened, broken in a word, or on other text (2.7).
- [ ] Nothing is smaller than 11 sp (3.2).
- [ ] What is selected is white with dark words, or lifted if it is a picture; nothing else is tinted (2.1, 2.3).
- [ ] Loading, empty and failed are each written out in words, with the one action that helps (section 4).
- [ ] Nothing moves and the selector stays put when late content arrives (2.5, 6.7).
- [ ] It opens within its budget and moves without a hitch (8.1).
- [ ] Only tokens from section 3 are used: colours, sizes, radii, durations.
- [ ] The screen checker reports nothing real (section 12).

### IPTV Live TV
Open: `--ei section 0`

- [ ] On arrival exactly one thing is selected, and it is the thing most people want next (6.1).
- [ ] Every control can be reached and left with the four directions alone (6.6).
- [ ] Left and Right stop at the edges of the screen's own content (6.2).
- [ ] Back goes exactly one step back, every time (6.3).
- [ ] Coming back to it, the selector is on what was opened and the list is where it was (6.5).
- [ ] With the longest real content, no text is cut, shortened, broken in a word, or on other text (2.7).
- [ ] Nothing is smaller than 11 sp (3.2).
- [ ] What is selected is white with dark words, or lifted if it is a picture; nothing else is tinted (2.1, 2.3).
- [ ] Loading, empty and failed are each written out in words, with the one action that helps (section 4).
- [ ] Nothing moves and the selector stays put when late content arrives (2.5, 6.7).
- [ ] It opens within its budget and moves without a hitch (8.1).
- [ ] Only tokens from section 3 are used: colours, sizes, radii, durations.
- [ ] The screen checker reports nothing real (section 12).

### IPTV Movies
Open: `--ei section 1`

- [ ] On arrival exactly one thing is selected, and it is the thing most people want next (6.1).
- [ ] Every control can be reached and left with the four directions alone (6.6).
- [ ] Left and Right stop at the edges of the screen's own content (6.2).
- [ ] Back goes exactly one step back, every time (6.3).
- [ ] Coming back to it, the selector is on what was opened and the list is where it was (6.5).
- [ ] With the longest real content, no text is cut, shortened, broken in a word, or on other text (2.7).
- [ ] Nothing is smaller than 11 sp (3.2).
- [ ] What is selected is white with dark words, or lifted if it is a picture; nothing else is tinted (2.1, 2.3).
- [ ] Loading, empty and failed are each written out in words, with the one action that helps (section 4).
- [ ] Nothing moves and the selector stays put when late content arrives (2.5, 6.7).
- [ ] It opens within its budget and moves without a hitch (8.1).
- [ ] Only tokens from section 3 are used: colours, sizes, radii, durations.
- [ ] The screen checker reports nothing real (section 12).

### IPTV Series
Open: `--ei section 2`

- [ ] On arrival exactly one thing is selected, and it is the thing most people want next (6.1).
- [ ] Every control can be reached and left with the four directions alone (6.6).
- [ ] Left and Right stop at the edges of the screen's own content (6.2).
- [ ] Back goes exactly one step back, every time (6.3).
- [ ] Coming back to it, the selector is on what was opened and the list is where it was (6.5).
- [ ] With the longest real content, no text is cut, shortened, broken in a word, or on other text (2.7).
- [ ] Nothing is smaller than 11 sp (3.2).
- [ ] What is selected is white with dark words, or lifted if it is a picture; nothing else is tinted (2.1, 2.3).
- [ ] Loading, empty and failed are each written out in words, with the one action that helps (section 4).
- [ ] Nothing moves and the selector stays put when late content arrives (2.5, 6.7).
- [ ] It opens within its budget and moves without a hitch (8.1).
- [ ] Only tokens from section 3 are used: colours, sizes, radii, durations.
- [ ] The screen checker reports nothing real (section 12).

### IPTV see-all shelf
Open: Home > See all on a list row

- [ ] On arrival exactly one thing is selected, and it is the thing most people want next (6.1).
- [ ] Every control can be reached and left with the four directions alone (6.6).
- [ ] Left and Right stop at the edges of the screen's own content (6.2).
- [ ] Back goes exactly one step back, every time (6.3).
- [ ] Coming back to it, the selector is on what was opened and the list is where it was (6.5).
- [ ] With the longest real content, no text is cut, shortened, broken in a word, or on other text (2.7).
- [ ] Nothing is smaller than 11 sp (3.2).
- [ ] What is selected is white with dark words, or lifted if it is a picture; nothing else is tinted (2.1, 2.3).
- [ ] Loading, empty and failed are each written out in words, with the one action that helps (section 4).
- [ ] Nothing moves and the selector stays put when late content arrives (2.5, 6.7).
- [ ] It opens within its budget and moves without a hitch (8.1).
- [ ] Only tokens from section 3 are used: colours, sizes, radii, durations.
- [ ] The screen checker reports nothing real (section 12).

### IPTV search tab
Open: `--es find "words"`

- [ ] On arrival exactly one thing is selected, and it is the thing most people want next (6.1).
- [ ] Every control can be reached and left with the four directions alone (6.6).
- [ ] Left and Right stop at the edges of the screen's own content (6.2).
- [ ] Back goes exactly one step back, every time (6.3).
- [ ] Coming back to it, the selector is on what was opened and the list is where it was (6.5).
- [ ] With the longest real content, no text is cut, shortened, broken in a word, or on other text (2.7).
- [ ] Nothing is smaller than 11 sp (3.2).
- [ ] What is selected is white with dark words, or lifted if it is a picture; nothing else is tinted (2.1, 2.3).
- [ ] Loading, empty and failed are each written out in words, with the one action that helps (section 4).
- [ ] Nothing moves and the selector stays put when late content arrives (2.5, 6.7).
- [ ] It opens within its budget and moves without a hitch (8.1).
- [ ] Only tokens from section 3 are used: colours, sizes, radii, durations.
- [ ] The screen checker reports nothing real (section 12).

### IPTV Settings
Open: `--ei section 4`

- [ ] On arrival exactly one thing is selected, and it is the thing most people want next (6.1).
- [ ] Every control can be reached and left with the four directions alone (6.6).
- [ ] Left and Right stop at the edges of the screen's own content (6.2).
- [ ] Back goes exactly one step back, every time (6.3).
- [ ] Coming back to it, the selector is on what was opened and the list is where it was (6.5).
- [ ] With the longest real content, no text is cut, shortened, broken in a word, or on other text (2.7).
- [ ] Nothing is smaller than 11 sp (3.2).
- [ ] What is selected is white with dark words, or lifted if it is a picture; nothing else is tinted (2.1, 2.3).
- [ ] Loading, empty and failed are each written out in words, with the one action that helps (section 4).
- [ ] Nothing moves and the selector stays put when late content arrives (2.5, 6.7).
- [ ] It opens within its budget and moves without a hitch (8.1).
- [ ] Only tokens from section 3 are used: colours, sizes, radii, durations.
- [ ] The screen checker reports nothing real (section 12).

### IPTV Languages
Open: Settings > Languages

- [ ] On arrival exactly one thing is selected, and it is the thing most people want next (6.1).
- [ ] Every control can be reached and left with the four directions alone (6.6).
- [ ] Left and Right stop at the edges of the screen's own content (6.2).
- [ ] Back goes exactly one step back, every time (6.3).
- [ ] Coming back to it, the selector is on what was opened and the list is where it was (6.5).
- [ ] With the longest real content, no text is cut, shortened, broken in a word, or on other text (2.7).
- [ ] Nothing is smaller than 11 sp (3.2).
- [ ] What is selected is white with dark words, or lifted if it is a picture; nothing else is tinted (2.1, 2.3).
- [ ] Loading, empty and failed are each written out in words, with the one action that helps (section 4).
- [ ] Nothing moves and the selector stays put when late content arrives (2.5, 6.7).
- [ ] It opens within its budget and moves without a hitch (8.1).
- [ ] Only tokens from section 3 are used: colours, sizes, radii, durations.
- [ ] The screen checker reports nothing real (section 12).

### IPTV Hide categories: libraries
Open: Settings > Hide categories

- [ ] On arrival exactly one thing is selected, and it is the thing most people want next (6.1).
- [ ] Every control can be reached and left with the four directions alone (6.6).
- [ ] Left and Right stop at the edges of the screen's own content (6.2).
- [ ] Back goes exactly one step back, every time (6.3).
- [ ] Coming back to it, the selector is on what was opened and the list is where it was (6.5).
- [ ] With the longest real content, no text is cut, shortened, broken in a word, or on other text (2.7).
- [ ] Nothing is smaller than 11 sp (3.2).
- [ ] What is selected is white with dark words, or lifted if it is a picture; nothing else is tinted (2.1, 2.3).
- [ ] Loading, empty and failed are each written out in words, with the one action that helps (section 4).
- [ ] Nothing moves and the selector stays put when late content arrives (2.5, 6.7).
- [ ] It opens within its budget and moves without a hitch (8.1).
- [ ] Only tokens from section 3 are used: colours, sizes, radii, durations.
- [ ] The screen checker reports nothing real (section 12).

### IPTV Hide categories: groups
Open: … > a library

- [ ] On arrival exactly one thing is selected, and it is the thing most people want next (6.1).
- [ ] Every control can be reached and left with the four directions alone (6.6).
- [ ] Left and Right stop at the edges of the screen's own content (6.2).
- [ ] Back goes exactly one step back, every time (6.3).
- [ ] Coming back to it, the selector is on what was opened and the list is where it was (6.5).
- [ ] With the longest real content, no text is cut, shortened, broken in a word, or on other text (2.7).
- [ ] Nothing is smaller than 11 sp (3.2).
- [ ] What is selected is white with dark words, or lifted if it is a picture; nothing else is tinted (2.1, 2.3).
- [ ] Loading, empty and failed are each written out in words, with the one action that helps (section 4).
- [ ] Nothing moves and the selector stays put when late content arrives (2.5, 6.7).
- [ ] It opens within its budget and moves without a hitch (8.1).
- [ ] Only tokens from section 3 are used: colours, sizes, radii, durations.
- [ ] The screen checker reports nothing real (section 12).

### IPTV Hide categories: inside a group
Open: … > a group

- [ ] On arrival exactly one thing is selected, and it is the thing most people want next (6.1).
- [ ] Every control can be reached and left with the four directions alone (6.6).
- [ ] Left and Right stop at the edges of the screen's own content (6.2).
- [ ] Back goes exactly one step back, every time (6.3).
- [ ] Coming back to it, the selector is on what was opened and the list is where it was (6.5).
- [ ] With the longest real content, no text is cut, shortened, broken in a word, or on other text (2.7).
- [ ] Nothing is smaller than 11 sp (3.2).
- [ ] What is selected is white with dark words, or lifted if it is a picture; nothing else is tinted (2.1, 2.3).
- [ ] Loading, empty and failed are each written out in words, with the one action that helps (section 4).
- [ ] Nothing moves and the selector stays put when late content arrives (2.5, 6.7).
- [ ] It opens within its budget and moves without a hitch (8.1).
- [ ] Only tokens from section 3 are used: colours, sizes, radii, durations.
- [ ] The screen checker reports nothing real (section 12).

### IPTV film page
Open: `--es item 1:<id>`

- [ ] On arrival exactly one thing is selected, and it is the thing most people want next (6.1).
- [ ] Every control can be reached and left with the four directions alone (6.6).
- [ ] Left and Right stop at the edges of the screen's own content (6.2).
- [ ] Back goes exactly one step back, every time (6.3).
- [ ] Coming back to it, the selector is on what was opened and the list is where it was (6.5).
- [ ] With the longest real content, no text is cut, shortened, broken in a word, or on other text (2.7).
- [ ] Nothing is smaller than 11 sp (3.2).
- [ ] What is selected is white with dark words, or lifted if it is a picture; nothing else is tinted (2.1, 2.3).
- [ ] Loading, empty and failed are each written out in words, with the one action that helps (section 4).
- [ ] Nothing moves and the selector stays put when late content arrives (2.5, 6.7).
- [ ] It opens within its budget and moves without a hitch (8.1).
- [ ] Only tokens from section 3 are used: colours, sizes, radii, durations.
- [ ] The screen checker reports nothing real (section 12).

### IPTV series page
Open: `--es item 2:<id>`

- [ ] On arrival exactly one thing is selected, and it is the thing most people want next (6.1).
- [ ] Every control can be reached and left with the four directions alone (6.6).
- [ ] Left and Right stop at the edges of the screen's own content (6.2).
- [ ] Back goes exactly one step back, every time (6.3).
- [ ] Coming back to it, the selector is on what was opened and the list is where it was (6.5).
- [ ] With the longest real content, no text is cut, shortened, broken in a word, or on other text (2.7).
- [ ] Nothing is smaller than 11 sp (3.2).
- [ ] What is selected is white with dark words, or lifted if it is a picture; nothing else is tinted (2.1, 2.3).
- [ ] Loading, empty and failed are each written out in words, with the one action that helps (section 4).
- [ ] Nothing moves and the selector stays put when late content arrives (2.5, 6.7).
- [ ] It opens within its budget and moves without a hitch (8.1).
- [ ] Only tokens from section 3 are used: colours, sizes, radii, durations.
- [ ] The screen checker reports nothing real (section 12).

### IPTV Sort menu
Open: `--es menu sort`

- [ ] On arrival exactly one thing is selected, and it is the thing most people want next (6.1).
- [ ] Every control can be reached and left with the four directions alone (6.6).
- [ ] Left and Right stop at the edges of the screen's own content (6.2).
- [ ] Back goes exactly one step back, every time (6.3).
- [ ] Coming back to it, the selector is on what was opened and the list is where it was (6.5).
- [ ] With the longest real content, no text is cut, shortened, broken in a word, or on other text (2.7).
- [ ] Nothing is smaller than 11 sp (3.2).
- [ ] What is selected is white with dark words, or lifted if it is a picture; nothing else is tinted (2.1, 2.3).
- [ ] Loading, empty and failed are each written out in words, with the one action that helps (section 4).
- [ ] Nothing moves and the selector stays put when late content arrives (2.5, 6.7).
- [ ] It opens within its budget and moves without a hitch (8.1).
- [ ] Only tokens from section 3 are used: colours, sizes, radii, durations.
- [ ] The screen checker reports nothing real (section 12).

### IPTV Filter menu and its choices
Open: `--es menu filter`, `--ei pick N`

- [ ] On arrival exactly one thing is selected, and it is the thing most people want next (6.1).
- [ ] Every control can be reached and left with the four directions alone (6.6).
- [ ] Left and Right stop at the edges of the screen's own content (6.2).
- [ ] Back goes exactly one step back, every time (6.3).
- [ ] Coming back to it, the selector is on what was opened and the list is where it was (6.5).
- [ ] With the longest real content, no text is cut, shortened, broken in a word, or on other text (2.7).
- [ ] Nothing is smaller than 11 sp (3.2).
- [ ] What is selected is white with dark words, or lifted if it is a picture; nothing else is tinted (2.1, 2.3).
- [ ] Loading, empty and failed are each written out in words, with the one action that helps (section 4).
- [ ] Nothing moves and the selector stays put when late content arrives (2.5, 6.7).
- [ ] It opens within its budget and moves without a hitch (8.1).
- [ ] Only tokens from section 3 are used: colours, sizes, radii, durations.
- [ ] The screen checker reports nothing real (section 12).

### IPTV Category menu (Live TV)
Open: `--es menu category`

- [ ] On arrival exactly one thing is selected, and it is the thing most people want next (6.1).
- [ ] Every control can be reached and left with the four directions alone (6.6).
- [ ] Left and Right stop at the edges of the screen's own content (6.2).
- [ ] Back goes exactly one step back, every time (6.3).
- [ ] Coming back to it, the selector is on what was opened and the list is where it was (6.5).
- [ ] With the longest real content, no text is cut, shortened, broken in a word, or on other text (2.7).
- [ ] Nothing is smaller than 11 sp (3.2).
- [ ] What is selected is white with dark words, or lifted if it is a picture; nothing else is tinted (2.1, 2.3).
- [ ] Loading, empty and failed are each written out in words, with the one action that helps (section 4).
- [ ] Nothing moves and the selector stays put when late content arrives (2.5, 6.7).
- [ ] It opens within its budget and moves without a hitch (8.1).
- [ ] Only tokens from section 3 are used: colours, sizes, radii, durations.
- [ ] The screen checker reports nothing real (section 12).

### IPTV Version menu
Open: `--es menu version`

- [ ] On arrival exactly one thing is selected, and it is the thing most people want next (6.1).
- [ ] Every control can be reached and left with the four directions alone (6.6).
- [ ] Left and Right stop at the edges of the screen's own content (6.2).
- [ ] Back goes exactly one step back, every time (6.3).
- [ ] Coming back to it, the selector is on what was opened and the list is where it was (6.5).
- [ ] With the longest real content, no text is cut, shortened, broken in a word, or on other text (2.7).
- [ ] Nothing is smaller than 11 sp (3.2).
- [ ] What is selected is white with dark words, or lifted if it is a picture; nothing else is tinted (2.1, 2.3).
- [ ] Loading, empty and failed are each written out in words, with the one action that helps (section 4).
- [ ] Nothing moves and the selector stays put when late content arrives (2.5, 6.7).
- [ ] It opens within its budget and moves without a hitch (8.1).
- [ ] Only tokens from section 3 are used: colours, sizes, radii, durations.
- [ ] The screen checker reports nothing real (section 12).

### Player
Open: Play on a title page

- [ ] On arrival exactly one thing is selected, and it is the thing most people want next (6.1).
- [ ] Every control can be reached and left with the four directions alone (6.6).
- [ ] Left and Right stop at the edges of the screen's own content (6.2).
- [ ] Back goes exactly one step back, every time (6.3).
- [ ] Coming back to it, the selector is on what was opened and the list is where it was (6.5).
- [ ] With the longest real content, no text is cut, shortened, broken in a word, or on other text (2.7).
- [ ] Nothing is smaller than 11 sp (3.2).
- [ ] What is selected is white with dark words, or lifted if it is a picture; nothing else is tinted (2.1, 2.3).
- [ ] Loading, empty and failed are each written out in words, with the one action that helps (section 4).
- [ ] Nothing moves and the selector stays put when late content arrives (2.5, 6.7).
- [ ] It opens within its budget and moves without a hitch (8.1).
- [ ] Only tokens from section 3 are used: colours, sizes, radii, durations.
- [ ] The screen checker reports nothing real (section 12).

### Player options
Open: Down in the player

- [ ] On arrival exactly one thing is selected, and it is the thing most people want next (6.1).
- [ ] Every control can be reached and left with the four directions alone (6.6).
- [ ] Left and Right stop at the edges of the screen's own content (6.2).
- [ ] Back goes exactly one step back, every time (6.3).
- [ ] Coming back to it, the selector is on what was opened and the list is where it was (6.5).
- [ ] With the longest real content, no text is cut, shortened, broken in a word, or on other text (2.7).
- [ ] Nothing is smaller than 11 sp (3.2).
- [ ] What is selected is white with dark words, or lifted if it is a picture; nothing else is tinted (2.1, 2.3).
- [ ] Loading, empty and failed are each written out in words, with the one action that helps (section 4).
- [ ] Nothing moves and the selector stays put when late content arrives (2.5, 6.7).
- [ ] It opens within its budget and moves without a hitch (8.1).
- [ ] Only tokens from section 3 are used: colours, sizes, radii, durations.
- [ ] The screen checker reports nothing real (section 12).

### Player channel list
Open: Left in the player on a channel

- [ ] On arrival exactly one thing is selected, and it is the thing most people want next (6.1).
- [ ] Every control can be reached and left with the four directions alone (6.6).
- [ ] Left and Right stop at the edges of the screen's own content (6.2).
- [ ] Back goes exactly one step back, every time (6.3).
- [ ] Coming back to it, the selector is on what was opened and the list is where it was (6.5).
- [ ] With the longest real content, no text is cut, shortened, broken in a word, or on other text (2.7).
- [ ] Nothing is smaller than 11 sp (3.2).
- [ ] What is selected is white with dark words, or lifted if it is a picture; nothing else is tinted (2.1, 2.3).
- [ ] Loading, empty and failed are each written out in words, with the one action that helps (section 4).
- [ ] Nothing moves and the selector stays put when late content arrives (2.5, 6.7).
- [ ] It opens within its budget and moves without a hitch (8.1).
- [ ] Only tokens from section 3 are used: colours, sizes, radii, durations.
- [ ] The screen checker reports nothing real (section 12).

### Next-episode card
Open: the last minute of an episode

- [ ] On arrival exactly one thing is selected, and it is the thing most people want next (6.1).
- [ ] Every control can be reached and left with the four directions alone (6.6).
- [ ] Left and Right stop at the edges of the screen's own content (6.2).
- [ ] Back goes exactly one step back, every time (6.3).
- [ ] Coming back to it, the selector is on what was opened and the list is where it was (6.5).
- [ ] With the longest real content, no text is cut, shortened, broken in a word, or on other text (2.7).
- [ ] Nothing is smaller than 11 sp (3.2).
- [ ] What is selected is white with dark words, or lifted if it is a picture; nothing else is tinted (2.1, 2.3).
- [ ] Loading, empty and failed are each written out in words, with the one action that helps (section 4).
- [ ] Nothing moves and the selector stays put when late content arrives (2.5, 6.7).
- [ ] It opens within its budget and moves without a hitch (8.1).
- [ ] Only tokens from section 3 are used: colours, sizes, radii, durations.
- [ ] The screen checker reports nothing real (section 12).

### Send this setup
Open: `--es transfer send`

- [ ] On arrival exactly one thing is selected, and it is the thing most people want next (6.1).
- [ ] Every control can be reached and left with the four directions alone (6.6).
- [ ] Left and Right stop at the edges of the screen's own content (6.2).
- [ ] Back goes exactly one step back, every time (6.3).
- [ ] Coming back to it, the selector is on what was opened and the list is where it was (6.5).
- [ ] With the longest real content, no text is cut, shortened, broken in a word, or on other text (2.7).
- [ ] Nothing is smaller than 11 sp (3.2).
- [ ] What is selected is white with dark words, or lifted if it is a picture; nothing else is tinted (2.1, 2.3).
- [ ] Loading, empty and failed are each written out in words, with the one action that helps (section 4).
- [ ] Nothing moves and the selector stays put when late content arrives (2.5, 6.7).
- [ ] It opens within its budget and moves without a hitch (8.1).
- [ ] Only tokens from section 3 are used: colours, sizes, radii, durations.
- [ ] The screen checker reports nothing real (section 12).

### Receive a setup
Open: `--es transfer receive`

- [ ] On arrival exactly one thing is selected, and it is the thing most people want next (6.1).
- [ ] Every control can be reached and left with the four directions alone (6.6).
- [ ] Left and Right stop at the edges of the screen's own content (6.2).
- [ ] Back goes exactly one step back, every time (6.3).
- [ ] Coming back to it, the selector is on what was opened and the list is where it was (6.5).
- [ ] With the longest real content, no text is cut, shortened, broken in a word, or on other text (2.7).
- [ ] Nothing is smaller than 11 sp (3.2).
- [ ] What is selected is white with dark words, or lifted if it is a picture; nothing else is tinted (2.1, 2.3).
- [ ] Loading, empty and failed are each written out in words, with the one action that helps (section 4).
- [ ] Nothing moves and the selector stays put when late content arrives (2.5, 6.7).
- [ ] It opens within its budget and moves without a hitch (8.1).
- [ ] Only tokens from section 3 are used: colours, sizes, radii, durations.
- [ ] The screen checker reports nothing real (section 12).

## Appendix C. Hooks (so that no test needs a guessed key press)

All are `am start -n com.gathin.tvhome/<activity> <extras>`. The checker is a broadcast.

| Activity | Extra | Does |
|---|---|---|
| .MainActivity | (none) | Home: closes any page, pane or search |
| .MainActivity | `--ez closepicker true` | dismisses "Who's watching?" |
| .MainActivity | `--ez panel true` / `--ez extras true` | Control Center / More settings |
| .MainActivity | `--ez today true` / `--ez news true` / `--ez title true` / `--ez person true` | Watch Next / Daily Brief / first title / first person |
| .MainActivity | `--ei own -7` / `-8` / `-9` (`--ei part N`) | Taste / Year in review / Share |
| .MainActivity | `--es search "w"` / `--es searchnext "w"` | search pane / the same, Watch Next only |
| .MainActivity | `--ez edit true` / `--ez appmenu true` / `--ez homehelp true` | edit mode / the focused tile's menu / the Home help page |
| .IptvActivity | `--ei section 0..4` | Live TV, Movies, Series, Search, Settings |
| .IptvActivity | `--es item kind:id` | a title's page (kind 1 film, 2 series); a channel (kind 0) plays |
| .IptvActivity | `--es find "w"` | the IPTV search tab with those words |
| .IptvActivity | `--ei newest 1` or `2` | what a Home row's See all does for films or series |
| .IptvActivity | `--es menu sort` / `filter` / `category` / `version` | opens that drop-down |
| .IptvActivity | `--ei pick N` / `--ez closemenu true` | chooses row N of the open drop-down / closes it |
| .IptvActivity | `--es snapshot save` / `restore` | keeps and puts back the settings a test may disturb (never the account) |
| .IptvActivity | `--es transfer receive` / `send` | opens that screen |
| .IptvActivity | `--es transfer receive_test --es code N` / `send_test --es code N` | the transfer with a test stand-in only |
| (broadcast) | `am broadcast -a com.gathin.tvhome.AUDIT --es at "label"` | the screen checker; read with `logcat -d -s UiAudit` |

Scripts in `firetv-clean/`: `build.sh` (build, tests, install), `audit.sh "label" [cmds]`, `shot.sh name [cmds]`,
`vid.sh name seconds cmds`, `frames.sh name t1 t2…`, `smooth.sh`, `transfer_standin.py`. Installer for any Fire
TV: `fire-tv-cleanup/install.sh <address>`. Catalogue copy for queries: pull `databases/iptv.db` with `run-as`.


## Appendix D. What the code uses today (generated)

The work in milestone M1 is to bring each of these lists down to the tokens in section 3.


### Colours written as numbers: 133 different values, 630 uses. The 40 most used:

- `0XFFFFFFFF`  137 uses
- `0X99FFFFFF`  53 uses
- `0XD9FFFFFF`  34 uses
- `0XF2FFFFFF`  24 uses
- `0XB3FFFFFF`  23 uses
- `0X80FFFFFF`  22 uses
- `0XFF000000`  17 uses
- `0X00FFFFFF`  15 uses
- `0XE6FFFFFF`  14 uses
- `0XA6FFFFFF`  12 uses
- `0XB8FFFFFF`  12 uses
- `0X59FFFFFF`  12 uses
- `0X80000000`  11 uses
- `0XCCFFFFFF`  10 uses
- `0X00000000`  10 uses
- `0X33FFFFFF`  10 uses
- `0XC7FFFFFF`  10 uses
- `0X1FFFFFFF`  9 uses
- `0X00060609`  6 uses
- `0XFF1C1C1E`  5 uses
- `0X24FFFFFF`  5 uses
- `0X14FFFFFF`  5 uses
- `0X2EFFFFFF`  5 uses
- `0X99000000`  5 uses
- `0X3DFFFFFF`  4 uses
- `0X8CFFFFFF`  4 uses
- `0X40FFFFFF`  4 uses
- `0XFFFFB4A8`  4 uses
- `0X33000000`  4 uses
- `0XFF5E5CE6`  4 uses
- `0X99060609`  4 uses
- `0X26FFFFFF`  4 uses
- `0XFF444444`  3 uses
- `0X38FFFFFF`  3 uses
- `0X73000000`  3 uses
- `0XD9000000`  3 uses
- `0XFFF5C518`  3 uses
- `0XFF8FD16A`  3 uses
- `0XFFFFC857`  3 uses
- `0X1AFFFFFF`  2 uses

### Text sizes in sp (19 different; the scale in 3.2 has eight):

- 11 sp  63 uses
- 12 sp  39 uses
- 13 sp  44 uses
- 14 sp  33 uses
- 15 sp  26 uses
- 16 sp  6 uses
- 17 sp  7 uses
- 18 sp  2 uses
- 21 sp  3 uses
- 22 sp  3 uses
- 24 sp  4 uses
- 26 sp  2 uses
- 28 sp  1 uses
- 30 sp  7 uses
- 32 sp  1 uses
- 34 sp  5 uses
- 58 sp  1 uses
- 60 sp  1 uses
- 64 sp  1 uses

### Animation durations in ms (19 different; 3.4 has three):

- 1 ms  1 uses
- 150 ms  1 uses
- 160 ms  9 uses
- 180 ms  3 uses
- 200 ms  8 uses
- 220 ms  7 uses
- 240 ms  1 uses
- 260 ms  5 uses
- 300 ms  3 uses
- 320 ms  2 uses
- 350 ms  1 uses
- 420 ms  1 uses
- 480 ms  1 uses
- 500 ms  1 uses
- 600 ms  4 uses
- 700 ms  1 uses
- 800 ms  1 uses
- 900 ms  2 uses
- 1200 ms  1 uses

### Files by size (lines):

- `IptvActivity.java`  4434
- `Today.java`  3063
- `MainActivity.java`  2043
- `Sheet.java`  1693
- `IptvPlayer.java`  1096
- `Charts.java`  1090
- `AppAdapter.java`  757
- `IptvDb.java`  683
- `Xtream.java`  628
- `Weather.java`  502
- `Taste.java`  458
- `Frost.java`  431
- `SearchOverlay.java`  412
- `IptvStore.java`  391
- `Profiles.java`  381
- `UiAudit.java`  336
- `Transfer.java`  311
- `Qr.java`  295
- `Glyph.java`  286
- `Ui.java`  239
- `LocalAdb.java`  197
- `HomeWatchService.java`  180
- `HomeCover.java`  174
- `PhotoDream.java`  170
- `Library.java`  146
- `WeatherIcon.java`  118
- `Kit.java`  111
- `HomeRedirectService.java`  94
- `SeasonView.java`  84
- `Order.java`  83
- `SleepTimer.java`  80
- `ShellMain.java`  77
- `GlassView.java`  75
- `Vpn.java`  72
- `Extras.java`  64
- `DockDecoration.java`  41
- `QuietText.java`  37
- `Art.java`  34
- `Line.java`  34

### The 30 longest methods (lines, approximate): each is a candidate to split in milestone M2

- 428  `IptvActivity.java:3842`  title()
- 246  `Glyph.java:41`  draw()
- 237  `IptvActivity.java:2466`  onScrolled()
- 223  `Today.java:1107`  renderTitle()
- 175  `IptvActivity.java:1585`  homeTab()
- 165  `Today.java:501`  renderMain()
- 148  `IptvActivity.java:2207`  sectionTab()
- 147  `IptvPlayer.java:855`  showSheet()
- 145  `Today.java:2290`  renderDetail()
- 139  `Sheet.java:131`  mainPage()
- 136  `IptvActivity.java:1770`  homeHero()
- 120  `IptvActivity.java:3392`  settingsTab()
- 120  `AppAdapter.java:160`  reload()
- 119  `MainActivity.java:242`  onScrolled()
- 116  `IptvDb.java:81`  replace()
- 115  `Sheet.java:1005`  settingsPage()
- 114  `Frost.java:305`  draw()
- 110  `Today.java:1786`  renderYear()
- 107  `IptvPlayer.java:671`  dispatchKeyEvent()
- 98  `MainActivity.java:420`  onResume()
- 95  `Today.java:1646`  renderTaste()
- 94  `Today.java:274`  show()
- 94  `Sheet.java:1551`  getOutline()
- 85  `IptvActivity.java:2777`  posterCell()
- 79  `Charts.java:551`  recommend()
- 78  `IptvActivity.java:939`  menu()
- 77  `IptvActivity.java:1433`  openNav()
- 76  `MainActivity.java:1002`  onTileKey()
- 75  `IptvActivity.java:3284`  searchTab()
- 74  `Sheet.java:334`  footLine()
