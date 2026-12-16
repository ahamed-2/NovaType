# NovaType — Project Audit (Phase 1)

Date: 2026-12-16
Branch: `novatype-development`
Baseline commit: `4128be2 Baseline: Glasskey source before NovaType rebrand`
Untouched backup: `../glasskey-main-original-backup-2026-12-16`

This document records what exists before the NovaType rework. It is intentionally written before the rebrand so later changes can be compared against a known state.

## 1. Project at a glance

- Android keyboard application derived from HeliBoard/OpenBoard/AOSP. Kotlin + Java, Gradle Kotlin DSL, Compose for settings, view system for the keyboard itself.
- Kotlin/Java package namespace: `helium314.keyboard.latin` (kept unchanged to avoid a risky package refactor).
- Current application ID: `io.github.r415uk3.glasskey` (`io.github.r415uk3.glasskey.debug` for debug variants).
- One `app` module. `minSdk 21`, `compileSdk/targetSdk 37`, NDK 28, four ABIs, bundled native dictionary/JNI code.
- Existing UI is already a substantial iOS-style redesign: iOS keyboard style, translucent key drawables, rounded panel, platform background blur (`IosBlur`), iOS settings navigation, iOS setup flow, iOS emoji/keyboard chrome, Khipro Bangla combiner.

## 2. What must be preserved

- `InputMethodService` lifecycle and text input: `LatinIME.java`, `InputLogic`, `RichInputConnection`, composing text, suggestions, autocorrect.
- Layout parser and keyboard geometry: `KeyboardBuilder`, `KeyboardParser`, Floris layouts in `app/src/main/assets/layouts`.
- Input switching: subtype handling, globe controller/cycle, space-bar language switch, per-app language.
- Clipboard history, pinned clips, clipboard content provider, file clips.
- Emoji palettes, emoji search, recents, categories.
- Dictionaries: bundled `.dict` assets, user history, personal dictionary, contacts/apps dictionaries.
- Native libraries and NDK build (`app/src/main/jni`, `externalNativeBuild`).
- Existing preferences/backup/restore format where possible.

## 3. Keyboard UI pipeline

- `KeyboardSwitcher.onCreateInputView()` inflates `R.layout.input_view` -> `main_keyboard_frame.xml`.
- `main_keyboard_frame.xml` currently contains:
  - `strip_container` (suggestion strip / emoji tabs / clipboard strip),
  - `KeyboardWrapperView` with `MainKeyboardView`, emoji palettes and clipboard history,
  - hidden one-handed controls,
  - `ios_bottom_bar` (currently hidden; globe/mic under the keys).
- `KeyboardView.onDrawKeyboard()` draws the keyboard background and each key; `onDrawKeyBackground()` draws the selected key drawable; `onDrawKeyTopVisuals()` draws labels/icons.
- `MainKeyboardView` adds iOS-specific space-bar language badge and trackpad behaviour.
- Key colours come from `Colors` (`DefaultColors` for named themes, `DynamicColors` for Material You, `AllColors` for user themes).
- iOS style is `KeyboardTheme.STYLE_IOS`, theme id `THEME_ID_IOS_BASE`, resources in `values/themes-ios-base.xml`.
- `Settings.readUserBackgroundImage()` loads a user image from app files (`custom_background_image[_landscape][_night]`) and caches four drawables. `DefaultColors`/`AllColors` turn it into the keyboard panel background.
- `IosBlur` applies platform cross-window blur on Android 12+ using a hidden API bypass. It is optional and fails gracefully.
- Bottom inset/height handling: `IosBottomBar`, `KeyboardWrapperView`, `LatinIME.onComputeInsets`.

## 4. Visual gaps against the reference

Reference: `design-reference/NovaType-Liquid-Glass-Reference.png` (emerald floral wallpaper, floating glass toolbar, NovaType mark, EN + অ pills, clipboard/emoji/Aa/gear, number row, very translucent rounded keys, neon-green Enter, bottom `?123 , globe space mic enter`).

Current state differs in these ways:
- No floating toolbar above the keys. The suggestion strip is the only top chrome.
- No NovaType logo in the keyboard.
- Keys are white/light translucent but not convincingly liquid glass: no gradient highlight, no fine rim, no depth.
- iOS accent is blue `#0088FF`, not neon green.
- No bundled wallpaper picker. Only a generic custom-image preference exists (no crop/position UI, no bundled presets).
- No glass tuning preferences (opacity, radius, blur, reflections, glow, animation speed, etc.).
- Settings pages are iOS-style but still use Glasskey branding and have no dedicated Wallpapers / Privacy sections.
- App icon is the old glass-key/lens artwork, not the NovaType mark.
- Defaults enable Russian/English/Kazakh; no Bangla out of the box.
- No Avro phonetic option (Khipro exists).

## 5. Bangla assets

- `method.xml` already defines Bengali subtypes: Unijoy, Akkhor, Probhat, InScript, Baishakhi and Khipro.
- `BnKhiproCombiner` parses `assets/bn-khipro.mim` at runtime and is wired in `CombinerChain` via `CombiningRules=bn_khipro`.
- Khipro uses `MAIN:qwerty|FUNCTIONAL:functional_keys_khipro`, so it is an ASCII-capable phonetic-style layout.
- There is a bundled `main_bn.dict` and Bangla emoji search data.
- No Avro engine is present. Avro must be added as a separate combiner/subtype and described as beta/common-sequence support, not "full Avro".

## 6. Settings architecture

- Compose settings with iOS navigation: `SettingsActivity` -> `IosSettingsNavHost` -> screens in `settings/ios/screens`.
- Main page currently: Keyboards, Text Replacement, Appearance, all-keyboard switches, feedback, About.
- Appearance page: theme (system/light/dark), font, number row, background blur.
- About: app header, version, source link (`https://github.com/r415uk3/glasskey`), licences.
- Setup wizard uses the same brand strings and icon.
- Legacy `settings/screens/*` still contains HeliBoard screens and preference definitions; many remain reachable from search/advanced paths.
- `SettingsContainer` and `SettingsActivity.settingsContainer` are the searchable preference source.

## 7. Build and CI

- `app/build.gradle.kts`: release signing read from `GLASSKEY_*` Gradle properties; debug is minified and has `.debug` suffix; output is `Glasskey_<version>-<buildType>.apk`.
- `debug` and `debugNoMinify` override provider authorities and IME strings.
- `.github/workflows/build-debug-apk.yml` is manual (`workflow_dispatch`), JDK 17, runs `./gradlew assembleDebug`, uploads `app/build/outputs/apk/debug/*-debug*.apk` as `HeliBoard-debug`.
- No local Android SDK in this environment. All build verification must be source/static locally and GitHub Actions remotely.

## 8. Privacy and permissions

- No `INTERNET` permission in the manifest.
- Permissions: user dictionary read/write, boot completed, vibrate, contacts (optional dictionary feature).
- Clipboard history is stored locally; file clips use a `FileProvider`.
- No analytics/tracking SDK found. No network client dependency is used by the app.
- Privacy text exists in setup but there is no dedicated Privacy settings page.

## 9. Tests

- Robolectric/JVM unit tests cover iOS defaults, geometry, layouts, settings data, nav rendering, emoji, clipboard strip, etc.
- `RebrandTest` currently asserts the old application ID and the Glasskey IME name.
- `IosAboutScreenTest` asserts the old source URL and a "Glasskey" licence row.
- `IosDefaultsTest` asserts RU/EN/KK defaults; this must change with the new default languages.

## 10. Risks and mitigations

| Risk | Mitigation |
| --- | --- |
| Package refactor breaks JNI/reflection/resources | Keep `helium314.keyboard.latin` namespace; change only application ID/branding. |
| New application ID collides with installed old app | New ID `com.novatype.keyboard` installs alongside Glasskey. Provider authorities changed too. |
| Glass rendering costs too much on low-end phones | Draw simple cached gradients/lines; no per-frame bitmap blur; honour "reduced motion" and performance options. |
| Platform blur hidden API changes | Keep existing best-effort `IosBlur` fallback; never crash when unavailable. |
| Wallpaper bitmaps inflate APK | Bundle compressed JPEGs at moderate resolution; copy/scale for screen. |
| Custom gallery images are huge | Decode with `inSampleSize`, cap dimensions, cache processed result. |
| Bangla Avro overpromise | Label "Avro (beta)" and document supported common sequences; keep Khipro and standard layouts. |
| Settings additions break navigation/search | Add routes/screens alongside existing ones and register new preference keys. |
| Tests assert old branding | Update tests in the same small commits as the branding changes. |
| No local build | Do not claim APK success. Run static checks, then use GitHub Actions. |

## 11. Planned change map

- `app/build.gradle.kts`: application ID, version name, output name, signing property names (with backward-compatible fallback).
- `AndroidManifest.xml` + all variant `clip_provider.xml`/`gesture_data.xml`: new authorities.
- `values/donottranslate.xml`, `strings.xml`, `strings-ios-settings.xml`, debug strings: NovaType name/tagline/developer.
- `KeyboardView`, `MainKeyboardView`, `Colors`, `themes-ios-base.xml`, drawables: liquid-glass keys, neon accent, glass background.
- New `NovaToolbarView` + `nova_toolbar.xml`: floating top toolbar.
- New `NovaWallpaper`/wallpaper preference + six bundled JPEGs + gallery import/crop/position/dim/blur.
- `Defaults.kt`, `method.xml`, `CombinerChain.kt`, new `BnAvroCombiner.kt`: English + Bangla defaults and Avro beta.
- `settings/ios/*`: Wallpapers, Typing, Languages, Preferences, Privacy screens and About/Setup branding.
- `RebrandTest`, `IosAboutScreenTest`, `IosDefaultsTest`, new tests.
- `.github/workflows/build-debug-apk.yml`, README, build/limitations/attribution docs.

## 12. Definition of done for this pass

1. Source tree consistently branded NovaType; namespace preserved.
2. Reference-inspired glass toolbar/keys present and bound to real actions.
3. Six bundled wallpapers + gallery image with crop/position, dim and blur controls.
4. English + Bangla standard + Bangla Avro beta + Khipro selectable; Bangla text path exercised by unit tests where possible.
5. Settings sections Home/Appearance/Wallpapers/Typing/Languages/Preferences/Privacy/About.
6. No new network permission or tracking.
7. Workflow produces `NovaType-debug`; docs state build is unverified until CI runs.
