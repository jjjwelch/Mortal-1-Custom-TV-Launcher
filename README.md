# Mortal-1 Custom TV Launcher

A sci-fi **orbital command** home screen for the Mortal-1 (RK3518) Android TV box running the
[custom firmware](https://github.com/jjjwelch/Mortal-1-Android-TV-Box-RK3528-3518-Custom-FW).
It is the box's only home screen: the firmware ships it in `/system/app` and removes Android TV Home.

![Reticle portraits](docs/reticle_bodies_preview.png)

## The home screen

### Orbit menu
- The edge of a **sun** sits on the left. The menu arc runs just outside its glow and carries three
  sectors: **Video Apps**, **Music Apps** and **All Apps**.
- **▲ / ▼** turns the arc. Scrolling wraps around: past the top item you reach the Settings button,
  and one more press jumps to the bottom of the list (and the other way round).
- **OK** or **▶** opens the selected sector.
- The selected sector's glyph and name play a short glitch burst (red/cyan split, slice offsets).
- A connector line runs from the selected item to the **reticle**, which shows the sector's name and
  app count in cyan.

### Reticle portraits
- Behind the sector name, the reticle shows a translucent portrait of a planet, moon or dwarf planet,
  changing every 10 seconds with a cross-fade.
- The set covers all nine planets, their main moons, and Ceres, Vesta, Pallas, Hygiea and Eris
  (34 bodies; Earth and the Moon are called **Terra** and **Luna**).
- Each portrait is painted pixel by pixel as a lit globe: 3D noise terrain, craters, cloud bands,
  atmospheres, Saturn's rings, Pluto's heart (`BodyArt.java`).
- Portraits are painted at 300 px and scaled up, saved to the app's cache folder after the first
  paint, and pre-painted in the background after startup, so they appear at once, even right after
  boot or when backing out of a grid.
- Whichever body is in the reticle is marked on its orbit with a ring and a name flag while it is on
  screen.
- Preview the art on a PC with `tools/bodyart-preview/run.sh` (Java2D stand-ins for the Android
  graphics classes).

### Solar system
- Mercury's orbit is the outer guide ring of the menu. Venus through Pluto each travel their own ring
  with their main moons.
- Orbit distances, planet and moon sizes and orbital speeds come from real data, compressed evenly
  so everything fits the screen (`SolarSystem.java`).
- Saturn has rings and Jupiter has bands; Pluto and Charon circle their shared barycentre.
- An **asteroid belt** between Mars and Jupiter (Kirkwood gaps included, Ceres, Vesta, Pallas and
  Hygiea named) and a faint **Kuiper belt** past Neptune.
- A plain black star field, with stars kept off the orbit lines.

### HUD
- 12-hour clock and date ("Wednesday December 2 2026") at the top.
- A network symbol left of the clock: a Wi-Fi fan with 0–3 lit arcs for signal strength, an
  Ethernet port when wired, or a crossed-out fan when offline (checked every 3 seconds).
- Live CPU temperature and free memory at the bottom right.
- A thin frame 1 px inside the screen edge.
- A **Settings** button (gear) in the top-right corner, reached with ▲ from the top sector. It
  glitches while selected and opens Android TV Settings.

### See-through overlays
While the Settings button is selected, or Settings or an app grid is open, the selector, reticle and
readouts fade out. The solar system keeps moving behind a see-through navy panel.

### Screensaver (burn-in protection)
- After **10 minutes** without input the animation eases down to a slow drift at about 10 fps (less
  heat).
- Everything that doesn't move fades out: stars, sun, rings, frame, text and menu. Only planets,
  moons and asteroids stay, and they keep moving, so nothing sits still on the panel.
- An open app grid closes when the screensaver starts, so no static grid is left on screen.
- Any button brings it straight back.
- Android's own screensaver (Daydream) is turned off, so the launcher's is the only one.

## Sounds

| Sound | When |
| --- | --- |
| `sfx_up` / `sfx_down` | ▲ / ▼ on the orbit menu (including the Settings button) |
| `sfx_cursor` | Moving in any other menu: app grids, moving a card, the app options dialog |
| `sfx_select` | OK / Enter |
| `sfx_back` | Back, when it closes a grid, ends a move or closes the dialog |

- The sounds live in `app/src/main/res/raw` as OGG Vorbis (converted from the original MP3s, which
  removes the MP3 encoder's silent lead-in).
- They're preloaded into a `SoundPool` (`Sfx.java`) so they start the instant a key is pressed.
- They play as media, so Do Not Disturb doesn't silence them.
- Cursor sounds play only when the focus actually moves. Held keys are rate-limited so sounds don't
  pile up.
- `tv_launcher_install.bat` turns off Android's own focus clicks so they don't double up. Android TV
  Settings is a separate app and keeps its own (silent) behaviour.

## App grids

- A grid of 16:9 cards, four per row. Only the focused card animates, to stay smooth on the box's
  1.5 GB of RAM and Mali-450 GPU.
- **Hold OK** (or press **Menu**) on an app for options:
  - **Save** to Video Apps or Music Apps, or remove it from them. The hint for this shows in
    All Apps only.
  - **Move**: the card gets a dashed cyan outline. Move it with the D-pad, then **OK** to drop it
    or **Back** to cancel. Each grid keeps its own order.
- Video Apps and Music Apps start out filled from each app's category; your additions and removals
  are kept.

## Icons

- Icons are read live from the installed **Glitch Reflections TV** icon pack
  (`dev.glitchreflections.tv`): its `appfilter.xml` maps apps to icons and `catalog.json` supplies
  their categories. No artwork is copied into this app.
- Apps the pack doesn't cover get generated art in the same style: their own icon and name, a
  red/cyan channel split and a faded reflection, with a short interference burst when focused.
- Glitch Reflections itself gets a generated G//R logo.

## Settings theme

`settingsoverlay/` builds **Mortal1-SettingsTheme.apk**, a resource overlay for TV Settings
(`com.android.tv.settings`). It has no code. It:

- recolours panels, titles, list text, the focused-row highlight, icon circles and switches to the
  launcher's navy and cyan;
- makes the Settings window **see-through**, so the launcher keeps animating behind it;
- switches the fonts to the launcher's light Roboto (section headers in the HUD's monospace).

Android only accepts an overlay like this when it is preinstalled, so it ships in the firmware
(`/product/overlay`, listed in `/product/overlay/config/config.xml`). It is built with aapt2
(`settingsoverlay/build.sh`), not Gradle, because the window theme must reference Settings' own
styles. `settingsoverlay/stub/` declares only those style names and their IDs; no Settings code or
artwork is included.
Turn it off with `adb shell cmd overlay disable dev.mortal1.settingsoverlay`.

## System tweaks

`systemoverlay/` builds **Mortal1-SystemTweaks.apk**, a static framework overlay shipped in the
firmware:

- **Fixed volume**: every stream stays at maximum, and the volume keys and volume panel do nothing.
  The TV controls loudness.
- **No high-volume warnings.**

Notifications are silenced and hidden separately by the firmware: Do Not Disturb in priority mode
(media and alarms only) and heads-up pop-ups off.

> Every overlay must be listed in `/product/overlay/config/config.xml`. Once that file exists,
> Android disables any preinstalled static overlay it doesn't list.

## Code

Plain Java and Views, no Compose. minSdk 28, targetSdk 34, armeabi-v7a.

| File | What it does |
| --- | --- |
| `LauncherActivity.java` | Activity: orbit menu, grids, options dialog, moving apps, key handling |
| `OrbitMenuView.java` | Main screen: sun, menu arc, reticle, portraits, HUD, fades, screensaver |
| `SolarSystem.java` | Planets, moons, orbit rings, asteroid and Kuiper belts, body markers |
| `BodyArt.java` | Per-pixel planet and moon portraits |
| `Glyphs.java` | Sector glyphs |
| `Sfx.java` | Interface sounds |
| `GlitchArt.java` | Generated icon art and glitch animation |
| `AppCardAdapter.java` | Grid cards, focus glitch, move outline |
| `AppRepository.java`, `AppEntry.java` | Installed launchable apps |
| `IconPack.java` | Reads the Glitch Reflections TV icon pack |
| `Sectors.java`, `GroupOverrides.java` | Video/Music/All groups, your additions and removals, app order |

## Build

GitHub Actions builds on every push to `main` (changes to `scripts/` or Markdown files are skipped).
It builds the launcher APK and both overlays and publishes them to the `latest` pre-release,
replacing the previous files.

The signing key comes from repository secrets (`SIGNING_KEYSTORE_B64`, `SIGNING_STORE_PASSWORD`,
`SIGNING_KEY_ALIAS`, `SIGNING_KEY_PASSWORD`). Without them, builds use a throwaway debug key, so each
update needs an uninstall first.

## Scripts (Windows, ADB)

Run these from the platform-tools folder with the box reachable over network ADB.

| Script | What it does |
| --- | --- |
| `tv_launcher_install.bat` | Downloads the latest build (and the icon pack if missing), checks its SHA-256, installs it and makes it HOME |
| `tv_launcher_restore.bat` | Switches HOME back to Android TV Home (stock firmware only) |
| `tv_home_fix.bat` | Forces the launcher to be HOME and logs each step |
| `tv_only_home.bat` | Removes Android TV Home and the vendor Apps drawer so this launcher is the only home screen |
| `tv_settings_theme.bat` | Installs the Settings theme overlay and switches it on (for boxes without it in the firmware) |
| `tv_12hour.bat` | Switches the box to 12-hour time |

## Roadmap

- [x] HUD readouts (CPU temperature, free memory)
- [x] Your own Video/Music groups and app order
- [x] Screensaver with burn-in protection
- [x] Themed, see-through Settings
- [x] Wi-Fi readout
- [x] Sound effects
