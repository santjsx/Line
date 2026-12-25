<div align="center">
  <img src="docs/assets/logo.png" alt="Line logo" width="88" />
  <h1>Line</h1>
  <p>A native Android dialer with custom contact posters and a distinctive Vice City-inspired interface.</p>
  <p>
    <a href="https://get-line.pages.dev">Website</a> ·
    <a href="https://github.com/santjsx/Line/releases/download/v1.0.17/Line-v1.0.17.apk">Download APK (v1.0.17)</a> ·
    <a href="https://github.com/santjsx/Line/releases/tag/v1.0.17">Release notes</a>
  </p>
</div>

<p align="center">
  <img src="docs/assets/screenshots/recent.webp" alt="Recent calls screen" width="205" />
  <img src="docs/assets/screenshots/dialpad.webp" alt="Dialpad with T9 search" width="205" />
  <img src="docs/assets/screenshots/incoming.webp" alt="Incoming call screen" width="205" />
  <img src="docs/assets/screenshots/calling.webp" alt="Active call screen" width="205" />
</p>

## What's new in v1.0.17

More reliable locked incoming calls when interrupted by pocket mode or screen-off guards (such as on OnePlus OxygenOS), keeping the full-screen intent active until the call screen is visible. Also includes the realigned **Slide to answer** control with theme gradient text from v1.0.16.

[Try all 49 combinations on the website](https://get-line.pages.dev/#themes)

## Themes

Choose **Settings → Theme** to change the dialer, splash screen, and launcher colors. GTA VI is the default. The other six themes pair true-black backgrounds with gradient accents.

![GTA VI, OLED – Gradient, Arctic Glow, Cherry Mist, Sunset Core, Violet Haze, Midnight Shift](docs/assets/screenshots/themes.png)

## App icon shapes

Go to **Settings → App icon shape**, preview a shape, and tap **Apply**. Your selection stays in place when you switch themes. The icons below use Arctic Glow. Your launcher may adjust the outer edge.

![System default, Circle, Rounded square, Squircle, Teardrop, Hexagon, Rounded hexagon](docs/assets/screenshots/icon-shapes.png)

## Features

- Native Android calling with dual-SIM routing, hold/merge/swap, audio switching, and lock-screen handling
- Personalized photo and gradient contact posters with automatic text contrast adaptation
- Fast call log grouping, Unicode-aware T9 search, favorites cards, and speed dial
- On-device call screening combining system blocklists and trusted contact rules
- GTA VI, OLED – Gradient, and five more OLED themes with matching launcher icons and splash screens

Kotlin · Jetpack Compose · Android Telecom · Material 3

See [Development](docs/development.md), [Architecture](docs/architecture.md), [Iconography](docs/iconography.md), and [Third-Party Notices](THIRD_PARTY_NOTICES.md). Line is an independent clean-room project with no open-source project license granted unless stated otherwise.
