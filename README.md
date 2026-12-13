# Mortal-1 Custom TV Launcher

A solar system home screen for the Mortal-1 (RK3518) Android TV box running the
[custom firmware](https://github.com/jjjwelch/Mortal-1-Android-TV-Box-RK3528-3518-Custom-FW).
It is the box's only home screen: the firmware ships it in `/system/app` and removes Android TV Home.

**Related projects**
- **[Mortal-1 Custom Firmware](https://github.com/jjjwelch/Mortal-1-Android-TV-Box-RK3528-3518-Custom-FW)**: the box's firmware, which has this launcher built in, along with the Settings theme, fixed volume, sleep and custom boot screen.
- **[Mortal-1 Clean Firmware](https://github.com/jjjwelch/Mortal-1-Android-TV-Box-RK3528-3518-Clean-FW)**: the malware investigation and first clean-up of the box's stock firmware.

## Screenshots

Captured on the box at 1280×720.

| | |
| --- | --- |
| ![Terra in the reticle](docs/screenshots/03.png) | ![Saturn in the reticle](docs/screenshots/17.png) |
| ![Settings button selected](docs/screenshots/18.png) | ![See-through Settings](docs/screenshots/36.png) |
| ![Music Apps grid](docs/screenshots/37.png) | ![A card glitching](docs/screenshots/38.png) |

<details>
<summary><b>All 38 screenshots</b> (the reticle cycling through every body, Settings and an app grid)</summary>

<table>
<tr><td align="center"><img src="docs/screenshots/01.png" width="300"><br><sub>01 · Reticle: Mercury</sub></td><td align="center"><img src="docs/screenshots/02.png" width="300"><br><sub>02 · Reticle: Venus</sub></td><td align="center"><img src="docs/screenshots/03.png" width="300"><br><sub>03 · Reticle: Terra</sub></td></tr>
<tr><td align="center"><img src="docs/screenshots/04.png" width="300"><br><sub>04 · Reticle: Luna</sub></td><td align="center"><img src="docs/screenshots/05.png" width="300"><br><sub>05 · Reticle: Mars</sub></td><td align="center"><img src="docs/screenshots/06.png" width="300"><br><sub>06 · Reticle: Phobos</sub></td></tr>
<tr><td align="center"><img src="docs/screenshots/07.png" width="300"><br><sub>07 · Reticle: Deimos</sub></td><td align="center"><img src="docs/screenshots/08.png" width="300"><br><sub>08 · Reticle: Ceres</sub></td><td align="center"><img src="docs/screenshots/09.png" width="300"><br><sub>09 · Reticle: Vesta</sub></td></tr>
<tr><td align="center"><img src="docs/screenshots/10.png" width="300"><br><sub>10 · Reticle: Pallas</sub></td><td align="center"><img src="docs/screenshots/11.png" width="300"><br><sub>11 · Reticle: Hygiea</sub></td><td align="center"><img src="docs/screenshots/12.png" width="300"><br><sub>12 · Reticle: Jupiter</sub></td></tr>
<tr><td align="center"><img src="docs/screenshots/13.png" width="300"><br><sub>13 · Reticle: Io</sub></td><td align="center"><img src="docs/screenshots/14.png" width="300"><br><sub>14 · Reticle: Europa</sub></td><td align="center"><img src="docs/screenshots/15.png" width="300"><br><sub>15 · Reticle: Ganymede</sub></td></tr>
<tr><td align="center"><img src="docs/screenshots/16.png" width="300"><br><sub>16 · Reticle: Callisto</sub></td><td align="center"><img src="docs/screenshots/17.png" width="300"><br><sub>17 · Reticle: Saturn</sub></td><td align="center"><img src="docs/screenshots/18.png" width="300"><br><sub>18 · Settings button selected: menu and reticle fade out</sub></td></tr>
<tr><td align="center"><img src="docs/screenshots/19.png" width="300"><br><sub>19 · Reticle: Titan</sub></td><td align="center"><img src="docs/screenshots/20.png" width="300"><br><sub>20 · Reticle: Rhea</sub></td><td align="center"><img src="docs/screenshots/21.png" width="300"><br><sub>21 · Reticle: Iapetus</sub></td></tr>
<tr><td align="center"><img src="docs/screenshots/22.png" width="300"><br><sub>22 · Reticle: Dione</sub></td><td align="center"><img src="docs/screenshots/23.png" width="300"><br><sub>23 · Reticle: Tethys</sub></td><td align="center"><img src="docs/screenshots/24.png" width="300"><br><sub>24 · Reticle: Uranus</sub></td></tr>
<tr><td align="center"><img src="docs/screenshots/25.png" width="300"><br><sub>25 · Reticle: Titania</sub></td><td align="center"><img src="docs/screenshots/26.png" width="300"><br><sub>26 · Reticle: Oberon</sub></td><td align="center"><img src="docs/screenshots/27.png" width="300"><br><sub>27 · Reticle: Umbriel</sub></td></tr>
<tr><td align="center"><img src="docs/screenshots/28.png" width="300"><br><sub>28 · Reticle: Ariel</sub></td><td align="center"><img src="docs/screenshots/29.png" width="300"><br><sub>29 · Reticle: Miranda</sub></td><td align="center"><img src="docs/screenshots/30.png" width="300"><br><sub>30 · Reticle: Neptune</sub></td></tr>
<tr><td align="center"><img src="docs/screenshots/31.png" width="300"><br><sub>31 · Reticle: Triton</sub></td><td align="center"><img src="docs/screenshots/32.png" width="300"><br><sub>32 · Reticle: Proteus</sub></td><td align="center"><img src="docs/screenshots/33.png" width="300"><br><sub>33 · Reticle: Pluto</sub></td></tr>
<tr><td align="center"><img src="docs/screenshots/34.png" width="300"><br><sub>34 · Reticle: Charon</sub></td><td align="center"><img src="docs/screenshots/35.png" width="300"><br><sub>35 · Reticle: Eris</sub></td><td align="center"><img src="docs/screenshots/36.png" width="300"><br><sub>36 · Android TV Settings with the see-through theme</sub></td></tr>
<tr><td align="center"><img src="docs/screenshots/37.png" width="300"><br><sub>37 · Music Apps grid</sub></td><td align="center"><img src="docs/screenshots/38.png" width="300"><br><sub>38 · Music Apps grid: focused card glitching</sub></td></tr>
</table>

The portrait art on its own, rendered on a PC: [`docs/reticle_bodies_preview.png`](docs/reticle_bodies_preview.png).
</details>

## The home screen

### Orbit menu
- The edge of a **sun** sits on the left. The menu arc runs just outside its glow and carries three
  sectors: **Video Apps**, **Music Apps** and **All Apps**.
- **▲ / ▼** turns the arc. Scrolling wraps around through the two corner buttons (see HUD).
- **OK** or **▶** opens the selected sector.
- The selected sector's glyph and name play a short glitch burst (red/cyan split, slice offsets).
- A connector line runs from the selected item to the **reticle**, which shows the sector's name.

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
- Mercury through Pluto each travel their own ring with their main moons.
- Orbit distances, planet and moon sizes and orbital speeds come from real data, compressed evenly
  so everything fits the screen (`SolarSystem.java`).
- Saturn has rings and Jupiter has bands; Pluto and Charon circle their shared barycentre.
- An **asteroid belt** between Mars and Jupiter (Kirkwood gaps included, Ceres, Vesta, Pallas and
  Hygiea named) and a faint **Kuiper belt** past Neptune.
- A plain black star field, with stars kept off the orbit lines.

### HUD
- 12-hour clock and date ("Wednesday December 2 2026") at the top.
- A network symbol left of the clock: a Wi-Fi fan with 0–3 lit arcs for signal strength, an
  Ethernet port when wired, or a crossed-out fan when offline.
- A Bluetooth symbol left of that, the same size, shown only while a Bluetooth device (remote,
  keyboard, gamepad, headphones, speaker) is connected. Both are checked every 3 seconds.
- Live CPU temperature and free memory at the bottom right.
- A thin frame 1 px inside the screen edge.
- Two corner buttons in the top-right, which glitch while selected:
  - **Settings** (gear) opens Android TV Settings.
  - **Sound** (speaker), under the gear, sets the interface sound volume. Each press steps
    low → medium → high → off; the speaker shows 1–3 waves for the level, or a cross when off.
    The choice is saved.
- ▲▼ runs in one loop: the sectors, then the gear, then the sound button, then back to the first
  sector (the reverse going up). So ▲ from the top sector lands on the sound button, and ▼ from
  the bottom sector lands on the gear.

### See-through overlays
While a corner button is selected, or Settings or an app grid is open, the selector, reticle and
readouts fade out. The solar system keeps moving behind a see-through navy panel.

### Screensaver (burn-in protection)
- After **10 minutes** without input the animation eases down to a slow drift at about 10 fps (less
  heat).
- Everything that doesn't move fades out: stars, sun, rings, frame, text and menu. Only planets,
  moons and asteroids stay, and they keep moving, so nothing sits still on the panel.
- An open app grid closes when the screensaver starts, so no static grid is left on screen.
- Any button brings it straight back.
- Android's own screensaver (Daydream) is turned off, so the launcher's is the only one.

### Sleep
On the Mortal-1 custom firmware (v1.11+), the firmware's sleep service switches the HDMI output off
after an idle hour (or on Power) and sends `dev.mortal1.launcher.SLEEP`; any key wakes it and sends
`dev.mortal1.launcher.WAKE`. The launcher stops animating while asleep and ignores the key that woke
the box, so pressing OK to wake doesn't launch anything.

## Sounds

| Sound | When |
| --- | --- |
| `sfx_up` / `sfx_down` | ▲ / ▼ on the orbit menu (including the corner buttons) |
| `sfx_cursor` | Moving in any other menu: app grids, moving a card, the app options dialog |
| `sfx_select` | OK / Enter |
| `sfx_back` | Back, when it closes a grid, ends a move or closes the dialog |

- Set the volume with the sound button under the Settings gear: low, medium, high or off.
- The sounds live in `app/src/main/res/raw` as OGG Vorbis (converted from the original MP3s, which
  removes the MP3 encoder's silent lead-in).
- They're preloaded into a `SoundPool` (`Sfx.java`) so they start the instant a key is pressed.
- They play as media, so Do Not Disturb doesn't silence them.
- Cursor sounds play only when the focus actually moves. Held keys are rate-limited so sounds don't
  pile up.
- **In Settings too:** an accessibility service in the launcher (`SettingsSounds`, shown as
  *Solaros menu sounds* under Settings → Accessibility) plays the cursor, OK and Back sounds while
  Android TV Settings is on screen, at the same sound level. It only listens and never consumes a
  key. Android's own system sounds aren't used: their volume is fixed at boot, so they couldn't
  follow the speaker button.
- The box's Settings app clears Android's list of accessibility services every time it opens, and
  Android drops the service when the launcher is updated or restarted. So the launcher keeps it on
  itself: it watches that setting and switches the service straight back on, using
  `WRITE_SECURE_SETTINGS`. The Mortal-1 firmware (v1.14+) grants that at every boot;
  `tv_launcher_install.bat` grants it too, and turns Android's own focus clicks off.

## IR remote (Settings → IR remote)

Maps another IR remote's buttons to the box's, through the box's built-in receiver. It needs the
Mortal-1 firmware's `m1irmapd` helper (v1.15 or later), which decodes every NEC-style remote; see
[`tools/irmap`](https://github.com/jjjwelch/Mortal-1-Android-TV-Box-RK3528-3518-Custom-FW/tree/main/tools/irmap).

- **Entry:** "IR remote" sits in the main Settings list after Remotes & Accessories. It is added
  through TV Settings' partner customization (`SettingsPartner`, `res/values/settings_partner.xml`).
  That Settings build crashes on any missing partner resource, so the file lists every customizable
  screen's full layout, and it gives the entry nothing to open, so the Settings-sounds service opens
  the screen on OK or Right there.
- **Screen** (`IrRemoteActivity`, `IrRemoteView`): the buttons of a cable-style remote (Menu, Info,
  arrows, OK, Guide, Back, colours, playback, Last, Mute, CH+/−, 0–9) plus Home and Power, drawn in the
  Settings theme over the launcher's sky. OK, then press the button on the remote; hold OK (or Menu)
  to clear one; "Clear all mappings" asks twice. Codes from the box's own remote are ignored.
- **Storage:** `files/irmap.txt`, one line per button (`usercode code linuxkey id`), which the
  helper re-reads when it changes.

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

## Other devices

The launcher itself runs on any Android 9 or newer device; nothing in it is tied to this box.
- It's built for a TV remote (D-pad), not touch.
- Without the Glitch Reflections TV icon pack, every app gets the generated glitch art.
- Core temperature is left out if the device doesn't report it at the usual place.
- Pick it as the home screen in the device's settings.
- The Settings theme and the system tweaks only apply to the Mortal-1 custom firmware: they're
  preinstalled overlays matched to this box's Settings app.

## Code

Plain Java and Views, no Compose. minSdk 28, targetSdk 34. No native code, so it runs on any CPU.

| File | What it does |
| --- | --- |
| `LauncherActivity.java` | Activity: orbit menu, grids, options dialog, moving apps, key handling |
| `OrbitMenuView.java` | Main screen: sun, menu arc, reticle, portraits, HUD, fades, screensaver |
| `SolarSystem.java` | Planets, moons, orbit rings, asteroid and Kuiper belts, body markers |
| `BodyArt.java` | Per-pixel planet and moon portraits |
| `Glyphs.java` | Sector glyphs |
| `Sfx.java` | Interface sounds |
| `SettingsSounds.java` | Accessibility service: the interface sounds in Android TV Settings |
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
| `tv_launcher_install.bat` | Downloads the latest build (and the icon pack if missing), checks its SHA-256, installs it, grants Bluetooth access for the Bluetooth symbol, turns on the Settings sounds service (and Android's own focus clicks off) and makes it HOME |
| `tv_launcher_restore.bat` | Switches HOME back to Android TV Home (stock firmware only) |
| `tv_home_fix.bat` | Forces the launcher to be HOME and logs each step |
| `tv_only_home.bat` | Removes Android TV Home and the vendor Apps drawer so this launcher is the only home screen |
| `tv_settings_theme.bat` | Installs the Settings theme overlay and switches it on (for boxes without it in the firmware) |
| `tv_12hour.bat` | Switches the box to 12-hour time |
