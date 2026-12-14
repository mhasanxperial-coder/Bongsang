package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Apartment
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.GuestComment
import com.example.data.model.Project
import com.example.data.model.ProjectStatus
import com.example.data.model.SessionRole
import com.example.data.model.ThursdayCalendarUtils
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.GuestCommentBubbleOverlay
import com.example.ui.components.ProgressMetricBar
import com.example.ui.components.StatusPill
import com.example.ui.components.StatusTone
import com.example.ui.components.billingStatusTone
import com.example.ui.viewmodel.ProjectListViewModel
import com.example.ui.viewmodel.UiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProjectListScreen(
    viewModel: ProjectListViewModel,
    onOpenProject: (Project, Int) -> Unit,
    onSignOut: () -> Unit
) {
    val sessionRole by viewModel.sessionRole.collectAsStateWithLifecycle()
    val isVerifiedAdmin by viewModel.isVerifiedAdmin.collectAsStateWithLifecycle()
    val publicProjectsState by viewModel.publicProjects.collectAsStateWithLifecycle()
    val myProjectsState by viewModel.myProjects.collectAsStateWithLifecycle()
    val adminProjectsState by viewModel.adminProjects.collectAsStateWithLifecycle()
    val unreadCommentsState by viewModel.unreadOwnerComments.collectAsStateWithLifecycle()
    val dismissedBubbleIds by viewModel.dismissedBubbleIds.collectAsStateWithLifecycle()
    val actionMessage by viewModel.actionMessage.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(actionMessage) {
        actionMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearMessage()
        }
    }

    var selectedTab by remember(sessionRole) {
        mutableIntStateOf(
            when (sessionRole) {
                SessionRole.GUEST -> 0
                SessionRole.USER -> 0
                SessionRole.ADMIN -> if (isVerifiedAdmin) 2 else 0
            }
        )
    }
    var searchQuery by remember { mutableStateOf("") }
    var roleMenuExpanded by remember { mutableStateOf(false) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var editingProject by remember { mutableStateOf<Project?>(null) }
    var deletingProject by remember { mutableStateOf<Project?>(null) }
    var commentingProject by remember { mutableStateOf<Project?>(null) }

    val unreadComments = when (val st = unreadCommentsState) {
        is UiState.Success -> st.data.filter { it.id !in dismissedBubbleIds }
        else -> emptyList()
    }

    // Rule 2: Popup gelembung notifikasi hanya user yang bisa lihat (NEVER shown in Guest mode!)
    val showBubbleForUser = sessionRole != SessionRole.GUEST && unreadComments.isNotEmpty()

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    titleContentColor = Color.White,
                    actionIconContentColor = Color.White
                ),
                title = {
                    Column {
                        Text(
                            text = "Site Manager BNB",
                            style = MaterialTheme.typography.titleLarge,
                            color = Color.White
                        )
                        Text(
                            text = "${viewModel.currentUserName} • ${sessionRole.label}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primaryContainer,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                actions = {
                    Box {
                        IconButton(
                            onClick = { roleMenuExpanded = true },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("switch_role_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SwapHoriz,
                                contentDescription = "Ganti mode akses"
                            )
                        }
                        DropdownMenu(
                            expanded = roleMenuExpanded,
                            onDismissRequest = { roleMenuExpanded = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Mode User (Pemilik Proyek)") },
                                onClick = {
                                    roleMenuExpanded = false
                                    viewModel.switchRole(SessionRole.USER)
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Mode Tamu (Guest View)") },
                                onClick = {
                                    roleMenuExpanded = false
                                    viewModel.switchRole(SessionRole.GUEST)
                                }
                            )
                            if (isVerifiedAdmin) {
                                DropdownMenuItem(
                                    text = { Text("Mode Admin") },
                                    onClick = {
                                        roleMenuExpanded = false
                                        viewModel.switchRole(SessionRole.ADMIN)
                                    }
                                )
                            }
                        }
                    }
                    IconButton(
                        onClick = onSignOut,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("sign_out_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Logout,
                            contentDescription = "Keluar akun"
                        )
                    }
                }
            )
        },
        floatingActionButton = {
            if (sessionRole != SessionRole.GUEST) {
                FloatingActionButton(
                    onClick = { showCreateDialog = true },
                    containerColor = MaterialTheme.colorScheme.secondary,
                    contentColor = Color.White,
                    modifier = Modifier.testTag("add_project_fab")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = "Tambah proyek baru"
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 840.dp)
                    .fillMaxSize()
                    .align(Alignment.TopCenter)
            ) {
                // Role Banner
                Surface(
                    color = if (sessionRole == SessionRole.GUEST) {
                        MaterialTheme.colorScheme.secondaryContainer
                    } else {
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = when (sessionRole) {
                                SessionRole.GUEST -> "Mode Tamu: Lihat daftar proyek & beri komentar (read-only)."
                                SessionRole.ADMIN -> "Mode Admin: Supervisi seluruh proyek aktif."
                                SessionRole.USER -> "Mode User: Anda hanya dapat mengedit proyek milik sendiri."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        StatusPill(
                            label = "Kamis: ${ThursdayCalendarUtils.currentThursdayKey()}",
                            tone = StatusTone.TEAL
                        )
                    }
                }

                // Tabs
                if (sessionRole == SessionRole.GUEST) {
                    PrimaryTabRow(selectedTabIndex = 0) {
                        Tab(
                            selected = true,
                            onClick = { selectedTab = 0 },
                            text = { Text("Daftar Proyek (Tamu)") }
                        )
                    }
                } else {
                    val tabTitles = buildList {
                        add("Proyek Saya")
                        add("Semua Proyek (Tamu)")
                        if (isVerifiedAdmin && sessionRole == SessionRole.ADMIN) {
                            add("Panel Admin")
                        }
                    }
                    val safeTab = selectedTab.coerceIn(0, tabTitles.lastIndex)
                    PrimaryTabRow(selectedTabIndex = safeTab) {
                        tabTitles.forEachIndexed { idx, title ->
                            Tab(
                                selected = safeTab == idx,
                                onClick = { selectedTab = idx },
                                text = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                            )
                        }
                    }
                }

                // Search bar
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    leadingIcon = {
                        Icon(Icons.Rounded.Search, contentDescription = null)
                    },
                    placeholder = { Text("Cari nama proyek, lokasi, atau penanggung jawab...") },
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                        .testTag("project_search_input")
                )

                val activeState: UiState<List<Project>> = when {
                    sessionRole == SessionRole.GUEST -> publicProjectsState
                    selectedTab == 0 -> myProjectsState
                    selectedTab == 1 -> publicProjectsState
                    else -> adminProjectsState
                }

                when (activeState) {
                    is UiState.Loading -> {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator()
                        }
                    }
                    is UiState.Error -> {
                        EmptyStateCard(
                            icon = Icons.Rounded.Apartment,
                            title = "Gagal Memuat Daftar Proyek",
                            subtitle = activeState.message,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                    is UiState.Success -> {
                        val filtered = activeState.data.filter { proj ->
                            if (searchQuery.isBlank()) true
                            else {
                                val q = searchQuery.trim().lowercase()
                                proj.name.lowercase().contains(q) ||
                                    proj.location.lowercase().contains(q) ||
                                    proj.picName.lowercase().contains(q)
                            }
                        }

                        if (filtered.isEmpty()) {
                            EmptyStateCard(
                                icon = Icons.Rounded.Apartment,
                                title = if (sessionRole == SessionRole.GUEST) "Belum Ada Proyek Publik" else "Belum Ada Proyek",
                                subtitle = if (sessionRole == SessionRole.GUEST) {
                                    "Proyek yang dibagikan ke tamu akan muncul di sini."
                                } else {
                                    "Tekan tombol + untuk membuat proyek baru dan kelola SPK, pekerja, oknam, serta shopdrawing."
                                },
                                actionLabel = if (sessionRole != SessionRole.GUEST) "Buat Proyek Pertama" else null,
                                onAction = if (sessionRole != SessionRole.GUEST) {
                                    { showCreateDialog = true }
                                } else null,
                                modifier = Modifier.padding(16.dp)
                            )
                        } else {
                            LazyColumn(
                                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 96.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                items(filtered, key = { it.id }) { project ->
                                    val canEdit = sessionRole != SessionRole.GUEST &&
                                        (project.ownerId == viewModel.currentUserId || (sessionRole == SessionRole.ADMIN && isVerifiedAdmin))
                                    ProjectSummaryCard(
                                        project = project,
                                        canEdit = canEdit,
                                        isGuestMode = sessionRole == SessionRole.GUEST,
                                        onClick = { onOpenProject(project, 0) },
                                        onOpenComment = { commentingProject = project },
                                        onEdit = { editingProject = project },
                                        onDelete = { deletingProject = project }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Floating Popup Bubble Notification (ONLY User / Admin sees this!)
            GuestCommentBubbleOverlay(
                visible = showBubbleForUser,
                unreadComments = unreadComments,
                onOpenProjectComments = { comment ->
                    viewModel.markCommentAsRead(comment.id)
                    val matching = when (val st = myProjectsState) {
                        is UiState.Success -> st.data.firstOrNull { it.id == comment.projectId }
                        else -> null
                    }
                    if (matching != null) {
                        onOpenProject(matching, 7) // Jump straight to Komentar tab
                    }
                },
                onMarkRead = { viewModel.markCommentAsRead(it) },
                onDismiss = { viewModel.dismissBubbleComment(it) },
                modifier = Modifier.align(Alignment.TopCenter)
            )
        }
    }

    if (showCreateDialog || editingProject != null) {
        ProjectFormDialog(
            initial = editingProject,
            onDismiss = {
                showCreateDialog = false
                editingProject = null
            },
            onSave = { name, location, client, pic, desc, isPublic, status ->
                val target = editingProject
                if (target == null) {
                    viewModel.createProject(name, location, client, pic, desc, isPublic)
                } else {
                    viewModel.updateProject(target.id, name, location, client, pic, desc, isPublic, status)
                }
                showCreateDialog = false
                editingProject = null
            }
        )
    }

    deletingProject?.let { proj ->
        ConfirmDeleteDialog(
            title = "Hapus Proyek?",
            message = "Proyek '${proj.name}' akan dihapus dari daftar proyek Anda.",
            onConfirm = {
                viewModel.deleteProject(proj.id)
                deletingProject = null
            },
            onDismiss = { deletingProject = null }
        )
    }

    commentingProject?.let { proj ->
        QuickGuestCommentDialog(
            project = proj,
            defaultName = viewModel.currentUserName,
            onDismiss = { commentingProject = null },
            onSend = { authorName, msg ->
                viewModel.postGuestComment(proj, authorName, msg)
                commentingProject = null
            }
        )
    }
}

@Composable
private fun ProjectSummaryCard(
    project: Project,
    canEdit: Boolean,
    isGuestMode: Boolean,
    onClick: () -> Unit,
    onOpenComment: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)),
        shape = MaterialTheme.shapes.large,
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .clickable(onClick = onClick)
            .testTag("project_card_${project.id}")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        StatusPill(
                            label = ProjectStatus.fromRaw(project.status).label,
                            tone = when (ProjectStatus.fromRaw(project.status)) {
                                ProjectStatus.AKTIF -> StatusTone.TEAL
                                ProjectStatus.SELESAI -> StatusTone.SUCCESS
                                ProjectStatus.DITUNDA -> StatusTone.WARNING
                            }
                        )
                        StatusPill(
                            label = "Tagihan: ${project.latestBillingStatus}",
                            tone = billingStatusTone(project.latestBillingStatus)
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = project.name,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                if (canEdit) {
                    Row {
                        IconButton(
                            onClick = onEdit,
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = "Edit proyek",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        IconButton(
                            onClick = onDelete,
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Delete,
                                contentDescription = "Hapus proyek",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(
                        imageVector = Icons.Rounded.Person,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "PJ: ${project.picName.ifBlank { project.ownerName }}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (project.location.isNotBlank()) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(
                            imageVector = Icons.Rounded.LocationOn,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = project.location,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            ProgressMetricBar(
                label = "Progress Oknam Total (Tutup Buku ${project.latestThursdayCutoff})",
                percent = project.overallProgressPercent
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (canEdit) "Milik Anda • Dapat Diedit" else "Tampilan Read-Only",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = onOpenComment,
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ChatBubbleOutline,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (isGuestMode) "Komentar Tamu" else "Komentar", style = MaterialTheme.typography.labelMedium)
                    }
                    Button(
                        onClick = onClick,
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                    ) {
                        Text("Buka Proyek", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
    }
}

@Composable
private fun ProjectFormDialog(
    initial: Project?,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String, String, Boolean, ProjectStatus) -> Unit
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var location by remember { mutableStateOf(initial?.location ?: "") }
    var client by remember { mutableStateOf(initial?.clientName ?: "") }
    var pic by remember { mutableStateOf(initial?.picName ?: "") }
    var description by remember { mutableStateOf(initial?.description ?: "") }
    var isPublic by remember { mutableStateOf(initial?.publicProject ?: true) }
    var status by remember { mutableStateOf(ProjectStatus.fromRaw(initial?.status)) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (initial == null) "Tambah Proyek Baru" else "Edit Proyek",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nama Proyek *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = pic,
                    onValueChange = { pic = it },
                    label = { Text("Penanggung Jawab Utama") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = location,
                    onValueChange = { location = it },
                    label = { Text("Lokasi Proyek") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = client,
                    onValueChange = { client = it },
                    label = { Text("Nama Pemberi Tugas / Klien") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Deskripsi Singkat") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
                if (initial != null) {
                    Text("Status Proyek", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ProjectStatus.entries.forEach { st ->
                            FilterChip(
                                selected = status == st,
                                onClick = { status = st },
                                label = { Text(st.label) }
                            )
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Tampilkan di Daftar Tamu", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "Tamu dapat melihat nama proyek & mengirim komentar",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(checked = isPublic, onCheckedChange = { isPublic = it })
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.trim().length >= 2) {
                        onSave(name, location, client, pic, description, isPublic, status)
                    }
                },
                enabled = name.trim().length >= 2
            ) {
                Text("Simpan")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal")
            }
        }
    )
}

@Composable
private fun QuickGuestCommentDialog(
    project: Project,
    defaultName: String,
    onDismiss: () -> Unit,
    onSend: (String, String) -> Unit
) {
    var authorName by remember { mutableStateOf(defaultName) }
    var message by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Komentar untuk ${project.name}", style = MaterialTheme.typography.titleMedium) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Komentar Anda akan memunculkan gelembung notifikasi khusus di layar pemilik proyek.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = authorName,
                    onValueChange = { authorName = it },
                    label = { Text("Nama Anda") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = message,
                    onValueChange = { message = it },
                    label = { Text("Isi Komentar / Catatan Lapangan *") },
                    minLines = 3,
                    maxLines = 5,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSend(authorName, message) },
                enabled = message.trim().isNotEmpty()
            ) {
                Text("Kirim Komentar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal")
            }
        }
    )
}
