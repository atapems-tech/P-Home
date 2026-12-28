package com.example.ui.components

import android.graphics.Bitmap
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Animation
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BlurOn
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.FormatSize
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.SettingsBrightness
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.AccentPalette
import com.example.ui.theme.AccentSwatchAmber
import com.example.ui.theme.AccentSwatchAzure
import com.example.ui.theme.AccentSwatchEmerald
import com.example.ui.theme.GlassIntensity
import com.example.ui.theme.LocalBackgroundImageStorage
import com.example.ui.theme.StatusError
import com.example.ui.theme.TextScalePreset
import com.example.ui.theme.ThemeMode
import com.example.ui.theme.UiAppearanceSettings
import com.example.util.PersianDateUtil
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

/**
 * بخش تنظیمات اختصاصی نمای کاربری داخل منوی تنظیمات:
 * حالت پوسته (روشن/تاریک/سیستم)، رنگ شاخص برند، شدت افکت شیشه‌ای، اندازه نوشتار و انیمیشن‌ها
 */
@Composable
fun UiAppearanceSettingsSection(
    appearance: UiAppearanceSettings,
    onUpdateAppearance: (UiAppearanceSettings) -> Unit,
    onResetAppearance: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Palette,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = "تنظیمات نمای کاربری",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
        }

        // Theme Mode (Light / Dark / System)
        LiquidGlassCard(
            shape = RoundedCornerShape(14.dp),
            tier = GlassTier.SUBTLE,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.SettingsBrightness,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "حالت نمایش پوسته",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                val themeTabs = remember {
                    ThemeMode.entries.map { mode ->
                        LiquidGlassTabItem(
                            label = mode.labelFa,
                            testTag = "ui_theme_mode_${mode.name.lowercase()}"
                        )
                    }
                }
                LiquidGlassSegmentedBar(
                    items = themeTabs,
                    selectedIndex = ThemeMode.entries.indexOf(appearance.themeMode).coerceAtLeast(0),
                    onSelect = { idx ->
                        onUpdateAppearance(appearance.copy(themeMode = ThemeMode.entries[idx]))
                    },
                    labelFontSize = 11.sp
                )
            }
        }

        // Custom Local Background Photo & Blur Slider (Slider only visible when image is uploaded)
        CustomBackgroundSettingsCard(
            appearance = appearance,
            onUpdateAppearance = onUpdateAppearance
        )

        // Brand Accent Palette Selector
        LiquidGlassCard(
            shape = RoundedCornerShape(14.dp),
            tier = GlassTier.SUBTLE,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "رنگ شاخص برنامه",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AccentPalette.entries.forEach { palette ->
                        val selected = appearance.accentPalette == palette
                        val swatchColor = accentSwatchColor(palette)
                        val interaction = remember { MutableInteractionSource() }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected) swatchColor.copy(alpha = 0.16f)
                            else MaterialTheme.colorScheme.surface.copy(alpha = 0.45f),
                            border = BorderStroke(
                                width = if (selected) 1.5.dp else 0.8.dp,
                                color = if (selected) swatchColor else MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .pressScaleFeedback(interaction)
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable(
                                    interactionSource = interaction,
                                    indication = null,
                                    onClick = { onUpdateAppearance(appearance.copy(accentPalette = palette)) }
                                )
                                .testTag("ui_accent_${palette.name.lowercase()}")
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(22.dp)
                                        .clip(CircleShape)
                                        .background(swatchColor)
                                        .border(1.dp, MaterialTheme.colorScheme.surface, CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (selected) {
                                        Icon(
                                            imageVector = Icons.Default.Check,
                                            contentDescription = "انتخاب‌شده",
                                            tint = MaterialTheme.colorScheme.surface,
                                            modifier = Modifier.size(13.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = palette.labelFa,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontSize = 10.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (selected) MaterialTheme.colorScheme.onSurface
                                    else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        // Glass Intensity (Soft / Balanced / Vivid)
        LiquidGlassCard(
            shape = RoundedCornerShape(14.dp),
            tier = GlassTier.SUBTLE,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.AutoAwesome,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "شدت افکت شیشه‌ای",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                val glassTabs = remember {
                    GlassIntensity.entries.map { intensity ->
                        LiquidGlassTabItem(
                            label = intensity.labelFa,
                            testTag = "ui_glass_${intensity.name.lowercase()}"
                        )
                    }
                }
                LiquidGlassSegmentedBar(
                    items = glassTabs,
                    selectedIndex = GlassIntensity.entries.indexOf(appearance.glassIntensity).coerceAtLeast(0),
                    onSelect = { idx ->
                        onUpdateAppearance(appearance.copy(glassIntensity = GlassIntensity.entries[idx]))
                    },
                    labelFontSize = 11.sp
                )
            }
        }

        // Text Scale Preset (Compact / Normal / Large)
        LiquidGlassCard(
            shape = RoundedCornerShape(14.dp),
            tier = GlassTier.SUBTLE,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.FormatSize,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "اندازه نوشتار برنامه",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                val scaleTabs = remember {
                    TextScalePreset.entries.map { preset ->
                        LiquidGlassTabItem(
                            label = preset.labelFa,
                            testTag = "ui_text_scale_${preset.name.lowercase()}"
                        )
                    }
                }
                LiquidGlassSegmentedBar(
                    items = scaleTabs,
                    selectedIndex = TextScalePreset.entries.indexOf(appearance.textScale).coerceAtLeast(0),
                    onSelect = { idx ->
                        onUpdateAppearance(appearance.copy(textScale = TextScalePreset.entries[idx]))
                    },
                    labelFontSize = 11.sp
                )
            }
        }

        // Animations Toggle
        LiquidGlassCard(
            shape = RoundedCornerShape(14.dp),
            tier = GlassTier.SUBTLE,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.Animation,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Column {
                        Text(
                            text = "انیمیشن لمس و ورود کارت‌ها",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "افکت نرم فشردن و ظهور مرحله‌ای کارت‌ها",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Switch(
                    checked = appearance.animationsEnabled,
                    onCheckedChange = { onUpdateAppearance(appearance.copy(animationsEnabled = it)) },
                    modifier = Modifier.testTag("ui_animations_switch")
                )
            }
        }

        if (appearance != UiAppearanceSettings.Default) {
            OutlinedButton(
                onClick = onResetAppearance,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("ui_reset_appearance_button")
            ) {
                Icon(
                    imageVector = Icons.Default.RestartAlt,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("بازنشانی نمای پیش‌فرض", fontWeight = FontWeight.SemiBold, maxLines = 1)
            }
        }
    }
}

@Composable
private fun CustomBackgroundSettingsCard(
    appearance: UiAppearanceSettings,
    onUpdateAppearance: (UiAppearanceSettings) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var isImporting by remember { mutableStateOf(false) }
    var importError by remember { mutableStateOf<String?>(null) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            isImporting = true
            importError = null
            scope.launch {
                val savedPath = LocalBackgroundImageStorage.importBackgroundImage(context, uri)
                isImporting = false
                if (savedPath != null) {
                    onUpdateAppearance(
                        appearance.copy(
                            backgroundImagePath = savedPath,
                            backgroundBlurDp = appearance.backgroundBlurDp.coerceIn(
                                UiAppearanceSettings.MIN_BACKGROUND_BLUR_DP,
                                UiAppearanceSettings.MAX_BACKGROUND_BLUR_DP
                            )
                        )
                    )
                } else {
                    importError = "خواندن تصویر انتخاب‌شده ممکن نشد. لطفاً عکس دیگری انتخاب کنید."
                }
            }
        }
    }

    val previewBitmap by produceState<Bitmap?>(
        initialValue = null,
        key1 = appearance.backgroundImagePath
    ) {
        val path = appearance.backgroundImagePath
        value = if (path.isNullOrBlank()) {
            null
        } else {
            withContext(Dispatchers.IO) {
                LocalBackgroundImageStorage.decodeSampledBitmap(path, maxDimensionPx = 420)
            }
        }
    }

    val legacyBlurredPreview by produceState<Bitmap?>(
        initialValue = null,
        key1 = previewBitmap,
        key2 = appearance.backgroundBlurDp
    ) {
        val src = previewBitmap
        value = when {
            src == null -> null
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> src
            appearance.backgroundBlurDp < 0.5f -> src
            else -> withContext(Dispatchers.IO) {
                LocalBackgroundImageStorage.applyFastBlur(src, appearance.backgroundBlurDp)
            }
        }
    }

    LiquidGlassCard(
        shape = RoundedCornerShape(14.dp),
        tier = GlassTier.SUBTLE,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Image,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "تصویر پس‌زمینه دلخواه",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Local-only privacy indicator
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.PhoneAndroid,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = "این تنظیمات فقط روی همین گوشی ذخیره می‌شود",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Preview + Actions row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 68.dp, height = 56.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f))
                        .border(
                            width = 1.dp,
                            color = MaterialTheme.colorScheme.outlineVariant,
                            shape = RoundedCornerShape(10.dp)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    val shownPreview = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        previewBitmap
                    } else {
                        legacyBlurredPreview ?: previewBitmap
                    }
                    when {
                        isImporting -> {
                            CircularProgressIndicator(
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        shownPreview != null -> {
                            val previewBlur = (appearance.backgroundBlurDp * 0.40f)
                            val previewScale = 1f + (previewBlur / 36f).coerceIn(0f, 0.30f)
                            val mod = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && appearance.backgroundBlurDp > 0.2f) {
                                Modifier
                                    .fillMaxSize()
                                    .graphicsLayer {
                                        scaleX = previewScale
                                        scaleY = previewScale
                                    }
                                    .blur(
                                        radius = previewBlur.dp,
                                        edgeTreatment = BlurredEdgeTreatment.Rectangle
                                    )
                            } else {
                                Modifier.fillMaxSize()
                            }
                            Image(
                                bitmap = shownPreview.asImageBitmap(),
                                contentDescription = "پیش‌نمایش پس‌زمینه دلخواه",
                                contentScale = ContentScale.Crop,
                                modifier = mod
                            )
                        }
                        else -> {
                            Icon(
                                imageVector = Icons.Default.AddPhotoAlternate,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilledTonalButton(
                        onClick = {
                            photoPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        enabled = !isImporting,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("ui_bg_pick_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.AddPhotoAlternate,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (appearance.hasCustomBackground) "تغییر عکس" else "انتخاب عکس",
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    if (appearance.hasCustomBackground) {
                        OutlinedButton(
                            onClick = {
                                onUpdateAppearance(
                                    appearance.copy(
                                        backgroundImagePath = null,
                                        backgroundBlurDp = UiAppearanceSettings.DEFAULT_BACKGROUND_BLUR_DP
                                    )
                                )
                            },
                            enabled = !isImporting,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, StatusError.copy(alpha = 0.45f)),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = StatusError),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("ui_bg_remove_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.DeleteOutline,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "حذف عکس پس‌زمینه",
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            importError?.let { msg ->
                Text(
                    text = msg,
                    style = MaterialTheme.typography.labelSmall,
                    color = StatusError
                )
            }

            // Blur slider ONLY appears when a custom photo has been uploaded
            AnimatedVisibility(visible = appearance.hasCustomBackground) {
                val blurPercent = ((appearance.backgroundBlurDp / UiAppearanceSettings.MAX_BACKGROUND_BLUR_DP) * 100f)
                    .roundToInt()
                    .coerceIn(0, 100)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.BlurOn,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "میزان بلور عکس آپلودشده",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                        ) {
                            Text(
                                text = PersianDateUtil.toPersianDigits("$blurPercent٪"),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                    Slider(
                        value = appearance.backgroundBlurDp,
                        onValueChange = { value ->
                            onUpdateAppearance(appearance.copy(backgroundBlurDp = value))
                        },
                        valueRange = UiAppearanceSettings.MIN_BACKGROUND_BLUR_DP..UiAppearanceSettings.MAX_BACKGROUND_BLUR_DP,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("ui_bg_blur_slider")
                    )
                }
            }
        }
    }
}

private fun accentSwatchColor(palette: AccentPalette): Color = when (palette) {
    AccentPalette.AZURE -> AccentSwatchAzure
    AccentPalette.AMBER -> AccentSwatchAmber
    AccentPalette.EMERALD -> AccentSwatchEmerald
}
