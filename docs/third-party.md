# Third-party assets and attribution

NovaType is a fork of Glasskey / HeliBoard. On top of everything HeliBoard ships (see README.md and LICENSE):

| Asset | Source | License |
|---|---|---|
| `app/src/main/assets/dicts/main_kk.dict` | `main_kk__experimental.dict` from https://codeberg.org/Helium314/aosp-dictionaries | as stated in that repository |
| `app/src/main/assets/dicts/main_bn.dict` | `main_bn.dict` from https://codeberg.org/Helium314/aosp-dictionaries | as stated in that repository |
| `app/src/main/res/font/inter_regular.ttf` | Inter 4.1, https://github.com/rsms/inter | SIL OFL 1.1 (`assets/licenses/inter-OFL.txt`) |
| `app/src/main/res/font/golos_text_regular.ttf` | Golos Text, https://github.com/google/fonts/tree/main/ofl/golostext | SIL OFL 1.1 (`assets/licenses/golos_text-OFL.txt`) |
| `app/src/main/res/font/onest_regular.ttf` | Onest, https://github.com/google/fonts/tree/main/ofl/onest | SIL OFL 1.1 (`assets/licenses/onest-OFL.txt`) |
| `app/src/main/res/font/noto_sans_regular.ttf` | Noto Sans, https://github.com/google/fonts/tree/main/ofl/notosans | SIL OFL 1.1 (`assets/licenses/noto_sans-OFL.txt`) |
| `app/src/main/assets/emoji_search/<lang>.txt` (74 languages) | emoji names and keywords from Unicode CLDR annotations (incl. derived), https://github.com/unicode-org/cldr-json | Unicode License v3 (`assets/licenses/cldr-unicode-LICENSE.txt`) |

Fonts are static Regular instances subset to Latin + Cyrillic + punctuation + currency signs by `tools/fonts/make_fonts.py`
(needs `fonttools`), which also checks that every Kazakh letter and ₸ is present.
Emoji search files are made by `tools/emoji/make_emoji_search.py` from the CLDR JSON files (see its docstring).

## NovaType original assets

These files were created for NovaType and are licensed GPL-3.0-only with the rest of the app:

| Asset | Notes |
|---|---|
| `design-reference/novatype-icon.svg`, `design-reference/novatype-icon-1024.png` | NovaType launcher icon source and 1024 px export. |
| `design-reference/wallpapers/*.svg`, `app/src/main/res/drawable-nodpi/nova_wallpaper_*.jpg` | Six bundled wallpapers (Emerald Green, Neon AMOLED, Ocean Glass, Purple Crystal, Dark Abstract, Black Minimal). The SVGs are the editable sources; the JPEGs are the bundled Android drawables. |
| `app/src/main/res/drawable/ic_nova_logo.xml`, `ic_nova_clipboard.xml`, `ic_nova_settings.xml`, `nova_icon_background.xml`, `nova_lang_pill_*.xml` | Toolbar mark, action icons and glass pill backgrounds. |

No third-party wallpaper photography is included. The reference image in `design-reference/` is a design brief, not a bundled asset.

| Library | Source | License |
|---|---|---|
| `org.lsposed.hiddenapibypass:hiddenapibypass` | https://github.com/LSPosed/AndroidHiddenApiBypass | Apache-2.0 |
| `io.github.kyant0:backdrop` 1.0.1 | https://github.com/Kyant0/AndroidLiquidGlass | Apache-2.0 |
| AndroidLiquidGlass catalog components (LiquidToggle, LiquidButton, DampedDragAnimation, InteractiveHighlight) @65ab177, ported to `app/src/main/java/helium314/keyboard/settings/ios/liquid/` | https://github.com/Kyant0/AndroidLiquidGlass (`catalog/`), Copyright Kyant | Apache-2.0 |

HiddenApiBypass exempts exactly two platform classes (`ViewRootImpl`, `BackgroundBlurDrawable`) so the iOS style can blur
only what is behind the keyboard panel (`latin/ios/IosBlur.kt`). Without it Android 16 blocks that API; the panel then
stays opaque. This is fine for a GitHub release; Google Play discourages non-SDK interfaces.

Backdrop draws the Liquid Glass of the settings screens (`settings/ios/IosGlass.kt` and the ported catalog components in
`settings/ios/liquid/`, the only files that import it): lens refraction on Android 13+, blur on Android 12, a plain
translucent fill below. The switches and the glass buttons are the library author's own LiquidToggle / LiquidButton from
the catalog app (the published artifact has no components); each ported file's header lists what was changed. 1.0.1 is the newest release built
against Compose foundation 1.9.x (1.0.2+ needs 1.10, which the minSdk 21 Compose BOM 2025.11.01 does not provide).
