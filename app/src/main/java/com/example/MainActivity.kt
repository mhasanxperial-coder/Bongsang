package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.model.Project
import com.example.data.model.SessionRole
import com.example.data.model.Shopdrawing
import com.example.data.repository.SiteRepository
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.attemptAutoSignIn
import com.example.ui.auth.signOutUser
import com.example.ui.screens.ProjectDetailScreen
import com.example.ui.screens.ProjectListScreen
import com.example.ui.screens.ShopdrawingEditorScreen
import com.example.ui.theme.SiteManagerBnbTheme
import com.example.ui.viewmodel.ProjectDetailViewModel
import com.example.ui.viewmodel.ProjectListViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            SiteManagerBnbTheme {
                AppContent()
            }
        }
    }
}

private sealed interface AppRoute {
    data object ProjectList : AppRoute
    data class ProjectDetail(val project: Project, val initialTab: Int) : AppRoute
    data class ShopdrawingEditor(
        val project: Project,
        val drawing: Shopdrawing,
        val canEdit: Boolean
    ) : AppRoute
}

@Composable
fun AppContent() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }

    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    var selectedLoginRole by remember { mutableStateOf(SessionRole.USER) }
    var autoSignInAttempted by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose {
            Firebase.auth.removeAuthStateListener(listener)
        }
    }

    LaunchedEffect(Unit) {
        if (!autoSignInAttempted && Firebase.auth.currentUser == null) {
            autoSignInAttempted = true
            attemptAutoSignIn(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = { currentUser = Firebase.auth.currentUser },
                onUnauthenticated = { /* Stay on AuthScreen */ },
                scope = scope
            )
        }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(
            selectedRole = selectedLoginRole,
            onRoleSelected = { selectedLoginRole = it },
            onAuthSuccess = { role ->
                selectedLoginRole = role
                currentUser = Firebase.auth.currentUser
            }
        )
    } else {
        val uid = user.uid
        val displayName = user.displayName?.takeIf { it.isNotBlank() }
            ?: user.email?.substringBefore("@")
            ?: "Pengguna BNB"

        key(uid) {
            val listViewModel: ProjectListViewModel = viewModel(
                key = uid,
                factory = viewModelFactory {
                    initializer {
                        val app = checkNotNull(this[APPLICATION_KEY])
                        val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                        ProjectListViewModel(
                            repository = SiteRepository(db),
                            currentUserId = uid,
                            currentUserName = displayName,
                            initialRole = selectedLoginRole
                        )
                    }
                }
            )

            val sessionRole by listViewModel.sessionRole.collectAsStateWithLifecycle()
            val isVerifiedAdmin by listViewModel.isVerifiedAdmin.collectAsStateWithLifecycle()
            var currentRoute by remember { mutableStateOf<AppRoute>(AppRoute.ProjectList) }
            var detailTabToRestore by remember { mutableIntStateOf(0) }

            when (val route = currentRoute) {
                is AppRoute.ProjectList -> {
                    ProjectListScreen(
                        viewModel = listViewModel,
                        onOpenProject = { project, tabIndex ->
                            detailTabToRestore = tabIndex
                            currentRoute = AppRoute.ProjectDetail(project, tabIndex)
                        },
                        onSignOut = {
                            signOutUser(credentialManager, scope) {
                                currentUser = null
                            }
                        }
                    )
                }

                is AppRoute.ProjectDetail -> {
                    val detailViewModel: ProjectDetailViewModel = viewModel(
                        key = "${uid}_${route.project.id}_${sessionRole.name}",
                        factory = viewModelFactory {
                            initializer {
                                val app = checkNotNull(this[APPLICATION_KEY])
                                val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                                ProjectDetailViewModel(
                                    repository = SiteRepository(db),
                                    projectId = route.project.id,
                                    projectOwnerId = route.project.ownerId,
                                    currentUserId = uid,
                                    currentUserName = displayName,
                                    isAdminMode = sessionRole == SessionRole.ADMIN && isVerifiedAdmin
                                )
                            }
                        }
                    )
                    ProjectDetailScreen(
                        viewModel = detailViewModel,
                        initialProject = route.project,
                        sessionRole = sessionRole,
                        isVerifiedAdmin = isVerifiedAdmin,
                        initialTabIndex = route.initialTab,
                        onOpenShopdrawingEditor = { drawing, canEdit ->
                            detailTabToRestore = 6
                            currentRoute = AppRoute.ShopdrawingEditor(route.project, drawing, canEdit)
                        },
                        onBack = { currentRoute = AppRoute.ProjectList }
                    )
                }

                is AppRoute.ShopdrawingEditor -> {
                    val detailViewModel: ProjectDetailViewModel = viewModel(
                        key = "${uid}_${route.project.id}_${sessionRole.name}",
                        factory = viewModelFactory {
                            initializer {
                                val app = checkNotNull(this[APPLICATION_KEY])
                                val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                                ProjectDetailViewModel(
                                    repository = SiteRepository(db),
                                    projectId = route.project.id,
                                    projectOwnerId = route.project.ownerId,
                                    currentUserId = uid,
                                    currentUserName = displayName,
                                    isAdminMode = sessionRole == SessionRole.ADMIN && isVerifiedAdmin
                                )
                            }
                        }
                    )
                    ShopdrawingEditorScreen(
                        shopdrawing = route.drawing,
                        canEdit = route.canEdit,
                        onSaveAnnotations = { strokes, texts ->
                            detailViewModel.saveShopdrawingAnnotations(route.drawing.id, strokes, texts)
                        },
                        onBack = {
                            currentRoute = AppRoute.ProjectDetail(route.project, detailTabToRestore)
                        }
                    )
                }
            }
        }
    }
}
