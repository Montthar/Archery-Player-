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
import androidx.compose.material.icons.rounded.Language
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
import com.example.data.AppLanguage
import com.example.data.AppSettings
import com.example.data.ThemeMode
import com.example.data.tr
import com.example.util.CaptainVoiceSpeaker
import com.example.util.WhistleSoundPlayer.WhistleType

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsBottomSheet(
    appSettings: AppSettings,
    playersCount: Int,
    roundsCount: Int,
    totalArrows: Long,
    onAppLanguageChange: (AppLanguage) -> Unit = {},
    onThemeModeChange: (ThemeMode) -> Unit,
    onDynamicColorToggle: (Boolean) -> Unit,
    onSoundToggle: (Boolean) -> Unit,
    onWhistleTypeChange: (WhistleType) -> Unit,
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
            Text(tr("الإعدادات", "Settings"), style = MaterialTheme.typography.headlineMedium)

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
                            text = tr("Archery Player • الإصدار $versionName", "Archery Player • v$versionName"),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = tr(
                                "وضع محلي بدون تسجيل • $playersCount لاعب • $roundsCount جولة • $totalArrows سهم",
                                "Local offline mode • $playersCount players • $roundsCount rounds • $totalArrows arrows"
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            SettingsSectionHeader(
                icon = Icons.Rounded.Language,
                title = tr("اللغة / Language", "Language / اللغة")
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AppLanguage.entries.forEach { lang ->
                    FilterChip(
                        selected = appSettings.appLanguage == lang,
                        onClick = { onAppLanguageChange(lang) },
                        label = {
                            Text(
                                text = if (lang == AppLanguage.ARABIC) "العربية (أساسي)" else lang.labelNative
                            )
                        },
                        modifier = Modifier.testTag("language_chip_${lang.code}")
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            SettingsSectionHeader(icon = Icons.Rounded.Palette, title = tr("المظهر والألوان", "Appearance & Theme"))

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ThemeMode.entries.forEach { mode ->
                    FilterChip(
                        selected = appSettings.themeMode == mode,
                        onClick = { onThemeModeChange(mode) },
                        label = { Text(tr(mode.labelAr, mode.labelEn)) },
                        modifier = Modifier.testTag("theme_chip_${mode.name.lowercase()}")
                    )
                }
            }

            SettingSwitchRow(
                title = tr("ألوان النظام الديناميكية", "Dynamic System Colors"),
                subtitle = if (dynamicSupported) {
                    tr("مزامنة ألوان التطبيق مع خلفية جهازك (Material You).", "Match app palette to your wallpaper (Material You).")
                } else {
                    tr("تتوفر هذه الميزة على Android 12 أو أحدث.", "Available on Android 12 and newer.")
                },
                checked = appSettings.dynamicColorEnabled && dynamicSupported,
                enabled = dynamicSupported,
                onCheckedChange = onDynamicColorToggle,
                testTag = "dynamic_color_switch"
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            SettingsSectionHeader(icon = Icons.Rounded.Timer, title = tr("مؤقت البطولات والصفارات", "Tournament Timer & Whistles"))

            SettingSwitchRow(
                title = tr("صوت صافرة البطولات", "Tournament Whistle Sound"),
                subtitle = tr("صفارتان للتجهيز، صفارة للبداية، وثلاث للنهاية.", "2 whistles for prep, 1 to start, 3 to stop."),
                checked = appSettings.timerSoundEnabled && appSettings.whistleType != WhistleType.MUTED,
                onCheckedChange = onSoundToggle,
                testTag = "timer_sound_switch"
            )

            Text(
                text = tr("نوع الصفارة", "Whistle Profile"),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(WhistleType.entries) { type ->
                    FilterChip(
                        selected = appSettings.whistleType == type,
                        onClick = { onWhistleTypeChange(type) },
                        label = { Text(type.labelAr) },
                        modifier = Modifier.testTag("settings_whistle_${type.name.lowercase()}")
                    )
                }
            }

            SettingSwitchRow(
                title = tr("اهتزاز عند تغيير المرحلة", "Vibrate on Phase Change"),
                subtitle = tr("اهتزاز متزامن مع كل إشارة صفارة.", "Haptic pulse synchronized with each whistle."),
                checked = appSettings.timerVibrateEnabled,
                onCheckedChange = onVibrateToggle,
                testTag = "timer_vibrate_switch"
            )

            SettingSwitchRow(
                title = tr("تنبيه اقتراب انتهاء الوقت", "Low-Time Warning"),
                subtitle = tr("إصدار صفارة تحذير عند الوصول لوقت الإنذار.", "Trigger warning alert when time is running low."),
                checked = appSettings.timerWarningEnabled,
                onCheckedChange = onWarningToggle,
                testTag = "timer_warning_switch"
            )

            Text(
                text = tr("المدة الافتراضية للتجهيز (ضبط المدرب)", "Default Prep Time"),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(listOf(10, 15, 20, 30)) { sec ->
                    FilterChip(
                        selected = appSettings.defaultPrepSec == sec,
                        onClick = { onDefaultPrepChange(sec) },
                        label = { Text("${sec} ${tr("ث", "s")}") }
                    )
                }
            }

            Text(
                text = tr("المدة الافتراضية للرمي", "Default Shooting Time"),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(listOf(90, 120, 180, 240)) { sec ->
                    FilterChip(
                        selected = appSettings.defaultShootSec == sec,
                        onClick = { onDefaultShootChange(sec) },
                        label = { Text("${sec} ${tr("ث", "s")}") }
                    )
                }
            }

            Text(
                text = tr("الوقت الافتراضي للإنذار المتبقي", "Default Warning Threshold"),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(listOf(15, 20, 30, 45)) { sec ->
                    FilterChip(
                        selected = appSettings.defaultWarningSec == sec,
                        onClick = { onDefaultWarningChange(sec) },
                        label = { Text("${sec} ${tr("ث", "s")}") }
                    )
                }
            }

            SettingSwitchRow(
                title = tr("كلام الكابتن التلقائي (صوت ناطق)", "Captain Voice Callouts"),
                subtitle = tr(
                    "المفعّل حالياً: ${appSettings.captainCues.count { it.enabled }} من ${appSettings.captainCues.size} تنبيهات — أضف أو عدّل عدة مرات من شاشة المؤقت.",
                    "Active cues: ${appSettings.captainCues.count { it.enabled }} / ${appSettings.captainCues.size} — edit multiple cues in the Timer screen."
                ),
                checked = appSettings.captainCueEnabled,
                onCheckedChange = onCaptainCueToggle,
                testTag = "settings_captain_cue_switch"
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            SettingsSectionHeader(icon = Icons.Rounded.PictureAsPdf, title = tr("تقارير PDF والمشاركة", "PDF Reports & Sharing"))

            SettingSwitchRow(
                title = tr("مشاركة تلقائية كـ PDF بعد الحفظ", "Auto-Share PDF After Saving"),
                subtitle = tr("يفتح نافذة المشاركة مباشرة بعد حفظ كل جولة.", "Opens the share sheet right after saving a round."),
                checked = appSettings.autoSharePdfEnabled,
                onCheckedChange = onAutoSharePdfToggle,
                testTag = "auto_share_pdf_switch"
            )

            SettingSwitchRow(
                title = tr("تضمين صورة اللاعب في PDF افتراضياً", "Include Player Photo in PDF by Default"),
                subtitle = tr("يمكنك دائماً تغيير هذا الخيار عند مشاركة أي تقرير.", "You can always toggle this when exporting any report."),
                checked = appSettings.includePhotoInPdfDefault,
                onCheckedChange = onIncludePhotoInPdfToggle,
                testTag = "include_photo_pdf_switch"
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            SettingsSectionHeader(icon = Icons.Rounded.Tune, title = tr("إعدادات إضافية", "Additional Options"))

            SettingSwitchRow(
                title = tr("اهتزاز لوحة تسجيل النقاط", "Scoring Keypad Haptics"),
                subtitle = tr("استجابة لمسية عند تسجيل كل سهم أو حذف نقطة.", "Tactile feedback when recording or deleting arrows."),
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
