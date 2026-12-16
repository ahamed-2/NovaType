# NovaType Changelog

All notable changes to the NovaType fork are recorded here.
This project is based on Glasskey / HeliBoard (GPL-3.0-only).

## [Unreleased] — NovaType 1.0

### Added
- NovaType branding: name, tagline "Type Beyond Ordinary.", developer Ahamed Rahim.
- Liquid Glass keyboard toolbar with NovaType mark, language pills, clipboard, emoji, Aa and settings actions.
- Liquid-glass key rendering with translucent fill, top reflection, hairline rim and neon-green action key.
- Six bundled wallpapers: Emerald Green, Neon AMOLED, Ocean Glass, Purple Crystal, Dark Abstract, Black Minimal.
- Gallery wallpaper import with crop, position, dim and blur controls.
- Glass customisation settings: opacity, key transparency, background blur, key roundness, keyboard height, key spacing, neon glow, animation speed, press animation, ripple, reflections.
- Bangla Avro phonetic (beta) subtype alongside existing Bangla layouts and Khipro.
- Dedicated settings sections: Home, Appearance, Wallpapers, Typing, Languages, Preferences, Privacy, About NovaType.
- Privacy page documenting offline behaviour.

### Changed
- Application ID: `com.novatype.keyboard` (debug: `com.novatype.keyboard.debug`).
- Clipboard and gesture-data provider authorities now use the NovaType ID.
- Default languages: English (US), Bangla (Unijoy) and Bangla (Avro, beta); English is selected on first launch.
- Keyboard accent changed from iOS blue to NovaType neon green.
- Settings tint, setup flow, About, launcher label and icon updated to NovaType.
- Debug APK workflow uploads `NovaType-debug` and builds `NovaType_<version>-debug.apk`.

### Preserved
- Kotlin/Java namespace `helium314.keyboard.latin` to avoid a risky refactor.
- Existing input service, dictionaries, native libraries, emoji, clipboard, suggestions, autocorrect.
- Offline operation: no Internet permission and no analytics.

### Notes
- Avro support covers common phonetic sequences; it is not claimed to be fully compatible with every Avro rule.
- APK build/install has not been performed locally in this environment; GitHub Actions is the build path.
