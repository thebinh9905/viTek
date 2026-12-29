<div align="center">

<img src="assets/store/hero-en.png" alt="viTek's owl mascot beside the words Vietnamese typing, done right" width="100%">

# viTek

**An open-source Vietnamese input method that runs entirely on your device.**

[Install](#install) · [Features](#features) · [Docs](docs/README.md) · [Privacy](PRIVACY.md) · [Tiếng Việt](README.md)

</div>

viTek recognises Telex and VNI word by word, leaves English and code alone, and needs no special permission to type. It works on macOS, iPhone and iPad; the Linux, Windows and Android versions are experimental.

<img src="assets/store/gallery-1.png" alt="Three app images in Vietnamese: accurate typing, Telex and VNI together, English words left as they are" width="100%">

<img src="assets/store/gallery-2.png" alt="Three app images in Vietnamese: text tools while you type, one-handed typing, no Full Access needed" width="100%">

## What you type, what you get

| You type | viTek writes |
|---|---|
| `vieetj` or `vie65t` | việt |
| `tieegns` (keys swapped at speed) | tiếng |
| `reset server userName github.com` | reset server userName github.com |
| `=45k*12` | the result in digits and in words |

## Features

- **Telex and VNI at once.** No need to pick a method first. Choose new-style (hoà) or old-style (hòa) tone placement.
- **English stays English.** Over 300 common words, `camelCase`, `snake_case`, URLs and emails are protected. On macOS, viTek remembers `VI/EN` for each app.
- **Suggestions when you want them.** They are off by default. Turned on, viTek predicts whole phrases (`cơ sở` → `dữ liệu`), accepted with <kbd>Tab</kbd> on macOS.
- **Offline text tools.** Add punctuation, fix spelling, expand teencode, restore diacritics, convert VNI/TCVN3 to Unicode.
- **Shortcuts and clipboard.** Macros with date, time and cursor position; clipboard history opens with <kbd>⌃⌥V</kbd> on macOS.
- **A keyboard that fits your hands.** One-handed, split, and flick-down numbers and symbols on iPhone and iPad.

<img src="assets/store/macos.png" alt="viTek's settings window, clipboard history and suggestion bar on macOS" width="100%">

## Private by design

What you type is processed on your device. On macOS, viTek does not need Accessibility access to type. On iPhone and iPad, the keyboard does not ask for Full Access. On Android, the app declares no Internet permission. iCloud sync is off by default. Read the [privacy policy](PRIVACY.md).

## Install

| Platform | Status | Guide |
|---|---|---|
| macOS 14 or later, Apple Silicon | Usable | [Install on macOS](docs/INSTALL.md) |
| iOS and iPadOS 26 or later | Usable, build with Xcode | [Build and publish](docs/APPSTORE.md) |
| Linux (Wayland, X11) | Experimental | [Fcitx5](Apps/linux/fcitx5-vitek/README.md) · [IBus](Apps/linux/ibus-vitek/README.md) |
| Windows 10 and 11 | Experimental | [Windows](Apps/windows/vitek-tsf/README.md) |
| Android 15 and 16 | Experimental | [Android](Apps/android/README.md) |

Quick install on macOS from source (needs Xcode 26 or later and XcodeGen):

```sh
git clone https://github.com/thebinh9905/viTek.git
cd viTek
CONFIGURATION=Release scripts/install_dev.sh
```

Then choose **viTek** from the `🌐` input menu and try typing `vieetj`. The DMG and Homebrew versions will be on the [Releases](https://github.com/thebinh9905/viTek/releases) page from the first release.

## For developers

viTek has two cores with the same behaviour: Swift 6 for Apple platforms, and Rust with no external crates for Linux, Windows and Android. Both must give the same results on the 1,116 cases in [`spec/test-vectors.json`](spec/test-vectors.json).

```sh
swift test                                           # Swift core
swift run vitek-spec --check spec/test-vectors.json  # Shared spec
scripts/verify_rust_c_abi.sh                         # Rust core and C ABI
```

[Architecture](docs/ARCHITECTURE.md) · [Typing rules](docs/ENGINE.md) · [Roadmap](docs/ROADMAP.md) · [Contributing](CONTRIBUTING.md) · [Security](SECURITY.md) · [Data sources](SOURCES.md) · [Changelog](CHANGELOG.md)

## License

[MIT](LICENSE) © 2026 Binh Luong and viTek contributors.
