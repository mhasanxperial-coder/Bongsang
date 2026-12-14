package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.BillingStatus
import com.example.data.model.BillingSubmission
import com.example.data.model.FormatUtils
import com.example.data.model.GuestComment
import com.example.data.model.MonthlyRecap
import com.example.data.model.OknamItem
import com.example.data.model.Project
import com.example.data.model.ProjectWorker
import com.example.data.model.SessionRole
import com.example.data.model.Shopdrawing
import com.example.data.model.SpkDocument
import com.example.data.model.SpkStatus
import com.example.data.model.ThursdayCalendarUtils
import com.example.data.model.WeeklyRecap
import com.example.data.model.WorkerActiveStatus
import com.example.data.model.WorkerRole
import com.example.data.model.WorkerStatus
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ProgressMetricBar
import com.example.ui.components.StatusPill
import com.example.ui.components.StatusTone
import com.example.ui.components.billingStatusTone
import com.example.ui.viewmodel.ProjectDetailViewModel
import com.example.ui.viewmodel.UiState

private val ProjectModuleTabs = listOf(
    "Rekapan",
    "SPK",
    "Tim & Pekerja",
    "Oknam",
    "Rekap Kamis",
    "Tagihan",
    "Shopdrawing",
    "Komentar"
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProjectDetailScreen(
    viewModel: ProjectDetailViewModel,
    initialProject: Project,
    sessionRole: SessionRole,
    isVerifiedAdmin: Boolean,
    initialTabIndex: Int,
    onOpenShopdrawingEditor: (Shopdrawing, Boolean) -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    val projectState by viewModel.projectState.collectAsStateWithLifecycle()
    val spksState by viewModel.spksState.collectAsStateWithLifecycle()
    val workersState by viewModel.workersState.collectAsStateWithLifecycle()
    val oknamState by viewModel.oknamState.collectAsStateWithLifecycle()
    val weeklyState by viewModel.weeklyRecapsState.collectAsStateWithLifecycle()
    val monthlyState by viewModel.monthlyRecapsState.collectAsStateWithLifecycle()
    val billingsState by viewModel.billingsState.collectAsStateWithLifecycle()
    val shopdrawingsState by viewModel.shopdrawingsState.collectAsStateWithLifecycle()
    val commentsState by viewModel.commentsState.collectAsStateWithLifecycle()
    val actionMessage by viewModel.actionMessage.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(actionMessage) {
        actionMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearMessage()
        }
    }

    val project = (projectState as? UiState.Success)?.data ?: initialProject
    val canEdit = sessionRole != SessionRole.GUEST &&
        (project.ownerId == viewModel.currentUserId || (sessionRole == SessionRole.ADMIN && isVerifiedAdmin))

    var selectedTab by rememberSaveable(initialTabIndex) { mutableIntStateOf(initialTabIndex.coerceIn(0, ProjectModuleTabs.lastIndex)) }

    val spks = (spksState as? UiState.Success)?.data ?: emptyList()
    val workers = (workersState as? UiState.Success)?.data ?: emptyList()
    val oknamItems = (oknamState as? UiState.Success)?.data ?: emptyList()
    val weeklyRecaps = (weeklyState as? UiState.Success)?.data ?: emptyList()
    val monthlyRecaps = (monthlyState as? UiState.Success)?.data ?: emptyList()
    val billings = (billingsState as? UiState.Success)?.data ?: emptyList()
    val shopdrawings = (shopdrawingsState as? UiState.Success)?.data ?: emptyList()
    val comments = (commentsState as? UiState.Success)?.data ?: emptyList()

    // Mark comments read when owner opens Komentar tab
    LaunchedEffect(selectedTab, comments.size) {
        if (selectedTab == 7 && canEdit && comments.any { !it.readByOwner }) {
            viewModel.markProjectCommentsRead(comments)
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    titleContentColor = Color.White,
                    navigationIconContentColor = Color.White
                ),
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.minimumInteractiveComponentSize()) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Kembali ke daftar proyek")
                    }
                },
                title = {
                    Column {
                        Text(project.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            text = if (canEdit) "Mode Edit (Pemilik / Admin)" else "Mode Read-Only (${sessionRole.label})",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primaryContainer
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .widthIn(max = 900.dp)
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            PrimaryScrollableTabRow(
                selectedTabIndex = selectedTab,
                edgePadding = 12.dp
            ) {
                ProjectModuleTabs.forEachIndexed { index, title ->
                    Tab(
                        selected = selectedTab == index,
                        onClick = { selectedTab = index },
                        text = { Text(title) }
                    )
                }
            }

            when (selectedTab) {
                0 -> RekapKeseluruhanTab(project, spks, workers, oknamItems, weeklyRecaps, monthlyRecaps, billings)
                1 -> SpkTab(project, spks, canEdit, viewModel)
                2 -> WorkersTab(project, workers, canEdit, viewModel)
                3 -> OknamTab(project, oknamItems, canEdit, viewModel)
                4 -> RecapTab(project, weeklyRecaps, monthlyRecaps, canEdit, viewModel)
                5 -> BillingTab(project, billings, canEdit, viewModel)
                6 -> ShopdrawingTab(
                    project = project,
                    shopdrawings = shopdrawings,
                    canEdit = canEdit,
                    viewModel = viewModel,
                    onOpenDrawing = { sd -> onOpenShopdrawingEditor(sd, canEdit) }
                )
                7 -> GuestCommentsTab(
                    project = project,
                    comments = comments,
                    isLoading = commentsState is UiState.Loading,
                    sessionRole = sessionRole,
                    defaultAuthorName = viewModel.currentUserName,
                    onSendComment = { name, msg -> viewModel.postComment(project, name, sessionRole, msg) }
                )
            }
        }
    }
}

@Composable
private fun RekapKeseluruhanTab(
    project: Project,
    spks: List<SpkDocument>,
    workers: List<ProjectWorker>,
    oknamItems: List<OknamItem>,
    weeklyRecaps: List<WeeklyRecap>,
    monthlyRecaps: List<MonthlyRecap>,
    billings: List<BillingSubmission>
) {
    val context = LocalContext.current
    val picWorkers = workers.filter { it.role == WorkerRole.PENANGGUNG_JAWAB.name }
    val mandors = workers.filter { it.role == WorkerRole.MANDOR.name }
    val tukangKeneks = workers.filter { it.role == WorkerRole.PEKERJA.name }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary),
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
                        Text(
                            text = "REKAPAN KESELURUHAN PROYEK",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.secondaryContainer
                        )
                        IconButton(
                            onClick = {
                                val summaryText = buildExecutiveSummaryText(project, spks, workers, oknamItems, weeklyRecaps, monthlyRecaps, billings)
                                val intent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_SUBJECT, "Rekap Proyek ${project.name}")
                                    putExtra(Intent.EXTRA_TEXT, summaryText)
                                }
                                context.startActivity(Intent.createChooser(intent, "Bagikan Rekapan Proyek"))
                            }
                        ) {
                            Icon(Icons.Rounded.Share, contentDescription = "Bagikan rekapan", tint = Color.White)
                        }
                    }
                    Text(project.name, style = MaterialTheme.typography.headlineSmall, color = Color.White)
                    Text(
                        text = "Lokasi: ${project.location.ifBlank { "-" }} • Klien: ${project.clientName.ifBlank { "-" }}",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.85f)
                    )
                    Text(
                        text = "Penanggung Jawab: ${project.picName.ifBlank { project.ownerName }}" +
                            if (picWorkers.isNotEmpty()) " (${picWorkers.joinToString { it.name }})" else "",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        fontWeight = FontWeight.SemiBold
                    )
                    ProgressMetricBar(
                        label = "Progress Keseluruhan (Minggu Lalu ${FormatUtils.formatPercent(project.previousWeekPercent)} + Minggu Ini ${FormatUtils.formatPercent(project.currentWeekPercent)})",
                        percent = project.overallProgressPercent,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }
        }

        // 1. SPK Summary
        item {
            RecapSectionCard(title = "1. Surat Perintah Kerja (SPK) — ${spks.size} Dokumen") {
                if (spks.isEmpty()) {
                    Text("Belum ada SPK terdaftar.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    spks.forEach { spk ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${spk.spkNumber} • ${spk.title}", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "${spk.contractorName} • ${FormatUtils.formatRupiah(spk.contractValue)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            StatusPill(SpkStatus.fromRaw(spk.status).label, StatusTone.TEAL)
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
                    }
                }
            }
        }

        // 2. Mandor & Pekerja Summary
        item {
            RecapSectionCard(title = "2. Penanggung Jawab, Mandor & Pekerja (${workers.size})") {
                if (workers.isEmpty()) {
                    Text("Belum ada data tenaga kerja.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    Text(
                        text = "Ringkasan: ${picWorkers.size} PJ • ${mandors.size} Mandor • ${tukangKeneks.count { it.workerStatus == WorkerStatus.TUKANG.name }} Tukang • ${tukangKeneks.count { it.workerStatus == WorkerStatus.KENEK.name }} Kenek",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.height(6.dp))
                    workers.forEach { w ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("${w.name}${if (w.workArea.isNotBlank()) " (${w.workArea})" else ""}", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                StatusPill(WorkerStatus.fromRaw(w.workerStatus).label, StatusTone.INFO)
                                StatusPill(
                                    WorkerActiveStatus.fromRaw(w.activeStatus).label,
                                    if (w.activeStatus == WorkerActiveStatus.AKTIF.name) StatusTone.SUCCESS else StatusTone.NEUTRAL
                                )
                            }
                        }
                    }
                }
            }
        }

        // 3. Oknam Mingguan (Minggu Lalu, Minggu Ini, Total s/d Saat Ini)
        item {
            RecapSectionCard(title = "3. Oknam Mingguan (Tutup Buku Kamis: ${project.latestThursdayCutoff})") {
                if (oknamItems.isEmpty()) {
                    Text("Belum ada item oknam.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    oknamItems.forEach { item ->
                        Column(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                            Text("${item.groupName} • ${item.itemName}", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = "Minggu Lalu: ${FormatUtils.formatVolume(item.previousWeekVolume)} ${item.unit} (${FormatUtils.formatPercent(item.previousPercent)}) | " +
                                    "Minggu Ini: +${FormatUtils.formatVolume(item.currentWeekVolume)} ${item.unit} (${FormatUtils.formatPercent(item.currentWeekPercent)}) | " +
                                    "Total s/d Ini: ${FormatUtils.formatVolume(item.cumulativeVolume)}/${FormatUtils.formatVolume(item.targetVolume)} ${item.unit} (${FormatUtils.formatPercent(item.cumulativePercent)})",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
                    }
                }
            }
        }

        // 4. Rekapitulasi Progres Mingguan & Bulanan
        item {
            RecapSectionCard(title = "4. Rekapitulasi Progres Mingguan & Bulanan") {
                val latestWeek = weeklyRecaps.firstOrNull()
                val latestMonth = monthlyRecaps.firstOrNull()
                if (latestWeek == null && latestMonth == null) {
                    Text("Belum ada rekap mingguan/bulanan.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    latestWeek?.let { w ->
                        Text("Mingguan (${w.weekLabel}): Kumulatif ${FormatUtils.formatPercent(w.cumulativePercent)} (Minggu ini +${FormatUtils.formatPercent(w.currentWeekPercent)})", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                    }
                    latestMonth?.let { m ->
                        Spacer(Modifier.height(4.dp))
                        Text("Bulanan (${m.monthLabel}): Kumulatif ${FormatUtils.formatPercent(m.cumulativePercent)} (${m.thursdayClosingCount}x Tutup Buku Kamis)", style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }

        // 5. Status Progress Tagihan
        item {
            RecapSectionCard(title = "5. Status Progress Tagihan (${billings.size} Pengajuan)") {
                if (billings.isEmpty()) {
                    Text("Belum ada pengajuan progress tagihan.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    billings.forEach { b ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${b.billingNumber} • ${b.termName}", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "${FormatUtils.formatRupiah(b.amount)} (${FormatUtils.formatPercent(b.progressPercent)})",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            StatusPill(
                                BillingStatus.fromRaw(b.status).label,
                                billingStatusTone(b.status)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RecapSectionCard(
    title: String,
    content: @Composable () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)),
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
            content()
        }
    }
}

@Composable
private fun GuestCommentsTab(
    project: Project,
    comments: List<GuestComment>,
    isLoading: Boolean,
    sessionRole: SessionRole,
    defaultAuthorName: String,
    onSendComment: (String, String) -> Unit
) {
    var authorName by remember { mutableStateOf(defaultAuthorName) }
    var message by remember { mutableStateOf("") }

    Column(modifier = Modifier.fillMaxSize()) {
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 3.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = if (sessionRole == SessionRole.GUEST) "Kirim Komentar Tamu (Notifikasi ke User Pemilik Proyek)" else "Diskusi & Komentar Tamu",
                    style = MaterialTheme.typography.titleSmall
                )
                OutlinedTextField(
                    value = authorName,
                    onValueChange = { authorName = it },
                    label = { Text("Nama Pengirim") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = message,
                        onValueChange = { message = it },
                        label = { Text("Tulis komentar untuk proyek ${project.name}...") },
                        maxLines = 3,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("comment_message_input")
                    )
                    Button(
                        onClick = {
                            if (message.trim().isNotEmpty()) {
                                onSendComment(authorName, message)
                                message = ""
                            }
                        },
                        enabled = message.trim().isNotEmpty(),
                        modifier = Modifier.testTag("send_comment_button")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Kirim komentar")
                    }
                }
            }
        }

        if (isLoading) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        } else if (comments.isEmpty()) {
            Box(modifier = Modifier.padding(16.dp)) {
                EmptyStateCard(
                    icon = Icons.Rounded.ChatBubbleOutline,
                    title = "Belum Ada Komentar",
                    subtitle = "Tamu yang melihat proyek dapat memberikan catatan atau komentar di sini."
                )
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(comments, key = { it.id }) { cmt ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)),
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(cmt.authorName, style = MaterialTheme.typography.titleSmall)
                                StatusPill(
                                    label = cmt.authorRole,
                                    tone = if (cmt.authorRole == "TAMU") StatusTone.WARNING else StatusTone.INFO
                                )
                            }
                            Text(cmt.message, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
        }
    }
}

private fun buildExecutiveSummaryText(
    project: Project,
    spks: List<SpkDocument>,
    workers: List<ProjectWorker>,
    oknamItems: List<OknamItem>,
    weeklyRecaps: List<WeeklyRecap>,
    monthlyRecaps: List<MonthlyRecap>,
    billings: List<BillingSubmission>
): String = buildString {
    appendLine("=== REKAPAN PROYEK SITE MANAGER BNB ===")
    appendLine("Nama Proyek: ${project.name}")
    appendLine("Penanggung Jawab: ${project.picName.ifBlank { project.ownerName }}")
    appendLine("Lokasi: ${project.location}")
    appendLine("Progress Total: ${FormatUtils.formatPercent(project.overallProgressPercent)}")
    appendLine()
    appendLine("SPK (${spks.size}):")
    spks.forEach { appendLine("- ${it.spkNumber}: ${it.title} (${it.contractorName}) - ${FormatUtils.formatRupiah(it.contractValue)} [${it.status}]") }
    appendLine()
    appendLine("Tim & Pekerja (${workers.size}):")
    workers.forEach { appendLine("- ${it.name} [${WorkerStatus.fromRaw(it.workerStatus).label}] (${WorkerActiveStatus.fromRaw(it.activeStatus).label})") }
    appendLine()
    appendLine("Oknam Mingguan (${ThursdayCalendarUtils.formatThursdayLabelFromKey(project.latestThursdayCutoff)}):")
    oknamItems.forEach {
        appendLine("- [${it.groupName}] ${it.itemName}: Lalu ${FormatUtils.formatVolume(it.previousWeekVolume)}, Ini +${FormatUtils.formatVolume(it.currentWeekVolume)}, Total ${FormatUtils.formatVolume(it.cumulativeVolume)}/${FormatUtils.formatVolume(it.targetVolume)} ${it.unit} (${FormatUtils.formatPercent(it.cumulativePercent)})")
    }
    appendLine()
    weeklyRecaps.firstOrNull()?.let {
        appendLine("Rekap Mingguan: ${it.weekLabel} -> ${FormatUtils.formatPercent(it.cumulativePercent)}")
    }
    monthlyRecaps.firstOrNull()?.let {
        appendLine("Rekap Bulanan: ${it.monthLabel} -> ${FormatUtils.formatPercent(it.cumulativePercent)}")
    }
    appendLine()
    appendLine("Status Tagihan (${billings.size}):")
    billings.forEach { appendLine("- ${it.billingNumber} (${it.termName}): ${FormatUtils.formatRupiah(it.amount)} [${BillingStatus.fromRaw(it.status).label}]") }
}
