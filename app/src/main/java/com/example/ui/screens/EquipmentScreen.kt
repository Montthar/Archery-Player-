package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.GpsFixed
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.SportsMartialArts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.BowProfile
import com.example.data.BowType
import com.example.data.SightMark
import com.example.data.UiState
import com.example.data.tr
import com.example.ui.theme.ArcheryEmerald
import com.example.ui.theme.ArcheryGold
import com.example.ui.theme.LightHeroCard
import com.example.ui.theme.ScoreNumericStyle

@Composable
fun EquipmentScreen(
    bowsState: UiState<List<BowProfile>>,
    sightMarksState: UiState<List<SightMark>>,
    onSaveBow: (BowProfile, String?) -> Unit,
    onSetActiveBow: (String, List<BowProfile>) -> Unit,
    onDeleteBow: (String) -> Unit,
    onSaveSightMark: (SightMark, String?) -> Unit,
    onDeleteSightMark: (String) -> Unit
) {
    var editingBow by remember { mutableStateOf<BowProfile?>(null) }
    var showBowDialog by remember { mutableStateOf(false) }

    var editingMark by remember { mutableStateOf<SightMark?>(null) }
    var showMarkDialog by remember { mutableStateOf(false) }

    var estimateDistText by remember { mutableStateOf("") }

    val bows = (bowsState as? UiState.Success)?.data ?: emptyList()
    val marks = (sightMarksState as? UiState.Success)?.data ?: emptyList()
    val activeBow = bows.firstOrNull { it.active } ?: bows.firstOrNull()

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 12.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Bows Header
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(tr("أقواسي ومعداتي", "My Bows & Gear"), style = MaterialTheme.typography.headlineMedium)
                Button(
                    onClick = {
                        editingBow = null
                        showBowDialog = true
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("add_bow_button")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(tr("إضافة قوس", "Add Bow"))
                }
            }
        }

        if (bowsState is UiState.Loading) {
            item { CircularProgressIndicator() }
        } else if (bows.isEmpty()) {
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 600.dp),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            Icons.Rounded.SportsMartialArts,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(40.dp)
                        )
                        Text(tr("أضف مواصفات قوسك", "Add Your Bow Setup"), style = MaterialTheme.typography.titleMedium)
                        Text(
                            tr(
                                "احفظ قوة الشد (lbs)، طول السحب، نوع السهام، وارتفاع الوتر لمتابعة إعداداتك بسهولة.",
                                "Save draw weight (lbs), draw length, arrow specs, and brace height for quick reference."
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(bows, key = { it.id }) { bow ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 600.dp),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (bow.active) LightHeroCard else MaterialTheme.colorScheme.surface
                    )
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { onSetActiveBow(bow.id, bows) }
                            ) {
                                Icon(
                                    imageVector = if (bow.active) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                    contentDescription = tr("تعيين كقوس أساسي", "Set as active bow"),
                                    tint = if (bow.active) ArcheryGold else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Column {
                                    Text(
                                        text = bow.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = if (bow.active) Color.White else MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = BowType.safeFrom(bow.bowType).label(),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (bow.active) ArcheryGold else MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                            Row {
                                IconButton(onClick = {
                                    editingBow = bow
                                    showBowDialog = true
                                }) {
                                    Icon(
                                        Icons.Rounded.Edit,
                                        contentDescription = tr("تعديل القوس", "Edit bow"),
                                        tint = if (bow.active) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(onClick = { onDeleteBow(bow.id) }) {
                                    Icon(
                                        Icons.Rounded.Delete,
                                        contentDescription = tr("حذف القوس", "Delete bow"),
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text(
                                text = "${bow.drawWeightLbs} lbs",
                                style = ScoreNumericStyle.copy(fontSize = MaterialTheme.typography.labelMedium.fontSize),
                                color = if (bow.active) Color(0xFFE2E8F0) else MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "${bow.drawLengthIn} in",
                                style = ScoreNumericStyle.copy(fontSize = MaterialTheme.typography.labelMedium.fontSize),
                                color = if (bow.active) Color(0xFFE2E8F0) else MaterialTheme.colorScheme.onSurface
                            )
                            if (bow.braceHeight.isNotBlank()) {
                                Text(
                                    text = "BH: ${bow.braceHeight}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (bow.active) Color(0xFF94A3B8) else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        if (bow.arrowSpec.isNotBlank()) {
                            Text(
                                text = tr("السهام: ${bow.arrowSpec}", "Arrows: ${bow.arrowSpec}"),
                                style = MaterialTheme.typography.bodySmall,
                                color = if (bow.active) Color(0xFFCBD5E1) else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // Sight Marks Section
        item {
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(tr("علامات النيشان (Sight Marks)", "Sight Marks"), style = MaterialTheme.typography.titleLarge)
                Button(
                    onClick = {
                        editingMark = null
                        showMarkDialog = true
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("add_sight_mark_button")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(tr("إضافة مسافة", "Add Mark"))
                }
            }
        }

        // Linear Sight Mark Interpolator Card
        if (marks.size >= 2) {
            item {
                val numericMarks = remember(marks) {
                    marks.mapNotNull { m ->
                        val elev = m.elevation.toDoubleOrNull()
                        if (elev != null) m.distanceMeters.toDouble() to elev else null
                    }.sortedBy { it.first }
                }
                if (numericMarks.size >= 2) {
                    val targetDist = estimateDistText.toDoubleOrNull()
                    val estimate = remember(targetDist, numericMarks) {
                        if (targetDist == null || targetDist <= 0) null
                        else interpolateMark(targetDist, numericMarks)
                    }
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 600.dp),
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            OutlinedTextField(
                                value = estimateDistText,
                                onValueChange = { if (it.length <= 3) estimateDistText = it.filter(Char::isDigit) },
                                label = { Text(tr("تقدير لمسافة (م)", "Estimate Dist (m)")) },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.width(150.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = tr("القراءة التقديرية", "Estimated Mark"),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                Text(
                                    text = if (estimate != null) "%.2f".format(estimate) else tr("أدخل مسافة", "Enter distance"),
                                    style = ScoreNumericStyle.copy(fontSize = MaterialTheme.typography.headlineSmall.fontSize),
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    }
                }
            }
        }

        if (marks.isEmpty()) {
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 600.dp),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Row(
                        modifier = Modifier.padding(18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(Icons.Rounded.GpsFixed, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text(
                            tr(
                                "سجّل علامات النيشان لمسافاتك (18م، 30م، 50م، 70م) لتعود لها فوراً في كل تمرين أو بطولة.",
                                "Save sight marks for your distances (18m, 30m, 50m, 70m) for instant access during practice and tournaments."
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(marks, key = { it.id }) { mark ->
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 600.dp),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = ArcheryEmerald.copy(alpha = 0.14f),
                            modifier = Modifier.size(48.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = tr("${mark.distanceMeters}م", "${mark.distanceMeters}m"),
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = ArcheryEmerald
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = tr(
                                    "ارتفاع: ${mark.elevation}" + if (mark.windage.isNotBlank()) "  •  رياح: ${mark.windage}" else "",
                                    "Elev: ${mark.elevation}" + if (mark.windage.isNotBlank()) "  •  Wind: ${mark.windage}" else ""
                                ),
                                style = ScoreNumericStyle.copy(fontSize = MaterialTheme.typography.titleSmall.fontSize),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = listOf(mark.bowName, mark.notes).filter { it.isNotBlank() }.joinToString(" • ").ifBlank { tr("بدون ملاحظات", "No notes") },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = {
                            editingMark = mark
                            showMarkDialog = true
                        }) {
                            Icon(Icons.Rounded.Edit, contentDescription = tr("تعديل العلامة", "Edit mark"))
                        }
                        IconButton(onClick = { onDeleteSightMark(mark.id) }) {
                            Icon(Icons.Rounded.Delete, contentDescription = tr("حذف العلامة", "Delete mark"), tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }
    }

    if (showBowDialog) {
        BowEditDialog(
            initial = editingBow,
            isFirstBow = bows.isEmpty(),
            onDismiss = { showBowDialog = false },
            onSave = { bow ->
                onSaveBow(bow, editingBow?.id)
                showBowDialog = false
            }
        )
    }

    if (showMarkDialog) {
        SightMarkEditDialog(
            initial = editingMark,
            defaultBow = activeBow,
            onDismiss = { showMarkDialog = false },
            onSave = { mark ->
                onSaveSightMark(mark, editingMark?.id)
                showMarkDialog = false
            }
        )
    }
}

private fun interpolateMark(dist: Double, sorted: List<Pair<Double, Double>>): Double {
    if (dist <= sorted.first().first) {
        val (d1, m1) = sorted[0]
        val (d2, m2) = sorted[1]
        val slope = (m2 - m1) / (d2 - d1).coerceAtLeast(0.01)
        return m1 + slope * (dist - d1)
    }
    if (dist >= sorted.last().first) {
        val (d1, m1) = sorted[sorted.size - 2]
        val (d2, m2) = sorted.last()
        val slope = (m2 - m1) / (d2 - d1).coerceAtLeast(0.01)
        return m2 + slope * (dist - d2)
    }
    for (i in 0 until sorted.size - 1) {
        val (d1, m1) = sorted[i]
        val (d2, m2) = sorted[i + 1]
        if (dist in d1..d2) {
            val t = (dist - d1) / (d2 - d1).coerceAtLeast(0.01)
            return m1 + t * (m2 - m1)
        }
    }
    return sorted.last().second
}

@Composable
private fun BowEditDialog(
    initial: BowProfile?,
    isFirstBow: Boolean,
    onDismiss: () -> Unit,
    onSave: (BowProfile) -> Unit
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var bowType by remember { mutableStateOf(BowType.safeFrom(initial?.bowType)) }
    var weight by remember { mutableStateOf((initial?.drawWeightLbs ?: 36.0).toString()) }
    var length by remember { mutableStateOf((initial?.drawLengthIn ?: 28.0).toString()) }
    var arrowSpec by remember { mutableStateOf(initial?.arrowSpec ?: "") }
    var braceHeight by remember { mutableStateOf(initial?.braceHeight ?: "") }
    var tiller by remember { mutableStateOf(initial?.tillerNote ?: "") }
    var notes by remember { mutableStateOf(initial?.notes ?: "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (initial == null) tr("إضافة قوس جديد", "Add New Bow")
                else tr("تعديل القوس", "Edit Bow")
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { if (it.length <= 60) name = it },
                    label = { Text(tr("اسم القوس / الموديل", "Bow Name / Model")) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(BowType.entries) { type ->
                        FilterChip(
                            selected = bowType == type,
                            onClick = { bowType = type },
                            label = { Text(type.label()) }
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = weight,
                        onValueChange = { weight = it.filter { c -> c.isDigit() || c == '.' } },
                        label = { Text(tr("القوة (lbs)", "Weight (lbs)")) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = length,
                        onValueChange = { length = it.filter { c -> c.isDigit() || c == '.' } },
                        label = { Text(tr("السحب (in)", "Draw (in)")) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = arrowSpec,
                    onValueChange = { if (it.length <= 80) arrowSpec = it },
                    label = { Text(tr("مواصفات السهم (Spine / Length)", "Arrow Spec (Spine / Length)")) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = braceHeight,
                        onValueChange = { if (it.length <= 30) braceHeight = it },
                        label = { Text("Brace Height") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = tiller,
                        onValueChange = { if (it.length <= 100) tiller = it },
                        label = { Text("Tiller") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = notes,
                    onValueChange = { if (it.length <= 250) notes = it },
                    label = { Text(tr("ملاحظات الضبط", "Tuning Notes")) },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.isNotBlank()) {
                        onSave(
                            BowProfile(
                                name = name.trim(),
                                bowType = bowType.name,
                                drawWeightLbs = weight.toDoubleOrNull()?.coerceIn(0.0, 120.0) ?: 0.0,
                                drawLengthIn = length.toDoubleOrNull()?.coerceIn(0.0, 40.0) ?: 0.0,
                                arrowSpec = arrowSpec.trim(),
                                braceHeight = braceHeight.trim(),
                                tillerNote = tiller.trim(),
                                notes = notes.trim(),
                                active = initial?.active ?: isFirstBow
                            )
                        )
                    }
                },
                enabled = name.isNotBlank()
            ) { Text(tr("حفظ", "Save")) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("إلغاء", "Cancel")) } }
    )
}

@Composable
private fun SightMarkEditDialog(
    initial: SightMark?,
    defaultBow: BowProfile?,
    onDismiss: () -> Unit,
    onSave: (SightMark) -> Unit
) {
    var distance by remember { mutableStateOf((initial?.distanceMeters ?: 18L).toString()) }
    var elevation by remember { mutableStateOf(initial?.elevation ?: "") }
    var windage by remember { mutableStateOf(initial?.windage ?: "") }
    var notes by remember { mutableStateOf(initial?.notes ?: "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (initial == null) tr("إضافة علامة نيشان", "Add Sight Mark")
                else tr("تعديل العلامة", "Edit Sight Mark")
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(listOf(10, 18, 30, 50, 70, 90)) { d ->
                        FilterChip(
                            selected = distance == d.toString(),
                            onClick = { distance = d.toString() },
                            label = { Text(tr("${d}م", "${d}m")) }
                        )
                    }
                }
                OutlinedTextField(
                    value = distance,
                    onValueChange = { if (it.length <= 3) distance = it.filter(Char::isDigit) },
                    label = { Text(tr("المسافة (متر)", "Distance (m)")) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = elevation,
                    onValueChange = { if (it.length <= 30) elevation = it },
                    label = { Text(tr("ارتفاع النيشان (مثال: 6.4)", "Elevation (e.g. 6.4)")) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = windage,
                    onValueChange = { if (it.length <= 30) windage = it },
                    label = { Text(tr("الرياح / الانحراف (اختياري)", "Windage (optional)")) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { if (it.length <= 150) notes = it },
                    label = { Text(tr("ملاحظات", "Notes")) },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val d = distance.toLongOrNull()?.coerceIn(1L, 150L) ?: 18L
                    onSave(
                        SightMark(
                            bowId = initial?.bowId ?: defaultBow?.id ?: "",
                            bowName = initial?.bowName ?: defaultBow?.name ?: "",
                            distanceMeters = d,
                            elevation = elevation.trim(),
                            windage = windage.trim(),
                            notes = notes.trim()
                        )
                    )
                },
                enabled = elevation.isNotBlank()
            ) { Text(tr("حفظ", "Save")) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("إلغاء", "Cancel")) } }
    )
}
