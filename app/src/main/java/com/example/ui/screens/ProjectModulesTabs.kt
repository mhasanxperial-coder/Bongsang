package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.rounded.Assignment
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Engineering
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.FormatUtils
import com.example.data.model.OknamItem
import com.example.data.model.Project
import com.example.data.model.ProjectWorker
import com.example.data.model.SpkDocument
import com.example.data.model.SpkStatus
import com.example.data.model.ThursdayCalendarUtils
import com.example.data.model.WorkerActiveStatus
import com.example.data.model.WorkerRole
import com.example.data.model.WorkerStatus
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ProgressMetricBar
import com.example.ui.components.StatusPill
import com.example.ui.components.StatusTone
import com.example.ui.viewmodel.ProjectDetailViewModel

@Composable
fun SpkTab(
    project: Project,
    spks: List<SpkDocument>,
    canEdit: Boolean,
    viewModel: ProjectDetailViewModel
) {
    var showForm by remember { mutableStateOf(false) }
    var editingSpk by remember { mutableStateOf<SpkDocument?>(null) }
    var deletingSpk by remember { mutableStateOf<SpkDocument?>(null) }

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
                        .testTag("add_spk_button")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Input SPK Baru")
                }
            }
        }

        if (spks.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.Assignment,
                    title = "Belum Ada Data SPK",
                    subtitle = if (canEdit) "Tambahkan Surat Perintah Kerja (SPK) beserta nilai kontrak & jadwal." else "Belum ada SPK yang diinput untuk proyek ini."
                )
            }
        } else {
            items(spks, key = { it.id }) { spk ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)),
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            StatusPill(
                                label = spk.spkNumber,
                                tone = StatusTone.INFO
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                StatusPill(
                                    label = SpkStatus.fromRaw(spk.status).label,
                                    tone = when (SpkStatus.fromRaw(spk.status)) {
                                        SpkStatus.AKTIF -> StatusTone.TEAL
                                        SpkStatus.SELESAI -> StatusTone.SUCCESS
                                        SpkStatus.DRAFT -> StatusTone.NEUTRAL
                                    }
                                )
                                if (canEdit) {
                                    IconButton(
                                        onClick = { editingSpk = spk },
                                        modifier = Modifier.minimumInteractiveComponentSize()
                                    ) {
                                        Icon(Icons.Rounded.Edit, contentDescription = "Edit SPK")
                                    }
                                    IconButton(
                                        onClick = { deletingSpk = spk },
                                        modifier = Modifier.minimumInteractiveComponentSize()
                                    ) {
                                        Icon(Icons.Rounded.Delete, contentDescription = "Hapus SPK", tint = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        }
                        Text(spk.title, style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = "Pelaksana: ${spk.contractorName}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "Nilai Kontrak: ${FormatUtils.formatRupiah(spk.contractValue)}",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                        if (spk.startDate.isNotBlank() || spk.endDate.isNotBlank()) {
                            Text(
                                text = "Periode: ${spk.startDate} s/d ${spk.endDate}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (spk.scopeOfWork.isNotBlank()) {
                            Text(spk.scopeOfWork, style = MaterialTheme.typography.bodySmall)
                        }
                        if (spk.notes.isNotBlank()) {
                            Text(
                                text = "Catatan: ${spk.notes}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }

    if (showForm || editingSpk != null) {
        SpkFormDialog(
            initial = editingSpk,
            onDismiss = {
                showForm = false
                editingSpk = null
            },
            onSave = { number, title, contractor, scope, value, start, end, status, notes ->
                viewModel.saveSpk(project, editingSpk?.id, number, title, contractor, scope, value, start, end, status, notes)
                showForm = false
                editingSpk = null
            }
        )
    }

    deletingSpk?.let { spk ->
        ConfirmDeleteDialog(
            title = "Hapus SPK?",
            message = "SPK '${spk.spkNumber} - ${spk.title}' akan dihapus permanen.",
            onConfirm = {
                viewModel.deleteSpk(spk.id)
                deletingSpk = null
            },
            onDismiss = { deletingSpk = null }
        )
    }
}

@Composable
private fun SpkFormDialog(
    initial: SpkDocument?,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String, Long, String, String, SpkStatus, String) -> Unit
) {
    var spkNumber by remember { mutableStateOf(initial?.spkNumber ?: "") }
    var title by remember { mutableStateOf(initial?.title ?: "") }
    var contractor by remember { mutableStateOf(initial?.contractorName ?: "") }
    var scope by remember { mutableStateOf(initial?.scopeOfWork ?: "") }
    var valueText by remember { mutableStateOf(if (initial != null && initial.contractValue > 0) initial.contractValue.toString() else "") }
    var startDate by remember { mutableStateOf(initial?.startDate ?: ThursdayCalendarUtils.todayIso()) }
    var endDate by remember { mutableStateOf(initial?.endDate ?: "") }
    var status by remember { mutableStateOf(SpkStatus.fromRaw(initial?.status)) }
    var notes by remember { mutableStateOf(initial?.notes ?: "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Input SPK Baru" else "Edit SPK") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = spkNumber,
                    onValueChange = { spkNumber = it },
                    label = { Text("Nomor SPK *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Judul Pekerjaan SPK *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = contractor,
                    onValueChange = { contractor = it },
                    label = { Text("Nama Pelaksana / Kontraktor *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = valueText,
                    onValueChange = { valueText = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Nilai Kontrak (Rp)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = scope,
                    onValueChange = { scope = it },
                    label = { Text("Lingkup Pekerjaan") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = startDate,
                        onValueChange = { startDate = it },
                        label = { Text("Tgl Mulai") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = endDate,
                        onValueChange = { endDate = it },
                        label = { Text("Tgl Selesai") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Text("Status SPK", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SpkStatus.entries.forEach { st ->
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
                        spkNumber,
                        title,
                        contractor,
                        scope,
                        valueText.toLongOrNull() ?: 0L,
                        startDate,
                        endDate,
                        status,
                        notes
                    )
                },
                enabled = spkNumber.trim().isNotEmpty() && title.trim().length >= 2 && contractor.trim().isNotEmpty()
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
fun WorkersTab(
    project: Project,
    workers: List<ProjectWorker>,
    canEdit: Boolean,
    viewModel: ProjectDetailViewModel
) {
    var filterRole by remember { mutableStateOf<String>("SEMUA") }
    var showForm by remember { mutableStateOf(false) }
    var editingWorker by remember { mutableStateOf<ProjectWorker?>(null) }
    var deletingWorker by remember { mutableStateOf<ProjectWorker?>(null) }

    val filtered = workers.filter { w ->
        when (filterRole) {
            "PJ" -> w.role == WorkerRole.PENANGGUNG_JAWAB.name
            "MANDOR" -> w.role == WorkerRole.MANDOR.name
            "TUKANG" -> w.role == WorkerRole.PEKERJA.name && w.workerStatus == WorkerStatus.TUKANG.name
            "KENEK" -> w.role == WorkerRole.PEKERJA.name && w.workerStatus == WorkerStatus.KENEK.name
            else -> true
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    "SEMUA" to "Semua (${workers.size})",
                    "PJ" to "Penanggung Jawab",
                    "MANDOR" to "Mandor",
                    "TUKANG" to "Tukang",
                    "KENEK" to "Kenek"
                ).forEach { (key, label) ->
                    FilterChip(
                        selected = filterRole == key,
                        onClick = { filterRole = key },
                        label = { Text(label) }
                    )
                }
            }
        }

        if (canEdit) {
            item {
                Button(
                    onClick = { showForm = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("add_worker_button")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Tambah Penanggung Jawab / Mandor / Pekerja")
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.Engineering,
                    title = "Belum Ada Personil Proyek",
                    subtitle = "Tambahkan nama Penanggung Jawab, Mandor, dan Pekerja (Tukang / Kenek)."
                )
            }
        } else {
            items(filtered, key = { it.id }) { worker ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)),
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                StatusPill(
                                    label = WorkerStatus.fromRaw(worker.workerStatus).label,
                                    tone = when (WorkerStatus.fromRaw(worker.workerStatus)) {
                                        WorkerStatus.PENANGGUNG_JAWAB -> StatusTone.INFO
                                        WorkerStatus.MANDOR -> StatusTone.WARNING
                                        WorkerStatus.TUKANG -> StatusTone.TEAL
                                        WorkerStatus.KENEK -> StatusTone.NEUTRAL
                                    }
                                )
                                StatusPill(
                                    label = WorkerActiveStatus.fromRaw(worker.activeStatus).label,
                                    tone = when (WorkerActiveStatus.fromRaw(worker.activeStatus)) {
                                        WorkerActiveStatus.AKTIF -> StatusTone.SUCCESS
                                        WorkerActiveStatus.LIBUR -> StatusTone.WARNING
                                        WorkerActiveStatus.SELESAI -> StatusTone.NEUTRAL
                                    }
                                )
                            }
                            Text(worker.name, style = MaterialTheme.typography.titleMedium)
                            if (worker.workArea.isNotBlank()) {
                                Text(
                                    text = "Area: ${worker.workArea}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (worker.notes.isNotBlank()) {
                                Text(worker.notes, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                        if (canEdit) {
                            Row {
                                IconButton(
                                    onClick = { editingWorker = worker },
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Icon(Icons.Rounded.Edit, contentDescription = "Edit personil")
                                }
                                IconButton(
                                    onClick = { deletingWorker = worker },
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Icon(Icons.Rounded.Delete, contentDescription = "Hapus personil", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showForm || editingWorker != null) {
        WorkerFormDialog(
            initial = editingWorker,
            onDismiss = {
                showForm = false
                editingWorker = null
            },
            onSave = { name, role, workerStatus, area, activeStatus, notes ->
                viewModel.saveWorker(project, editingWorker?.id, name, role, workerStatus, area, activeStatus, notes)
                showForm = false
                editingWorker = null
            }
        )
    }

    deletingWorker?.let { w ->
        ConfirmDeleteDialog(
            title = "Hapus Personil?",
            message = "Data '${w.name}' (${WorkerStatus.fromRaw(w.workerStatus).label}) akan dihapus.",
            onConfirm = {
                viewModel.deleteWorker(w.id)
                deletingWorker = null
            },
            onDismiss = { deletingWorker = null }
        )
    }
}

@Composable
private fun WorkerFormDialog(
    initial: ProjectWorker?,
    onDismiss: () -> Unit,
    onSave: (String, WorkerRole, WorkerStatus, String, WorkerActiveStatus, String) -> Unit
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var role by remember { mutableStateOf(WorkerRole.fromRaw(initial?.role)) }
    var workerStatus by remember { mutableStateOf(WorkerStatus.fromRaw(initial?.workerStatus)) }
    var area by remember { mutableStateOf(initial?.workArea ?: "") }
    var activeStatus by remember { mutableStateOf(WorkerActiveStatus.fromRaw(initial?.activeStatus)) }
    var notes by remember { mutableStateOf(initial?.notes ?: "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Tambah Personil Proyek" else "Edit Data Personil") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nama Lengkap *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Jabatan / Peran", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    WorkerRole.entries.forEach { r ->
                        FilterChip(
                            selected = role == r,
                            onClick = {
                                role = r
                                workerStatus = when (r) {
                                    WorkerRole.PENANGGUNG_JAWAB -> WorkerStatus.PENANGGUNG_JAWAB
                                    WorkerRole.MANDOR -> WorkerStatus.MANDOR
                                    WorkerRole.PEKERJA -> if (workerStatus == WorkerStatus.KENEK) WorkerStatus.KENEK else WorkerStatus.TUKANG
                                }
                            },
                            label = { Text(r.label) }
                        )
                    }
                }
                if (role == WorkerRole.PEKERJA) {
                    Text("Status Pekerja (Tukang / Kenek)", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(WorkerStatus.TUKANG, WorkerStatus.KENEK).forEach { ws ->
                            FilterChip(
                                selected = workerStatus == ws,
                                onClick = { workerStatus = ws },
                                label = { Text(ws.label) }
                            )
                        }
                    }
                }
                Text("Status Kehadiran", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    WorkerActiveStatus.entries.forEach { st ->
                        FilterChip(
                            selected = activeStatus == st,
                            onClick = { activeStatus = st },
                            label = { Text(st.label) }
                        )
                    }
                }
                OutlinedTextField(
                    value = area,
                    onValueChange = { area = it },
                    label = { Text("Area Kerja / Divisi") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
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
                onClick = { onSave(name, role, workerStatus, area, activeStatus, notes) },
                enabled = name.trim().isNotEmpty()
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
fun OknamTab(
    project: Project,
    oknamItems: List<OknamItem>,
    canEdit: Boolean,
    viewModel: ProjectDetailViewModel
) {
    var showForm by remember { mutableStateOf(false) }
    var editingItem by remember { mutableStateOf<OknamItem?>(null) }
    var deletingItem by remember { mutableStateOf<OknamItem?>(null) }
    var selectedGroupFilter by remember { mutableStateOf("SEMUA") }

    val groups = remember(oknamItems) {
        oknamItems.map { it.groupName.ifBlank { "Umum" } }.distinct().sorted()
    }
    val visibleItems = oknamItems.filter {
        selectedGroupFilter == "SEMUA" || it.groupName == selectedGroupFilter
    }
    val grouped = visibleItems.groupBy { it.groupName.ifBlank { "Umum" } }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(
                        text = "Periode Tutup Buku Kamis: ${ThursdayCalendarUtils.formatThursdayLabelFromKey(project.latestThursdayCutoff)}",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                    Text(
                        text = "Setiap perubahan oknam terinput otomatis ke Rekap Mingguan & Bulanan.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
            }
        }

        if (groups.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = selectedGroupFilter == "SEMUA",
                        onClick = { selectedGroupFilter = "SEMUA" },
                        label = { Text("Semua Kelompok") }
                    )
                    groups.forEach { grp ->
                        FilterChip(
                            selected = selectedGroupFilter == grp,
                            onClick = { selectedGroupFilter = grp },
                            label = { Text(grp) }
                        )
                    }
                }
            }
        }

        if (canEdit) {
            item {
                Button(
                    onClick = { showForm = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("add_oknam_button")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Tambah Item Pekerjaan Oknam")
                }
            }
        }

        if (grouped.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.Build,
                    title = "Belum Ada Item Oknam",
                    subtitle = "Tambahkan item pekerjaan & kelompokkan berdasarkan jenis pekerjaan (Struktur, Dinding, MEP, dll)."
                )
            }
        } else {
            grouped.forEach { (groupName, itemsInGroup) ->
                item(key = "header_$groupName") {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(top = 4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Folder,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "$groupName (${itemsInGroup.size} item)",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                items(itemsInGroup, key = { it.id }) { item ->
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
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(item.itemName, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        text = "Target: ${FormatUtils.formatVolume(item.targetVolume)} ${item.unit} • Harga: ${FormatUtils.formatRupiah(item.unitPrice)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (canEdit) {
                                    Row {
                                        IconButton(
                                            onClick = { editingItem = item },
                                            modifier = Modifier.minimumInteractiveComponentSize()
                                        ) {
                                            Icon(Icons.Rounded.Edit, contentDescription = "Edit oknam")
                                        }
                                        IconButton(
                                            onClick = { deletingItem = item },
                                            modifier = Modifier.minimumInteractiveComponentSize()
                                        ) {
                                            Icon(Icons.Rounded.Delete, contentDescription = "Hapus oknam", tint = MaterialTheme.colorScheme.error)
                                        }
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Column(modifier = Modifier.padding(8.dp)) {
                                        Text("Minggu Lalu", style = MaterialTheme.typography.labelSmall)
                                        Text(
                                            text = "${FormatUtils.formatVolume(item.previousWeekVolume)} ${item.unit}",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                                Surface(
                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Column(modifier = Modifier.padding(8.dp)) {
                                        Text("Minggu Ini", style = MaterialTheme.typography.labelSmall)
                                        Text(
                                            text = "+${FormatUtils.formatVolume(item.currentWeekVolume)} ${item.unit}",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                                Surface(
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Column(modifier = Modifier.padding(8.dp)) {
                                        Text("Total s/d Ini", style = MaterialTheme.typography.labelSmall)
                                        Text(
                                            text = "${FormatUtils.formatVolume(item.cumulativeVolume)} ${item.unit}",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }

                            ProgressMetricBar(
                                label = "Capaian Kumulatif",
                                percent = item.cumulativePercent,
                                color = MaterialTheme.colorScheme.tertiary
                            )
                        }
                    }
                }
            }
        }
    }

    if (showForm || editingItem != null) {
        OknamFormDialog(
            initial = editingItem,
            existingGroups = groups.ifEmpty { listOf("Pekerjaan Persiapan", "Pekerjaan Struktur", "Pekerjaan Dinding", "Pekerjaan Finishing", "Pekerjaan MEP") },
            onDismiss = {
                showForm = false
                editingItem = null
            },
            onSave = { grp, name, unit, target, prev, curr, price, weight ->
                viewModel.saveOknamItem(project, editingItem?.id, grp, name, unit, target, prev, curr, price, weight)
                showForm = false
                editingItem = null
            }
        )
    }

    deletingItem?.let { item ->
        ConfirmDeleteDialog(
            title = "Hapus Item Oknam?",
            message = "Item '${item.itemName}' akan dihapus dan rekap mingguan/bulanan akan dihitung ulang.",
            onConfirm = {
                viewModel.deleteOknamItem(project, item.id)
                deletingItem = null
            },
            onDismiss = { deletingItem = null }
        )
    }
}

@Composable
private fun OknamFormDialog(
    initial: OknamItem?,
    existingGroups: List<String>,
    onDismiss: () -> Unit,
    onSave: (String, String, String, Double, Double, Double, Long, Double) -> Unit
) {
    var groupName by remember { mutableStateOf(initial?.groupName ?: existingGroups.firstOrNull() ?: "Pekerjaan Struktur") }
    var itemName by remember { mutableStateOf(initial?.itemName ?: "") }
    var unit by remember { mutableStateOf(initial?.unit ?: "m2") }
    var targetText by remember { mutableStateOf(initial?.targetVolume?.toString() ?: "100") }
    var prevText by remember { mutableStateOf(initial?.previousWeekVolume?.toString() ?: "0") }
    var currText by remember { mutableStateOf(initial?.currentWeekVolume?.toString() ?: "0") }
    var priceText by remember { mutableStateOf(if (initial != null && initial.unitPrice > 0) initial.unitPrice.toString() else "0") }
    var weightText by remember { mutableStateOf(initial?.weightPercent?.toString() ?: "0") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Tambah Item Oknam" else "Edit Item Oknam") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Pilih atau tulis Kelompok Pekerjaan:", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    existingGroups.forEach { grp ->
                        FilterChip(
                            selected = groupName == grp,
                            onClick = { groupName = grp },
                            label = { Text(grp) }
                        )
                    }
                }
                OutlinedTextField(
                    value = groupName,
                    onValueChange = { groupName = it },
                    label = { Text("Kelompok Pekerjaan *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = itemName,
                    onValueChange = { itemName = it },
                    label = { Text("Nama Item Pekerjaan *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = targetText,
                        onValueChange = { targetText = it },
                        label = { Text("Vol Target *") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = unit,
                        onValueChange = { unit = it },
                        label = { Text("Satuan *") },
                        singleLine = true,
                        modifier = Modifier.weight(0.7f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = prevText,
                        onValueChange = { prevText = it },
                        label = { Text("Vol Minggu Lalu") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = currText,
                        onValueChange = { currText = it },
                        label = { Text("Vol Minggu Ini") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = priceText,
                        onValueChange = { priceText = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Harga Satuan (Rp)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = weightText,
                        onValueChange = { weightText = it },
                        label = { Text("Bobot (%)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(0.8f)
                    )
                }
            }
        },
        confirmButton = {
            val targetVal = targetText.toDoubleOrNull() ?: 0.0
            Button(
                onClick = {
                    onSave(
                        groupName,
                        itemName,
                        unit,
                        targetVal,
                        (prevText.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0),
                        (currText.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0),
                        priceText.toLongOrNull() ?: 0L,
                        (weightText.toDoubleOrNull() ?: 0.0).coerceIn(0.0, 100.0)
                    )
                },
                enabled = groupName.trim().isNotEmpty() && itemName.trim().isNotEmpty() && unit.trim().isNotEmpty() && targetVal > 0.0
            ) {
                Text("Simpan")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}
