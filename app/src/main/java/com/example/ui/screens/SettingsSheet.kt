package com.example.ui.screens

import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.AppSettings
import com.example.data.ThemeMode
import com.example.util.CaptainVoiceSpeaker

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsBottomSheet(
    appSettings: AppSettings,
    playersCount: Int,
    roundsCount: Int,
    totalArrows: Long,
    onThemeModeChange: (ThemeMode) -> Unit,
    onDynamicColorToggle: (Boolean) -> Unit,
    onSoundToggle: (Boolean) -> Unit,
    onVibrateToggle: (Boolean) -> Unit,
    onWarningToggle: (Boolean) -> Unit,
    onDefaultPrepChange: (Int) -> Unit,
    onDefaultShootChange: (Int) -> Unit,
    onDefaultWarningChange: (Int) -> Unit,
    onCaptainCueToggle: (Boolean) -> Unit,
    onCaptainCueAfterChange: (Int) -> Unit,
    onCaptainCueMessageChange: (String) -> Unit,
    onAutoSharePdfToggle: (Boolean) -> Unit,
    onIncludePhotoInPdfToggle: (Boolean) -> Unit,
    onScoringHapticsToggle: (Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val dynamicSupported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val context = LocalContext.current
    val versionName = runCatching {
        context.packageManager.getPackageInfo(context.packageName, 0).versionName
    }.getOrNull().orEmpty().ifBlank { "4.2" }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text("الإعدادات", style = MaterialTheme.typography.headlineMedium)

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.size(46.dp)
                    ) {
                        Icon(
                            Icons.Rounded.PhoneAndroid,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Archery Player • الإصدار $versionName",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "وضع محلي بدون تسجيل • $playersCount لاعب • $roundsCount جولة • $totalArrows سهم",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            SettingsSectionHeader(icon = Icons.Rounded.Palette, title = "المظهر والألوان")

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ThemeMode.entries.forEach { mode ->
                    FilterChip(
                        selected = appSettings.themeMode == mode,
                        onClick = { onThemeModeChange(mode) },
                        label = { Text(mode.labelAr) },
                        modifier = Modifier.testTag("theme_chip_${mode.name.lowercase()}")
                    )
                }
            }

            SettingSwitchRow(
                title = "ألوان النظام الديناميكية",
                subtitle = if (dynamicSupported) {
                    "مزامنة ألوان التطبيق مع خلفية جهازك (Material You)."
                } else {
                    "تتوفر هذه الميزة على Android 12 أو أحدث."
                },
                checked = appSettings.dynamicColorEnabled && dynamicSupported,
                enabled = dynamicSupported,
                onCheckedChange = onDynamicColorToggle,
                testTag = "dynamic_color_switch"
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            SettingsSectionHeader(icon = Icons.Rounded.Timer, title = "مؤقت البطولات والصفارات")

            SettingSwitchRow(
                title = "صوت صافرة البطولات",
                subtitle = "صفارتان للتجهيز، صفارة للبداية، وثلاث للنهاية.",
                checked = appSettings.timerSoundEnabled,
                onCheckedChange = onSoundToggle,
                testTag = "timer_sound_switch"
            )

            SettingSwitchRow(
                title = "اهتزاز عند تغيير المرحلة",
                subtitle = "اهتزاز متزامن مع كل إشارة صفارة.",
                checked = appSettings.timerVibrateEnabled,
                onCheckedChange = onVibrateToggle,
                testTag = "timer_vibrate_switch"
            )

            SettingSwitchRow(
                title = "تنبيه اقتراب انتهاء الوقت",
                subtitle = "إصدار صفارة تحذير عند الوصول لوقت الإنذار.",
                checked = appSettings.timerWarningEnabled,
                onCheckedChange = onWarningToggle,
                testTag = "timer_warning_switch"
            )

            Text(
                text = "المدة الافتراضية للتجهيز (ضبط المدرب)",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(listOf(10, 15, 20, 30)) { sec ->
                    FilterChip(
                        selected = appSettings.defaultPrepSec == sec,
                        onClick = { onDefaultPrepChange(sec) },
                        label = { Text("${sec} ث") }
                    )
                }
            }

            Text(
                text = "المدة الافتراضية للرمي",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(listOf(90, 120, 180, 240)) { sec ->
                    FilterChip(
                        selected = appSettings.defaultShootSec == sec,
                        onClick = { onDefaultShootChange(sec) },
                        label = { Text("${sec} ث") }
                    )
                }
            }

            Text(
                text = "الوقت الافتراضي للإنذار المتبقي",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(listOf(15, 20, 30, 45)) { sec ->
                    FilterChip(
                        selected = appSettings.defaultWarningSec == sec,
                        onClick = { onDefaultWarningChange(sec) },
                        label = { Text("${sec} ث") }
                    )
                }
            }

            SettingSwitchRow(
                title = "كلام الكابتن التلقائي (صوت ناطق)",
                subtitle = "يتكلم الكابتن بالعربية تلقائياً بعد الوقت المحدد بدلاً من الصفارة.",
                checked = appSettings.captainCueEnabled,
                onCheckedChange = onCaptainCueToggle,
                testTag = "settings_captain_cue_switch"
            )
            if (appSettings.captainCueEnabled) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(listOf(30 to "30ث", 60 to "1 د", 90 to "1:30", 120 to "2 د", 180 to "3 د")) { (sec, label) ->
                        FilterChip(
                            selected = appSettings.captainCueAfterSec == sec,
                            onClick = { onCaptainCueAfterChange(sec) },
                            label = { Text(label) }
                        )
                    }
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(CaptainVoiceSpeaker.quickPhrasePresets) { preset ->
                        FilterChip(
                            selected = appSettings.captainCueMessage.trim() == preset,
                            onClick = { onCaptainCueMessageChange(preset) },
                            label = { Text(preset) }
                        )
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            SettingsSectionHeader(icon = Icons.Rounded.PictureAsPdf, title = "تقارير PDF والمشاركة")

            SettingSwitchRow(
                title = "مشاركة تلقائية كـ PDF بعد الحفظ",
                subtitle = "يفتح نافذة المشاركة مباشرة بعد حفظ كل جولة.",
                checked = appSettings.autoSharePdfEnabled,
                onCheckedChange = onAutoSharePdfToggle,
                testTag = "auto_share_pdf_switch"
            )

            SettingSwitchRow(
                title = "تضمين صورة اللاعب في PDF افتراضياً",
                subtitle = "يمكنك دائماً تغيير هذا الخيار عند مشاركة أي تقرير.",
                checked = appSettings.includePhotoInPdfDefault,
                onCheckedChange = onIncludePhotoInPdfToggle,
                testTag = "include_photo_pdf_switch"
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            SettingsSectionHeader(icon = Icons.Rounded.Tune, title = "إعدادات إضافية")

            SettingSwitchRow(
                title = "اهتزاز لوحة تسجيل النقاط",
                subtitle = "استجابة لمسية عند تسجيل كل سهم أو حذف نقطة.",
                checked = appSettings.scoringHapticsEnabled,
                onCheckedChange = onScoringHapticsToggle,
                testTag = "scoring_haptics_switch"
            )

            Spacer(Modifier.height(4.dp))
        }
    }
}

@Composable
private fun SettingsSectionHeader(icon: ImageVector, title: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp)
        )
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = if (enabled) {
                    MaterialTheme.colorScheme.onSurface
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(
            checked = checked,
            enabled = enabled,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag)
        )
    }
}
