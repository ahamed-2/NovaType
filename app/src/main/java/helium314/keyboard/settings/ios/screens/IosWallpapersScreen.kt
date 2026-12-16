// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.settings.ios.screens

import android.app.Activity
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.edit
import helium314.keyboard.latin.R
import helium314.keyboard.latin.common.FileUtils
import helium314.keyboard.latin.ios.NovaWallpaper
import helium314.keyboard.latin.settings.Defaults
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.utils.IntentUtils
import helium314.keyboard.latin.utils.prefs
import helium314.keyboard.settings.ios.IosRoute
import helium314.keyboard.settings.ios.IosRow
import helium314.keyboard.settings.ios.IosRowIcon
import helium314.keyboard.settings.ios.IosScreen
import helium314.keyboard.settings.ios.LocalIosColors
import helium314.keyboard.settings.ios.iosGroup
import helium314.keyboard.settings.ios.rememberPrefsVersion
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.roundToInt

private val wallpaperTitles = mapOf(
    "emerald" to R.string.nova_wallpaper_emerald,
    "neon" to R.string.nova_wallpaper_neon,
    "ocean" to R.string.nova_wallpaper_ocean,
    "purple" to R.string.nova_wallpaper_purple,
    "dark" to R.string.nova_wallpaper_abstract,
    "black" to R.string.nova_wallpaper_black,
)

@Composable
fun IosWallpapersScreen(onBack: () -> Unit, navigate: (String) -> Unit) {
    val ctx = LocalContext.current
    val prefs = ctx.prefs()
    val version = rememberPrefsVersion()
    val selected = remember(version) {
        prefs.getString(Settings.PREF_NOVA_WALLPAPER, Defaults.PREF_NOVA_WALLPAPER) ?: Defaults.PREF_NOVA_WALLPAPER
    }
    val dim = remember(version) { prefs.getFloat(Settings.PREF_NOVA_WALLPAPER_DIM, Defaults.PREF_NOVA_WALLPAPER_DIM) }
    val blur = remember(version) { prefs.getFloat(Settings.PREF_NOVA_WALLPAPER_BLUR, Defaults.PREF_NOVA_WALLPAPER_BLUR) }
    val galleryFile = remember(version, selected) { Settings.getCustomBackgroundFile(ctx, false, false) }
    val scope = rememberCoroutineScope()
    var importFailed by rememberSaveable { mutableStateOf(false) }

    fun choose(wallpaper: String) {
        prefs.edit { putString(Settings.PREF_NOVA_WALLPAPER, wallpaper) }
        Settings.clearCachedBackgroundImages()
        iosReloadKeyboard()
    }

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode != Activity.RESULT_OK) return@rememberLauncherForActivityResult
        val uri = result.data?.data ?: return@rememberLauncherForActivityResult
        scope.launch(Dispatchers.IO) {
            val copied = runCatching {
                val target = Settings.getCustomBackgroundFile(ctx, false, false)
                // copy beside the target first, so a failed import cannot destroy a working wallpaper
                val temp = File(target.parentFile, target.name + ".tmp")
                temp.delete()
                try {
                    FileUtils.copyContentUriToNewFile(uri, ctx, temp)
                    if (!NovaWallpaper.isDecodableImage(temp)) return@runCatching false
                    if (!temp.renameTo(target)) {
                        temp.copyTo(target, overwrite = true)
                        temp.delete()
                    }
                    true
                } finally {
                    temp.delete()
                }
            }.getOrDefault(false)
            withContext(Dispatchers.Main) {
                if (copied) {
                    importFailed = false
                    choose(NovaWallpaper.KEY_GALLERY)
                } else {
                    importFailed = true
                }
            }
        }
    }
    val pickIntent = remember {
        IntentUtils.getResolvableTypeIntent(ctx, "image/*").setAction(Intent.ACTION_OPEN_DOCUMENT)
    }

    fun pickFromGallery() {
        importFailed = false
        launcher.launch(pickIntent)
    }

    val headerPosition = stringResource(R.string.nova_wallpaper_position).uppercase()
    val headerGlass = stringResource(R.string.nova_glass).uppercase()
    val footer = stringResource(R.string.nova_wallpapers_footer)
    val galleryFooter = stringResource(R.string.nova_wallpaper_gallery_footer)
    val noneFooter = stringResource(R.string.nova_wallpaper_none_footer)
    val importFailedFooter = stringResource(R.string.nova_wallpaper_import_failed)
    val darknessSummary = stringResource(R.string.nova_wallpaper_darkness_summary)
    val zoomSummary = stringResource(R.string.nova_wallpaper_zoom_summary)

    IosScreen(stringResource(R.string.nova_wallpapers), onBack) {
        item {
            WallpaperPreview(selected, dim, blur, galleryFile, version, Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
        }
        iosGroup(rows = listOf {
            WallpaperPicker(selected, dim, galleryFile, version, onSelect = ::choose, onGallery = ::pickFromGallery)
        })
        iosGroup(footer = if (importFailed) importFailedFooter else galleryFooter, rows = listOf {
            IosRow(
                stringResource(R.string.nova_wallpaper_gallery),
                icon = IosRowIcon(Color(0xFF30B0C7), text = "＋"),
                onClick = ::pickFromGallery,
            )
        },)
        if (selected == NovaWallpaper.KEY_NONE) {
            iosGroup(footer = noneFooter, rows = emptyList())
        }
        if (galleryFile.isFile) {
            iosGroup(rows = listOf {
                IosRow(
                    stringResource(R.string.nova_wallpaper_delete),
                    titleColor = Color(0xFFFF3B30),
                    onClick = {
                        NovaWallpaper.deleteGalleryFiles(ctx)
                        Settings.clearCachedBackgroundImages()
                        choose(NovaWallpaper.KEY_NONE)
                    },
                )
            })
        }
        iosGroup(footer = darknessSummary, rows = listOf {
            NovaSliderRow(
                revision = version,
                title = stringResource(R.string.nova_wallpaper_darkness),
                prefKey = Settings.PREF_NOVA_WALLPAPER_DIM,
                defaultValue = Defaults.PREF_NOVA_WALLPAPER_DIM,
                valueRange = 0f..0.75f,
                percent = true,
            )
        },)
        iosGroup(rows = listOf {
            NovaSliderRow(
                revision = version,
                title = stringResource(R.string.nova_wallpaper_blur),
                prefKey = Settings.PREF_NOVA_WALLPAPER_BLUR,
                defaultValue = Defaults.PREF_NOVA_WALLPAPER_BLUR,
                valueRange = 0f..1f,
                percent = true,
            )
        },)
        if (selected == NovaWallpaper.KEY_GALLERY) {
            iosGroup(header = headerPosition, rows = listOf {
                NovaSliderRow(
                    revision = version,
                    title = stringResource(R.string.nova_wallpaper_position) + " X",
                    prefKey = Settings.PREF_NOVA_WALLPAPER_OFFSET_X,
                    defaultValue = Defaults.PREF_NOVA_WALLPAPER_OFFSET_X,
                    valueRange = 0f..1f,
                    percent = true,
                )
            },)
            iosGroup(rows = listOf {
                NovaSliderRow(
                    revision = version,
                    title = stringResource(R.string.nova_wallpaper_position) + " Y",
                    prefKey = Settings.PREF_NOVA_WALLPAPER_OFFSET_Y,
                    defaultValue = Defaults.PREF_NOVA_WALLPAPER_OFFSET_Y,
                    valueRange = 0f..1f,
                    percent = true,
                )
            },)
            iosGroup(footer = zoomSummary, rows = listOf {
                NovaSliderRow(
                    revision = version,
                    title = stringResource(R.string.nova_wallpaper_zoom),
                    prefKey = Settings.PREF_NOVA_WALLPAPER_ZOOM,
                    defaultValue = Defaults.PREF_NOVA_WALLPAPER_ZOOM,
                    valueRange = 1f..2f,
                    percent = false,
                )
            },)
        }
        if (selected != NovaWallpaper.KEY_NONE) {
            iosGroup(header = headerGlass, footer = footer, rows = listOf {
                IosRow(
                    stringResource(R.string.nova_glass),
                    value = stringResource(R.string.ios_appearance),
                    onClick = { navigate(IosRoute.Appearance) },
                )
            })
        }
    }
}

@Composable
private fun WallpaperPreview(
    selected: String,
    dim: Float,
    blur: Float,
    galleryFile: File,
    revision: Int,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val shape = RoundedCornerShape(26.dp)
    BoxWithConstraints(
        modifier.fillMaxWidth().height(190.dp).clip(shape).background(Color(0xFF101312)),
    ) {
        val widthPx = constraints.maxWidth
        val heightPx = constraints.maxHeight
        val decoded = remember(selected, revision, galleryFile.lastModified(), widthPx, heightPx) {
            runCatching { NovaWallpaper.decodePreview(context, selected, widthPx, heightPx) }.getOrNull()
        }
        val bitmap = remember(decoded, blur) {
            decoded?.let { source ->
                runCatching { NovaWallpaper.blurPreview(source, blur).asImageBitmap() }.getOrNull()
            }
        }
        if (bitmap != null) {
            Image(
                bitmap,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
        } else {
            Box(Modifier.fillMaxSize().background(Brush.linearGradient(listOf(Color(0xFF11241B), Color(0xFF050807)))))
        }
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = dim.coerceIn(0f, 0.85f))))
        // a hint of the floating glass keys drawn by the keyboard itself
        Row(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(horizontal = 18.dp, vertical = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            repeat(9) {
                Box(
                    Modifier.weight(1f).height(26.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color.White.copy(alpha = 0.16f))
                        .border(0.6.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(8.dp))
                )
            }
            Box(
                Modifier.weight(1.2f).height(26.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0xFF3CFF6B).copy(alpha = 0.9f))
            )
        }
    }
}

@Composable
private fun WallpaperPicker(
    selected: String,
    dim: Float,
    galleryFile: File,
    revision: Int,
    onSelect: (String) -> Unit,
    onGallery: () -> Unit,
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val thumbWidth = with(density) { 96.dp.roundToPx() }
    val thumbHeight = with(density) { 156.dp.roundToPx() }
    val bundled = remember(thumbWidth, thumbHeight) {
        NovaWallpaper.BUNDLED_IDS.associateWith { id ->
            runCatching { NovaWallpaper.decodePreview(context, id, thumbWidth, thumbHeight)?.asImageBitmap() }.getOrNull()
        }
    }
    val galleryBitmap = remember(revision, galleryFile.lastModified(), thumbWidth, thumbHeight) {
        runCatching {
            NovaWallpaper.decodePreview(context, NovaWallpaper.KEY_GALLERY, thumbWidth, thumbHeight)?.asImageBitmap()
        }.getOrNull()
    }
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        NovaWallpaper.BUNDLED_IDS.forEach { id ->
            val image = bundled[id]
            WallpaperTile(
                title = stringResource(wallpaperTitles.getValue(id)),
                selected = selected == id,
                dim = dim,
                image = {
                    if (image != null) Image(image, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                    else Box(Modifier.fillMaxSize().background(Brush.linearGradient(listOf(Color(0xFF1D3A2A), Color(0xFF061009)))))
                },
                onClick = { onSelect(id) },
            )
        }
        WallpaperTile(
            title = stringResource(R.string.nova_wallpaper_gallery),
            selected = selected == NovaWallpaper.KEY_GALLERY,
            dim = dim,
            image = {
                if (galleryBitmap != null) Image(galleryBitmap, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                else Box(Modifier.fillMaxSize().background(Brush.linearGradient(listOf(Color(0xFF2C5364), Color(0xFF0F2027))))) {
                    BasicText("＋", Modifier.align(Alignment.Center), style = TextStyle(color = Color.White.copy(alpha = 0.8f), fontSize = 30.sp))
                }
            },
            onClick = { if (galleryFile.isFile) onSelect(NovaWallpaper.KEY_GALLERY) else onGallery() },
        )
        WallpaperTile(
            title = stringResource(R.string.nova_wallpaper_none),
            selected = selected == NovaWallpaper.KEY_NONE,
            dim = 0f,
            image = { Box(Modifier.fillMaxSize().background(Brush.linearGradient(listOf(Color(0xFF1D1F22), Color(0xFF08090A))))) },
            onClick = { onSelect(NovaWallpaper.KEY_NONE) },
        )
    }
}

@Composable
private fun WallpaperTile(
    title: String,
    selected: Boolean,
    dim: Float,
    image: @Composable () -> Unit,
    onClick: () -> Unit,
) {
    val colors = LocalIosColors.current
    Column(
        Modifier.width(96.dp).selectable(
            selected = selected,
            onClick = onClick,
            role = Role.RadioButton,
        ),
    ) {
        Box(
            Modifier.size(width = 96.dp, height = 156.dp)
                .clip(RoundedCornerShape(18.dp))
                .then(
                    if (selected) Modifier.border(2.dp, colors.tint, RoundedCornerShape(18.dp))
                    else Modifier.border(0.6.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(18.dp))
                )
                .background(Color(0xFF0A0C0B)),
        ) {
            image()
            if (dim > 0.001f) Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = dim.coerceIn(0f, 0.85f))))
            if (selected) {
                Box(
                    Modifier.align(Alignment.TopEnd).padding(6.dp).size(20.dp)
                        .background(colors.tint, RoundedCornerShape(10.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    BasicText("✓", style = TextStyle(color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold))
                }
            }
        }
        BasicText(
            title,
            Modifier.padding(top = 7.dp),
            style = TextStyle(color = colors.text, fontSize = 12.sp),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
internal fun NovaSliderRow(
    title: String,
    prefKey: String,
    defaultValue: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    percent: Boolean,
    initialValue: Float? = null,
    onCommit: ((Float) -> Unit)? = null,
    /** Bumped when preferences change elsewhere, e.g. by reset, so the slider shows the stored value again. */
    revision: Int = 0,
) {
    val context = LocalContext.current
    val prefs = context.prefs()
    val colors = LocalIosColors.current
    var value by remember(prefKey, revision) {
        mutableFloatStateOf((initialValue ?: prefs.getFloat(prefKey, defaultValue)).coerceIn(valueRange))
    }
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            BasicText(title, style = TextStyle(color = colors.text, fontSize = 16.sp))
            val label = if (percent) "${(value * 100).roundToInt()}%" else String.format("%.2f×", value)
            BasicText(label, style = TextStyle(color = colors.secondaryText, fontSize = 15.sp))
        }
        Slider(
            value = value,
            onValueChange = { value = it },
            valueRange = valueRange,
            onValueChangeFinished = {
                if (onCommit != null) {
                    onCommit(value)
                } else {
                    prefs.edit { putFloat(prefKey, value) }
                    Settings.clearCachedBackgroundImages()
                    iosReloadKeyboard()
                }
            },
            colors = SliderDefaults.colors(
                thumbColor = colors.tint,
                activeTrackColor = colors.tint,
                inactiveTrackColor = colors.separator,
            ),
            modifier = Modifier.fillMaxWidth().height(34.dp),
        )
    }
}
