package com.example.ui.screens

import android.content.Context
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Draw
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.LockClock
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.BillingStatus
import com.example.data.model.BillingSubmission
import com.example.data.model.FormatUtils
import com.example.data.model.MonthlyRecap
import com.example.data.model.Project
import com.example.data.model.Shopdrawing
import com.example.data.model.ShopdrawingFileType
import com.example.data.model.ThursdayCalendarUtils
import com.example.data.model.WeeklyRecap
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ProgressMetricBar
import com.example.ui.components.StatusPill
import com.example.ui.components.StatusTone
import com.example.ui.components.billingStatusTone
import com.example.ui.viewmodel.ProjectDetailViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

@Composable
fun RecapTab(
    project: Project,
    weeklyRecaps: List<WeeklyRecap>,
    monthlyRecaps: List<MonthlyRecap>,
    canEdit: Boolean,
    viewModel: ProjectDetailViewModel
) {
    var confirmCloseThursday by remember { mutableStateOf(false) }
    val isThursdayToday = ThursdayCalendarUtils.isTodayThursday()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)),
                shape = MaterialTheme.shapes.large,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.EventAvailable, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(8.dp))
                            Text("Tutup Buku Setiap Hari Kamis", style = MaterialTheme.typography.titleMedium)
                        }
                        if (isThursdayToday) {
                            StatusPill("HARI KAMIS", StatusTone.WARNING)
                        }
                    }
                    Text(
                        text = "Periode aktif: ${ThursdayCalendarUtils.formatThursdayLabelFromKey(project.latestThursdayCutoff)}. Semua input Oknam otomatis terhitung ke rekap mingguan & bulanan.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    if (canEdit) {
                        Button(
                            onClick = { confirmCloseThursday = true },
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("close_thursday_book_button")
                        ) {
                            Icon(Icons.Rounded.LockClock, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Tutup Buku Kamis & Buka Minggu Baru")
                        }
                    }
                }
            }
        }

        item {
            Text("Rekapitulasi Mingguan (Kamis)", style = MaterialTheme.typography.titleLarge)
        }

        if (weeklyRecaps.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.CalendarMonth,
                    title = "Belum Ada Rekap Mingguan",
                    subtitle = "Input item pekerjaan pada tab Oknam agar rekap mingguan hari Kamis terisi otomatis."
                )
            }
        } else {
            items(weeklyRecaps, key = { it.id }) { week ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)),
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(week.weekLabel, style = MaterialTheme.typography.titleSmall)
                            StatusPill(
                                label = if (week.closed) "TUTUP BUKU" else "BERJALAN",
                                tone = if (week.closed) StatusTone.SUCCESS else StatusTone.WARNING
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Minggu Lalu: ${FormatUtils.formatPercent(week.previousWeekPercent)}", style = MaterialTheme.typography.labelMedium)
                            Text("Minggu Ini: +${FormatUtils.formatPercent(week.currentWeekPercent)}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
                        }
                        ProgressMetricBar(
                            label = "Total s/d Minggu Ini (${week.totalItemsCount} item)",
                            percent = week.cumulativePercent
                        )
                        Text(
                            text = "Nilai Oknam: ${FormatUtils.formatRupiah(week.totalOpnameValue)}",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                        if (week.groupSummaryText.isNotBlank()) {
                            Text(
                                text = week.groupSummaryText,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        item {
            Spacer(Modifier.height(4.dp))
            Text("Rekapitulasi Bulanan", style = MaterialTheme.typography.titleLarge)
        }

        if (monthlyRecaps.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.CalendarMonth,
                    title = "Belum Ada Rekap Bulanan",
                    subtitle = "Rekap bulanan otomatis terbentuk dari akumulasi rekap mingguan hari Kamis."
                )
            }
        } else {
            items(monthlyRecaps, key = { it.id }) { month ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)),
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(month.monthLabel, style = MaterialTheme.typography.titleMedium)
                            StatusPill("${month.thursdayClosingCount}x Tutup Buku Kamis", StatusTone.TEAL)
                        }
                        ProgressMetricBar(
                            label = "Capaian Kumulatif (Delta Bulan Ini: +${FormatUtils.formatPercent(month.monthlyDeltaPercent)})",
                            percent = month.cumulativePercent,
                            color = MaterialTheme.colorScheme.tertiary
                        )
                        Text(
                            text = "Nilai Kumulatif: ${FormatUtils.formatRupiah(month.totalOpnameValue)}",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    }

    if (confirmCloseThursday) {
        AlertDialog(
            onDismissRequest = { confirmCloseThursday = false },
            title = { Text("Tutup Buku Hari Kamis?") },
            text = {
                Text("Periode ${ThursdayCalendarUtils.formatThursdayLabelFromKey(project.latestThursdayCutoff)} akan dikunci sebagai laporan Kamis, lalu volume 'Minggu Ini' dipindahkan ke 'Minggu Lalu' untuk periode minggu berikutnya.")
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.closeThursdayBook(project)
                    confirmCloseThursday = false
                }) {
                    Text("Ya, Tutup Buku")
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmCloseThursday = false }) { Text("Batal") }
            }
        )
    }
}

@Composable
fun BillingTab(
    project: Project,
    billings: List<BillingSubmission>,
    canEdit: Boolean,
    viewModel: ProjectDetailViewModel
) {
    var showForm by remember { mutableStateOf(false) }
    var editingBilling by remember { mutableStateOf<BillingSubmission?>(null) }
    var deletingBilling by remember { mutableStateOf<BillingSubmission?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (canEdit) {
            item {
                Button(
                    onClick = { showForm = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("add_billing_button")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Input Pengajuan Progress Tagihan")
                }
            }
        }

        if (billings.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.ReceiptLong,
                    title = "Belum Ada Pengajuan Tagihan",
                    subtitle = "Input termin progress tagihan dan ubah statusnya (Draft, Diajukan, Verifikasi, Disetujui, Dibayar)."
                )
            }
        } else {
            items(billings, key = { it.id }) { bill ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)),
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            StatusPill(bill.billingNumber, StatusTone.INFO)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                StatusPill(
                                    label = BillingStatus.fromRaw(bill.status).label,
                                    tone = billingStatusTone(bill.status)
                                )
                                if (canEdit) {
                                    IconButton(
                                        onClick = { editingBilling = bill },
                                        modifier = Modifier.minimumInteractiveComponentSize()
                                    ) {
                                        Icon(Icons.Rounded.Edit, contentDescription = "Edit tagihan")
                                    }
                                    IconButton(
                                        onClick = { deletingBilling = bill },
                                        modifier = Modifier.minimumInteractiveComponentSize()
                                    ) {
                                        Icon(Icons.Rounded.Delete, contentDescription = "Hapus tagihan", tint = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        }

                        Text(bill.termName, style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = "Nominal: ${FormatUtils.formatRupiah(bill.amount)} • Progress: ${FormatUtils.formatPercent(bill.progressPercent)}",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                        if (bill.submittedDate.isNotBlank()) {
                            Text("Tanggal Pengajuan: ${bill.submittedDate}", style = MaterialTheme.typography.bodySmall)
                        }
                        if (bill.notes.isNotBlank()) {
                            Text("Catatan: ${bill.notes}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }

                        if (canEdit) {
                            Text("Ubah Status Cepat:", style = MaterialTheme.typography.labelSmall)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                BillingStatus.entries.forEach { st ->
                                    FilterChip(
                                        selected = bill.status == st.name,
                                        onClick = { viewModel.quickUpdateBillingStatus(project, bill.id, st) },
                                        label = { Text(st.label) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showForm || editingBilling != null) {
        BillingFormDialog(
            initial = editingBilling,
            onDismiss = {
                showForm = false
                editingBilling = null
            },
            onSave = { number, term, pct, amt, date, status, notes ->
                viewModel.saveBilling(project, editingBilling?.id, number, term, pct, amt, date, status, notes)
                showForm = false
                editingBilling = null
            }
        )
    }

    deletingBilling?.let { bill ->
        ConfirmDeleteDialog(
            title = "Hapus Tagihan?",
            message = "Pengajuan '${bill.billingNumber} - ${bill.termName}' akan dihapus.",
            onConfirm = {
                viewModel.deleteBilling(bill.id)
                deletingBilling = null
            },
            onDismiss = { deletingBilling = null }
        )
    }
}

@Composable
private fun BillingFormDialog(
    initial: BillingSubmission?,
    onDismiss: () -> Unit,
    onSave: (String, String, Double, Long, String, BillingStatus, String) -> Unit
) {
    var number by remember { mutableStateOf(initial?.billingNumber ?: "") }
    var term by remember { mutableStateOf(initial?.termName ?: "") }
    var pctText by remember { mutableStateOf(initial?.progressPercent?.toString() ?: "30") }
    var amountText by remember { mutableStateOf(if (initial != null && initial.amount > 0) initial.amount.toString() else "") }
    var date by remember { mutableStateOf(initial?.submittedDate ?: ThursdayCalendarUtils.todayIso()) }
    var status by remember { mutableStateOf(BillingStatus.fromRaw(initial?.status)) }
    var notes by remember { mutableStateOf(initial?.notes ?: "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Input Pengajuan Tagihan" else "Edit Pengajuan Tagihan") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = number,
                    onValueChange = { number = it },
                    label = { Text("Nomor Pengajuan *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = term,
                    onValueChange = { term = it },
                    label = { Text("Nama Termin / Progress *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = pctText,
                        onValueChange = { pctText = it },
                        label = { Text("Progress (%)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = date,
                        onValueChange = { date = it },
                        label = { Text("Tgl Pengajuan") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Nominal Tagihan (Rp)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Status Tagihan", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    BillingStatus.entries.forEach { st ->
                        FilterChip(
                            selected = status == st,
                            onClick = { status = st },
                            label = { Text(st.label) }
                        )
                    }
                }
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Catatan") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        number,
                        term,
                        (pctText.toDoubleOrNull() ?: 0.0).coerceIn(0.0, 100.0),
                        amountText.toLongOrNull() ?: 0L,
                        date,
                        status,
                        notes
                    )
                },
                enabled = number.trim().isNotEmpty() && term.trim().isNotEmpty()
            ) {
                Text("Simpan")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}

@Composable
fun ShopdrawingTab(
    project: Project,
    shopdrawings: List<Shopdrawing>,
    canEdit: Boolean,
    viewModel: ProjectDetailViewModel,
    onOpenDrawing: (Shopdrawing) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var pendingTitleDialog by remember { mutableStateOf<Triple<String, ShopdrawingFileType, Pair<String, Int>>?>(null) }
    var deletingDrawing by remember { mutableStateOf<Shopdrawing?>(null) }

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val imported = withContext(Dispatchers.IO) {
                    importShopdrawingFromUri(context, uri)
                }
                imported.onSuccess { (fileName, fileType, relPath, pageCount) ->
                    pendingTitleDialog = Triple(fileName, fileType, relPath to pageCount)
                }
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (canEdit) {
            item {
                Button(
                    onClick = {
                        filePickerLauncher.launch(arrayOf("application/pdf", "image/jpeg", "image/png"))
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("upload_shopdrawing_button")
                ) {
                    Icon(Icons.Rounded.UploadFile, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Upload Shopdrawing (PDF / JPG) dari HP")
                }
            }
        }

        if (shopdrawings.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.Draw,
                    title = "Belum Ada Shopdrawing",
                    subtitle = "Upload file PDF atau JPG dari File Manager HP, lalu beri stabilo warna dan coretan huruf."
                )
            }
        } else {
            items(shopdrawings, key = { it.id }) { sd ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)),
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.large)
                        .clickable { onOpenDrawing(sd) }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(
                            color = if (sd.fileType == ShopdrawingFileType.PDF.name) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.primaryContainer,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                imageVector = if (sd.fileType == ShopdrawingFileType.PDF.name) Icons.Rounded.PictureAsPdf else Icons.Rounded.Image,
                                contentDescription = sd.fileType,
                                tint = if (sd.fileType == ShopdrawingFileType.PDF.name) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(sd.title, style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = "${sd.fileType} (${sd.pageCount} hal) • ${sd.strokes.size} stabilo/coretan • ${sd.textAnnotations.size} teks",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (canEdit) {
                            IconButton(
                                onClick = { deletingDrawing = sd },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(Icons.Rounded.Delete, contentDescription = "Hapus shopdrawing", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
        }
    }

    pendingTitleDialog?.let { (fileName, fileType, pathAndPages) ->
        var titleInput by remember { mutableStateOf(fileName.substringBeforeLast(".")) }
        AlertDialog(
            onDismissRequest = { pendingTitleDialog = null },
            title = { Text("Simpan Shopdrawing") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("File: $fileName (${fileType.label}, ${pathAndPages.second} halaman)", style = MaterialTheme.typography.bodySmall)
                    OutlinedTextField(
                        value = titleInput,
                        onValueChange = { titleInput = it },
                        label = { Text("Judul Gambar Kerja *") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.createShopdrawing(
                            project = project,
                            title = titleInput.trim(),
                            fileName = fileName,
                            fileType = fileType,
                            localFileUri = pathAndPages.first,
                            pageCount = pathAndPages.second
                        )
                        pendingTitleDialog = null
                    },
                    enabled = titleInput.trim().isNotEmpty()
                ) {
                    Text("Simpan & Buka")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingTitleDialog = null }) { Text("Batal") }
            }
        )
    }

    deletingDrawing?.let { sd ->
        ConfirmDeleteDialog(
            title = "Hapus Shopdrawing?",
            message = "Shopdrawing '${sd.title}' beserta coretannya akan dihapus.",
            onConfirm = {
                viewModel.deleteShopdrawing(sd.id)
                deletingDrawing = null
            },
            onDismiss = { deletingDrawing = null }
        )
    }
}

private fun importShopdrawingFromUri(
    context: Context,
    uri: Uri
): Result<ShopdrawingImportResult> {
    return try {
        val resolver = context.contentResolver
        val mime = resolver.getType(uri).orEmpty().lowercase()
        var displayName = "shopdrawing_${System.currentTimeMillis()}"
        resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) {
                    displayName = cursor.getString(idx) ?: displayName
                }
            }
        }
        val isPdf = mime.contains("pdf") || displayName.lowercase().endsWith(".pdf")
        val fileType = if (isPdf) ShopdrawingFileType.PDF else ShopdrawingFileType.JPG
        val safeFileName = "${System.currentTimeMillis()}_${displayName.replace(Regex("[^a-zA-Z0-9._-]"), "_")}"
        val dir = File(context.filesDir, "shopdrawings").apply { mkdirs() }
        val destFile = File(dir, safeFileName)

        resolver.openInputStream(uri)?.use { input ->
            FileOutputStream(destFile).use { output ->
                input.copyTo(output)
            }
        } ?: return Result.failure(IllegalStateException("Tidak dapat membaca file dari File Manager."))

        val pageCount = if (isPdf) {
            ParcelFileDescriptor.open(destFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { pdf -> pdf.pageCount.coerceAtLeast(1) }
            }
        } else 1

        Result.success(ShopdrawingImportResult(displayName, fileType, "shopdrawings/$safeFileName", pageCount))
    } catch (e: Exception) {
        Result.failure(e)
    }
}

private data class ShopdrawingImportResult(
    val fileName: String,
    val fileType: ShopdrawingFileType,
    val relativePath: String,
    val pageCount: Int
)

private operator fun ShopdrawingImportResult.component4(): Int = pageCount
