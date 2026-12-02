# Mortal-1 Custom TV Launcher

A sci-fi **orbital command** home screen for the Mortal-1 (RK3518) Android TV box running the
[custom firmware](https://github.com/jjjwelch/Mortal-1-Android-TV-Box-RK3528-3518-Custom-FW).

- **Orbit menu:** the edge of a sun on the left with your app **sectors** strung along its orbit (the selector offers Video Apps, Music Apps and All Apps — hold OK or press Menu on any app to add it to, or take it out of, Video Apps or Music Apps, or choose MOVE to reposition it (D-pad, then OK/Back; each grid keeps its own order); ▲▼ to turn the orbit, OK or ▶ to enter). On the right, a HUD reticle names the focused sector and counts its apps, and the frame carries the clock plus live CPU temperature and free memory. Static layers (space, sun) are rendered once; only lines and text are redrawn, at ~30 fps. A Settings button sits in the top-right corner beside the clock (press ▲ from the top sector; it glitches while selected). The selected sector's icon and name glitch like the Settings button. Behind the sector name, the reticle shows a translucent portrait of a planet or moon (all nine planets and their main moons, plus Ceres, Vesta, Pallas, Hygiea and Eris; each rendered pixel by pixel as a lit globe in `BodyArt.java`, preview with `tools/bodyart-preview/run.sh`, see `docs/reticle_bodies_preview.png`), changing every 10 s; that body is marked on its orbit with a ring and a name flag whenever it is on screen. Mercury's orbit is the menu ring; the other eight planets (Venus to Pluto) travel their own rings with their main moons: distances, sizes and speeds follow real data, compressed evenly to fit the screen (see `SolarSystem.java`), with an asteroid belt between Mars and Jupiter (Kirkwood gaps included) and a faint Kuiper belt past Neptune on a plain black star field. After 10 minutes without input it becomes a screensaver: the animation eases down to a slow drift at ~10 fps (less heat) and everything that does not move (stars, sun, rings, frame, text, menu) fades out, leaving only the planets, moons and asteroids. The next button press brings it all straight back. While Settings or an app grid is open the selector, reticle and readout fade out and the sky keeps moving behind the see-through panel (also when the gear is selected). Earth and the Moon are labelled Terra and Luna; Pluto and Charon circle their shared barycentre.
- **Sector view:** a grid of 16:9 cards. Unfocused cards show static art and only the focused card animates, to stay smooth on the box's 1.5 GB of RAM and Mali-450 GPU.
- **Icons:** read live from the installed **Glitch Reflections TV** icon pack (`dev.glitchreflections.tv`): its `appfilter.xml` for app → icon, and `catalog.json` for categories, which become the sectors. No artwork is copied into this app. Apps the pack doesn't cover get generated art in the same style: their own icon and name, a red/cyan channel split and a faded reflection, with a short interference burst and a 2-second hold when focused.
- **Plain Java + Views,** no Compose. Uses `ImageDecoder`/`AnimatedImageDrawable` (minSdk 28). armeabi-v7a.

## Build
GitHub Actions builds on every push to `main` and publishes the APK as the `latest` pre-release.
The signing key comes from repository secrets (`SIGNING_KEYSTORE_B64`, `SIGNING_STORE_PASSWORD`, `SIGNING_KEY_ALIAS`, `SIGNING_KEY_PASSWORD`). Without them, builds use a throwaway debug key, so each update needs an uninstall first.

## Roadmap
- [ ] Live space wallpapers (looping hardware-decoded video behind the chart)
- [ ] Per-app sector override, hide apps, favourites "home system"
- [x] HUD readouts (SoC temperature, RAM)
- [ ] Wi-Fi readout
- [ ] Sound effects, warp transition into a sector

## Settings theme

`settingsoverlay/` builds **Mortal1-SettingsTheme.apk**, a resource overlay for the TV Settings app
(`com.android.tv.settings`). It has no code. It:

- recolours Settings' panels, titles, list text, focused-row highlight, icon circles and switches to the
  launcher's navy and cyan, with the panels ~78% opaque;
- replaces Settings' two-panel window theme so the window is **see-through**: the launcher keeps
  animating (at idle speed) behind it, dimmed 35%;
- switches Settings' list, header and title fonts to the launcher's light Roboto (section headers in
  the HUD's monospace).

Android only accepts an overlay like this when it is preinstalled, so it ships in the firmware
(`/product/overlay`, enabled by `/product/overlay/config/config.xml`); see the Custom-FW repo.
It is built with aapt2 (`settingsoverlay/build.sh`) rather than Gradle, because the window theme must
reference Settings' own styles: `settingsoverlay/stub/` declares just those names with their IDs.
Turn it off with `adb shell cmd overlay disable dev.mortal1.settingsoverlay`.

`scripts/tv_12hour.bat` switches the box to 12-hour time; the launcher clock follows the system setting.

## System tweaks

`systemoverlay/` builds **Mortal1-SystemTweaks.apk**, a static framework overlay shipped in the firmware:
fixed volume (every stream at maximum, volume keys and volume panel do nothing; the TV controls loudness)
and no high-volume warnings. Notifications are silenced and hidden separately, by Do Not Disturb
(priority mode: media and alarms only) and turning off heads-up pop-ups.
