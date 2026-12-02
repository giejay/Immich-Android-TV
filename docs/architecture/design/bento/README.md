# Bento theme: screen designs

Reference designs for the first redesign theme, **Bento** (direction C). They are the visual
target for the Compose screens in the redesign phases; see [redesign.md](../../redesign.md) for the
architecture that renders them (theme tokens, `HomeRenderer`, overlay zones).

- `*.png` — each screen rendered at 1920 × 1080, the size the TV app lays out at.
- `html/*.html` — the source of each screen as standalone HTML/CSS. Open one in a browser to inspect
  exact sizes, spacing and colours. Photos come from the repo's `screenshots/` folder; fonts load
  from Google Fonts.

These are designs, not specs: data in them is made up, and where a design and the architecture
disagree (a setting that does not exist yet, a field the API does not return), the architecture
and the existing prefs win. Raise the difference in the PR rather than bending the code to the
picture.

## Screens

| Screen | Design | What it shows |
|--------|--------|---------------|
| Home | [home.png](home.png) · [html](html/home.html) | Bento tile grid: a large Memory tile ("3 years ago today") with Play, People, Random, Seasonal, Albums count, Recent, Folders and a Screensaver status tile. Each tile is one `HomeSection`; hidden sections drop out and the grid reflows. |
| Albums | [albums.png](albums.png) · [html](html/albums.html) | Album grid with search, filter chips (All / My albums / Shared with me) and sort ("Last updated"). Shared albums carry a badge and owner. |
| Album details | [album.png](album.png) · [html](html/album.html) | Album header (counts, date range, place) with Play slideshow, Shuffle, sort order and "Use as screensaver"; photos grouped by day with place and item count per day. |
| Folders | [folders.png](folders.png) · [html](html/folders.html) | Breadcrumb path, "Include subfolders" toggle and Play folder; list of subfolders with counts and a preview pane for the focused folder. |
| People | [people.png](people.png) · [html](html/people.html) | Face grid with name and photo count, sort (Most photos / A–Z), "Show hidden" toggle and an "Unnamed" group. |
| Slideshow | [slideshow.png](slideshow.png) · [html](html/slideshow.html) | The clean full-screen slideshow (from direction A) with the photo overlay in zones: album top-left, clock top-right, place/date bottom-left, people and counter bottom-right. Controls bar (interval, Shuffle, Details, Overlay) appears on key press. |
| Photo details | [details.png](details.png) · [html](html/details.html) | Side sheet over the paused slideshow: when, where (with coordinates and altitude), camera/EXIF, people, description, albums and folder, with actions (Resume, Open album, Show folder, More of a person). |
| Overlay editor | [overlay.png](overlay.png) · [html](html/overlay.html) | Editor for the photo overlay: a live preview with five zones (top left, top right, bottom left, bottom right, bottom centre), per-zone field list, text size, readability (shadow / glass chip / none) and visibility (always / fade). Separate layouts for slideshow and screensaver. Fields without data are skipped. |
| Settings | [settings.png](settings.png) · [html](html/settings.html) | Two-pane settings: category list on the left, the slideshow category on the right (interval stepper, transition, merge portraits, thumbnails, overlay summary with "Edit layout") and a live preview. |
| Appearance & home | [appearance.png](appearance.png) · [html](html/appearance.html) | Theme picker (Ambient, Gallery, Bento), navigation position (left rail, top bar, right rail), accent colour, and the home & menu list where sections are reordered or hidden. |

## Design tokens

These are the values the designs use. In code they live in the Bento theme's `ThemeTokens`, never
as literals in a screen (see the UI rules in [AGENTS.md](../../../../AGENTS.md)).

| Token | Value |
|-------|-------|
| Background | `#0B0D10` |
| Surface (tile, card) | `#15191F` |
| Surface raised | `#1A1F27` |
| Surface high / chip | `#232932` |
| Outline | `#2A313B` |
| Text primary | `#F2F4F7` |
| Text secondary | `#B5BDCB` |
| Text tertiary | `#8A94A6` |
| Text muted | `#6B7586` |
| Accent (default) | `#C6F432` lime — user-selectable on the Appearance screen |
| Display font | Space Grotesk (titles, numbers, clock) |
| Body font | Inter |
| Tile radius | 28 px |
| Focus | 3–4 px accent ring around the focused element, plus a slight scale-up |

Layout at 1920 × 1080: the navigation rail sits at x = 32; content starts at x = 168 and is
1688 px wide, leaving a 64 px right margin.
