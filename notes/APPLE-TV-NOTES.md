# What the Apple TV app does (looked at on the stick, 26 Nov 2026)

Seen with direction keys and Back only, on one show's page ("Brothers") in the Apple TV app for Fire TV.
Pictures: `videos/a0`..`a5`, `b1`..`b6`, `c1`..`c5`. The app's main screen and its tab bar were not reached.

## The show page, top to bottom

1. **Hero** (`a0`): one still fills the whole screen, no poster. Bottom left, stacked: the title as artwork
   (a logo, not text), one line "TV Show · Comedy" with the rating in a small outlined box, two lines of what
   the next episode is about (episode name in bold, then the sentence, in grey), one line of facts (date,
   length, age, then small outlined badges: 4K, Dolby Vision, Atmos, CC, SDH, AD), then the buttons. Bottom
   right, small: "Starring …". The next row's cards peek over the bottom edge, so it is plain there is more.
2. **Buttons** (`a0`, `a1`, `c3`): one wide capsule (play mark, a short progress line, time left "3m") and two
   round icon buttons (mark watched, more). **Selected = solid white with dark marks; not selected = dark glass
   with white marks.** Nothing else changes: no glow, no rim, almost no growth. Only three buttons.
3. **Season row** (`a2`, `a3`): the title logo moves to the top centre, small. "Season 1" heading in white bold.
   Wide stills, rounded about 12 dp. Under each: "EPISODE 2" (small grey capitals), the name (white, bold), two
   or three lines of description (grey), date and rating badge. **The selected episode's still grows a little
   and its words get a soft grey rounded panel behind them**; the others have none. Time left sits on the still
   at bottom left with a small play mark.
4. **Trailers** (`a5`): same wide cards, title and length on the picture over a soft dark fade.
5. **Related** (`b1`): tall posters with the art's own logo. The selected one grows (about 8 %), gets a soft
   shadow, and one line appears under it ("TV Show · Comedy"). No rim, no title text under the others.
6. **Cast & Crew** (`b3`): round photos, name in white under each, role in grey under that.
7. **How to Watch**: one card: the service's logo, then "Resume / Subscribed / Season 1".
8. **About**: two plain grey cards: the synopsis, and the age rating in large figures with why.

## What holds it together

- **Background**: once past the hero, the page is a very dark, soft blur of the hero still (greens and browns
  from this show). No lines, no boxes around sections.
- **Headings**: the row in use has a white heading; **headings of rows not in use are grey** ("Trailers",
  "Related", "Cast & Crew" in `a2`, `a5`, `b1`). That alone shows where you are.
- **One row is in charge at a time**: the row in use sits near the top third; the next row shows only its top.
- **Type**: two sizes do nearly everything. White bold for names, grey regular for everything else. Capitals
  only for the tiny "EPISODE 2" label.
- **Selection**: white fill for buttons; grow-and-shadow for pictures; a soft panel for an episode's words.
  Never a coloured outline.
- **Back**: from deep in the page, Back first returns to the top of the page; a second Back leaves, and the
  page shrinks into a card among its neighbours (`c1`).
- **Margins**: about 40 dp at the left; rows run off the right edge on purpose.

## Where our IPTV title page differs (see `videos/t1-film.jpg`)

| Apple TV | Ours today |
|---|---|
| Full-screen still, words bottom left | Small poster at the left, words beside it, flat dark page |
| 3 buttons: one wide Play with progress, two round icons | 8 text buttons in two rows (Play, Trailer, Favourite, Version, Watchlist, Like, Dislike, Watched) |
| Facts as one line plus small outlined badges | Facts as one line of words; scores coloured |
| Cast as round photos with names | Cast as a row of text capsules |
| Headings grey until their row is in use | Not done |
| Page tinted by a blur of the artwork | Not done on the title page |
| Episodes as wide stills with description under | To compare on a series page (not looked at this round) |

## Ideas, in order of value for the work

1. Title page hero: use the backdrop still full-screen (the catalogue lookup already knows artwork), words
   bottom left, next row peeking.
2. Cut the buttons to Play (with time left and a progress line), then round icon buttons for Trailer,
   Favourite, Watchlist, Watched, and one "more" for Version, Like, Dislike.
3. Grey headings for rows not in use, on every IPTV screen with rows (Home, title page, search).
4. Small outlined badges for quality and language (4K, HD, Hindi) in place of words.
5. Cast as round photos where the lookup has them.
6. Back from deep in a page returns to its top first.

# Second look (26 Nov 2026, evening): main screen, menu, search, library, settings, player

Pictures: `videos/n0`..`n6` (profile picker), `o0`..`o4` (main screen), `k6`, `s3`, `l0`, `l1` (menu),
`s0`, `s1` (search), `l2` (library), `g1` (settings).

## The player cannot be pictured
Once a video has played, the Apple TV app draws everything on a protected surface: screenshots are black,
and the app's screen holds no readable text (it draws its own interface, so `uiautomator dump` sees one empty
view). Pictures came back only after the app was closed and opened again. So nothing about its player was
seen; what follows is the rest of the app.

## Who's watching (`n0`, `n5`)
Flat dark grey page, "Who's Watching?" in the middle, round photos in a row and a round "Add Profile" with a
plus. **The selected face is larger and its name white; the others are smaller and their names grey.** No
rim, no glow. Ours is close to this already.

## Main screen (`o0`..`o4`)
- **Hero carousel**: the top two thirds is a full-bleed still that changes by itself every few seconds; small
  dots under the buttons show which of eight. Over it, bottom left: a "New" tag, the title as artwork, one
  line "Movie · Drama · Action" with the rating box, two grey lines, one bold line ("#1 in Drama on Apple TV"),
  then **Play** (white capsule) + round **add** + round **info** + a bare **›** to step to the next hero.
  A critic's quote sits large at the right on some heroes.
- **Rows** on a flat dark grey page under the hero: "Continue Watching" (wide stills, the show's logo on the
  picture, a progress line with "S1, E1 · 3m" under it on the picture), a sport row with its own round logo
  and kick-off times in small tags on the pictures, "Top 10 TV Shows" with a big outlined number on each tall
  poster and the genre under the logo, "Top 10 Movies".
- **Selection on pictures**: the selected card grows about 8 %, gains a soft shadow, and nothing else. The row
  you are on keeps a white heading; the hero's buttons go back to dark glass once you leave them.
- **Where the menu is**: a small glass capsule top left ("‹ Home" with an icon). Up from the hero reaches it.

## Menu (`k6`, `l0`, `l1`)
A glass panel drops from that capsule over the top left, about a fifth of the width, rounded. At its top:
the profile's photo, name and the time ("Switch Profile" under the name when selected). Then: Search, Home,
Apple TV, Formula 1, MLS, Library, Settings, each with a small round icon. **The page you are on has a dim
grey pill; the selected row is a solid white capsule with dark words.** Back from a page opens this menu
instead of leaving the app.

## Search (`s0`, `s1`)
Big grey hint across the top ("Movies, Shows, Cast, and More"). Left: a letter grid a to z (six to a row),
an "abc / 123" switch, SPACE, delete, CLEAR. The selected letter is a white rounded square with a dark
letter. Right, before typing: "Browse" tall cards by category.

## Library (`l2`) and Settings (`g1`)
Library: one white "Family Sharing" capsule on the left, round initials for each family member.
Settings: a big grey profile shape on the left; on the right a list of wide rounded rows, dark glass, label
left in white, value right in grey with a ›. The selected row is white with dark words. Section label
"GENERAL" in small grey capitals. Items: Profiles, About, Language, Audio Language (Auto), Automatic
Subtitles, Accessibility, Limit Playback to SD, Reset, Help, Video Troubleshooting.

## What it adds to the list of ideas
7. **Hero carousel on IPTV Home**: one full-bleed still from Continue Watching or new titles, changing slowly,
   with dots; Play + round buttons; a bare › for the next.
8. **Continue Watching cards with the progress line and "S1, E1 · 3m" on the picture** (ours puts it beside).
9. **Top 10 rows with a big outlined number** on each poster.
10. **A menu that drops from a small capsule** top left, with the profile at its top; Back opens it. (Ours uses
    tabs across the top; this is a choice for the owner, not a fix.)
11. **Settings rows**: ours already match closely (white selected, value grey at the right). Add the ›.
12. **Audio Language and Automatic Subtitles as app-wide settings**, as well as our per-title memory.
