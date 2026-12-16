# NovaType

**Type Beyond Ordinary.**

NovaType is an offline Android keyboard with an iOS 26-inspired Liquid Glass interface. It has English and Bangla typing, bundled wallpapers, gallery wallpapers, and detailed glass controls.

Built on [HeliBoard](https://github.com/Helium314/HeliBoard), so it stays fully offline: no internet permission, no analytics, and nothing you type leaves the phone.

## Highlights

- **Liquid Glass look**: translucent rounded keys, a floating glass toolbar, neon-green action keys, soft reflections and press animations.
- **Floating toolbar**: NovaType mark, English/Bangla language pills, clipboard, emoji, `Aa` and settings, above an optional number row.
- **English QWERTY** and **Bangla** typing with the standard Unijoy layout and an **Avro phonetic (beta)** layout.
- **Six bundled wallpapers**: Emerald Green, Neon AMOLED, Ocean Glass, Purple Crystal, Dark Abstract and Black Minimal.
- **Gallery wallpapers**: import a photo, then set position, zoom, darkness and blur.
- **Glass controls**: glass opacity, key transparency, background blur, key roundness, keyboard height, key spacing, neon glow, animation speed, press animation, ripple and reflections.
- **Typing tools**: suggestions, autocorrect, next-word prediction, personal dictionary, emoji, clipboard history with pinning, long-press symbols, shift/caps, cursor control, vibration and key sounds.
- **Eight settings sections**: Home, Appearance, Wallpapers, Typing, Languages, Preferences, Privacy and About NovaType.
- **Reduced motion**: disables press animations and ripple for users who prefer less movement.

## Install

NovaType is currently built from source. The GitHub Actions workflow **Build debug APK** assembles a debug build:

1. Open the repository's **Actions** tab.
2. Select **Build debug APK** and choose **Run workflow**.
3. Download the `NovaType-debug` artifact when the run finishes.
4. Install the APK, then follow the in-app setup to enable NovaType and choose it as your keyboard.

Requires Android 5.0+. Native glass blur needs Android 12+; older versions fall back to translucent glass.

## Build

```sh
./gradlew :app:assembleDebug
```

The APK is written to `app/build/outputs/apk/debug/NovaType_1.0.0-debug.apk`; the CI artifact is `NovaType-debug`.
For faster local builds without minification use `./gradlew :app:assembleDebugNoMinify`.

Release signing is configured outside the repository with Gradle properties:

```properties
NOVATYPE_STORE_FILE=/path/to/keystore
NOVATYPE_STORE_PASSWORD=…
NOVATYPE_KEY_ALIAS=…
NOVATYPE_KEY_PASSWORD=…
```

The older `GLASSKEY_*` property names are still accepted. Without them a release build is unsigned.

## Languages

- English (US) QWERTY is selected on first launch.
- Bangla (Unijoy) and Bangla (Avro, beta) are enabled alongside it.
- Khipro and the other HeliBoard layouts remain available under **Languages**.
- Avro support covers common phonetic sequences, conjuncts, vowel signs, Bengali digits and punctuation. It is an independent beta implementation and is **not** a complete Avro-compatible engine; see [docs/NOVATYPE_CHANGELOG.md](docs/NOVATYPE_CHANGELOG.md).
- Long-press gives symbols, accented letters and additional Bengali characters.

## Privacy

NovaType is designed to work without a network:

- no keylogging and no collection of typed text;
- no analytics, tracking or advertising SDKs;
- no `INTERNET` permission, so typed content cannot be uploaded;
- suggestions, learning, clipboard history and imported wallpapers stay in local app storage;
- gallery images are copied into app storage only when you pick them.

The in-app **Privacy** page summarises this. You can clear learned data and clipboard history at any time.

## Known limitations

- **Avro is beta.** Common phonetic input works, but full Avro compatibility is not claimed.
- **Wallpaper blur is approximate.** It uses a downsample/upsample pass rather than a native blur, so it is softer and cheaper than a real Gaussian blur.
- **This environment has no Android SDK or device.** The APK has not been built, installed or tested locally; verification is through the GitHub Actions debug build.
- **No AI features.** Suggestions and corrections are local dictionary-based features only.
- The debug APK is a development build, not a signed store release.
- Glass effects vary by Android version and device GPU.

## Credits

- [HeliBoard](https://github.com/Helium314/HeliBoard) and the AOSP / OpenBoard keyboards it is based on
- [Backdrop / AndroidLiquidGlass](https://github.com/Kyant0/AndroidLiquidGlass) for the liquid glass settings components
- [AndroidHiddenApiBypass](https://github.com/LSPosed/AndroidHiddenApiBypass)
- Emoji names from [Unicode CLDR](https://github.com/unicode-org/cldr-json)
- Fonts: [Inter](https://github.com/rsms/inter), Golos Text, Onest, Noto Sans (SIL OFL 1.1)
- NovaType icon, toolbar mark and the six bundled wallpapers are original artwork created for this project (GPL-3.0-only)

The full list with licenses is in the app under **Settings → About NovaType** and in [docs/third-party.md](docs/third-party.md).

NovaType is developed by **Ahamed Rahim** with AI assistance. Please report NovaType issues here, not to HeliBoard.

## License

GPL-3.0-only, same as HeliBoard. See [LICENSE](LICENSE).

iOS is a trademark of Apple Inc. NovaType is not affiliated with Apple.
