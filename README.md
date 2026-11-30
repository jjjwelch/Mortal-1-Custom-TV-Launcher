# Mortal-1 Custom TV Launcher

A sci-fi **star-map** home screen for the Mortal-1 (RK3518) Android TV box running the
[custom firmware](https://github.com/jjjwelch/Mortal-1-Android-TV-Box-RK3528-3518-Custom-FW).

- **Nav chart:** a drifting starfield. Your apps are grouped into **sectors** laid out on a spiral. Move between sectors with the D-pad and press OK to enter one.
- **Sector view:** a grid of 16:9 cards. Unfocused cards show static art and only the focused card animates, to stay smooth on the box's 1.5 GB of RAM and Mali-450 GPU.
- **Icons:** read live from the installed **Glitch Reflections TV** icon pack (`dev.glitchreflections.tv`): its `appfilter.xml` for app → icon, and `catalog.json` for categories, which become the sectors. No artwork is copied into this app. Apps without a glitch icon fall back to their own TV banner or icon.
- **Plain Java + Views,** no Compose. Uses `ImageDecoder`/`AnimatedImageDrawable` (minSdk 28). armeabi-v7a.

## Build
GitHub Actions builds on every push to `main` and publishes the APK as the `latest` pre-release.
The signing key comes from repository secrets (`SIGNING_KEYSTORE_B64`, `SIGNING_STORE_PASSWORD`, `SIGNING_KEY_ALIAS`, `SIGNING_KEY_PASSWORD`). Without them, builds use a throwaway debug key, so each update needs an uninstall first.

## Roadmap
- [ ] Live space wallpapers (looping hardware-decoded video behind the chart)
- [ ] Per-app sector override, hide apps, favourites "home system"
- [ ] HUD readouts (Wi-Fi, SoC temperature, RAM)
- [ ] Sound effects, warp transition into a sector
