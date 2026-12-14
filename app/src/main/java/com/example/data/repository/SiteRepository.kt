package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.firebase.OperationType
import com.example.data.firebase.handleFirestoreError
import com.example.data.model.BillingStatus
import com.example.data.model.BillingSubmission
import com.example.data.model.DrawingStroke
import com.example.data.model.DrawingTextAnnotation
import com.example.data.model.GuestComment
import com.example.data.model.MonthlyRecap
import com.example.data.model.OknamItem
import com.example.data.model.Project
import com.example.data.model.ProjectStatus
import com.example.data.model.ProjectWorker
import com.example.data.model.SessionRole
import com.example.data.model.Shopdrawing
import com.example.data.model.ShopdrawingFileType
import com.example.data.model.SpkDocument
import com.example.data.model.SpkStatus
import com.example.data.model.ThursdayCalendarUtils
import com.example.data.model.UserProfile
import com.example.data.model.WeeklyRecap
import com.example.data.model.WorkerActiveStatus
import com.example.data.model.WorkerRole
import com.example.data.model.WorkerStatus
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.Locale

class SiteRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Silakan masuk dengan akun Google terlebih dahulu.")

    fun isCurrentUserBootstrapAdmin(): Boolean {
        val user = auth.currentUser ?: return false
        return user.isEmailVerified && user.email.equals(ADMIN_EMAIL, ignoreCase = true)
    }

    suspend fun checkIsAdmin(): Boolean {
        val user = auth.currentUser ?: return false
        if (isCurrentUserBootstrapAdmin()) return true
        return try {
            db.collection("admins").document(user.uid).get().await().exists()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            false
        }
    }

    suspend fun upsertUserProfile(displayName: String, preferredMode: SessionRole): Result<Unit> {
        val uid = auth.currentUser?.uid
        val path = "users/${uid ?: "unauthenticated"}"
        return try {
            val resolvedUid = requireUserId()
            val safeName = displayName.trim().ifBlank { "Pengguna BNB" }.take(80)
            val docRef = db.collection("users").document(resolvedUid)
            val existing = docRef.get().await()
            if (existing.exists()) {
                docRef.update(
                    mapOf(
                        "displayName" to safeName,
                        "preferredMode" to preferredMode.name,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to resolvedUid,
                        "displayName" to safeName,
                        "preferredMode" to preferredMode.name,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // --- PROJECTS OBSERVATION ---

    fun observePublicProjects(): Flow<List<Project>> = flow {
        requireUserId()
        val path = "projects"
        emitAll(
            db.collection("projects")
                .whereEqualTo("publicProject", true)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(Project::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    fun observeOwnedProjects(ownerId: String): Flow<List<Project>> = flow {
        val uid = requireUserId()
        check(uid == ownerId) { "Sesi pengguna tidak cocok." }
        val path = "projects"
        emitAll(
            db.collection("projects")
                .whereEqualTo("ownerId", ownerId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(Project::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    fun observeAllProjectsAdmin(): Flow<List<Project>> = flow {
        requireUserId()
        val path = "projects"
        emitAll(
            db.collection("projects")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(Project::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    fun observeProject(projectId: String): Flow<Project?> = flow {
        requireUserId()
        val path = "projects/$projectId"
        emitAll(
            db.collection("projects").document(projectId)
                .snapshots()
                .map { it.toObject(Project::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.GET, path)
                    throw error
                }
        )
    }

    suspend fun createProject(
        name: String,
        location: String,
        clientName: String,
        picName: String,
        description: String,
        publicProject: Boolean
    ): Result<String> {
        val path = "projects"
        return try {
            val uid = requireUserId()
            val safeName = name.trim()
            require(safeName.length in 2..120) { "Nama proyek wajib diisi (2-120 karakter)." }
            val ownerName = (auth.currentUser?.displayName ?: "Site Manager").trim().ifBlank { "Site Manager" }.take(80)
            val docRef = db.collection("projects").document()
            val payload = mapOf(
                "ownerId" to uid,
                "ownerName" to ownerName,
                "name" to safeName,
                "location" to location.trim().take(150),
                "clientName" to clientName.trim().take(100),
                "picName" to picName.trim().take(100),
                "description" to description.trim().take(500),
                "publicProject" to publicProject,
                "status" to ProjectStatus.AKTIF.name,
                "overallProgressPercent" to 0.0,
                "previousWeekPercent" to 0.0,
                "currentWeekPercent" to 0.0,
                "latestThursdayCutoff" to ThursdayCalendarUtils.currentThursdayKey(),
                "latestBillingStatus" to "BELUM ADA",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateProject(
        projectId: String,
        name: String,
        location: String,
        clientName: String,
        picName: String,
        description: String,
        publicProject: Boolean,
        status: ProjectStatus
    ): Result<Unit> {
        val path = "projects/$projectId"
        return try {
            requireUserId()
            val safeName = name.trim()
            require(safeName.length in 2..120) { "Nama proyek wajib diisi (2-120 karakter)." }
            db.collection("projects").document(projectId).update(
                mapOf(
                    "name" to safeName,
                    "location" to location.trim().take(150),
                    "clientName" to clientName.trim().take(100),
                    "picName" to picName.trim().take(100),
                    "description" to description.trim().take(500),
                    "publicProject" to publicProject,
                    "status" to status.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteProject(projectId: String): Result<Unit> {
        val path = "projects/$projectId"
        return try {
            requireUserId()
            db.collection("projects").document(projectId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- HELPER FOR ALIGNED SUBCOLLECTION QUERIES ---
    private fun subcollectionQuery(
        projectId: String,
        subcollection: String,
        projectOwnerId: String,
        isAdminMode: Boolean
    ): Query {
        val col = db.collection("projects").document(projectId).collection(subcollection)
        val uid = auth.currentUser?.uid
        return when {
            isAdminMode -> col
            uid != null && uid == projectOwnerId -> col.whereEqualTo("ownerId", uid)
            else -> col.whereEqualTo("publicProject", true)
        }
    }

    // --- SPK ---
    fun observeSpks(projectId: String, projectOwnerId: String, isAdminMode: Boolean): Flow<List<SpkDocument>> = flow {
        requireUserId()
        val path = "projects/$projectId/spks"
        emitAll(
            subcollectionQuery(projectId, "spks", projectOwnerId, isAdminMode)
                .snapshots()
                .map { snap ->
                    snap.toObjects(SpkDocument::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { e -> logStreamErrorIfActive(e, OperationType.LIST, path); throw e }
        )
    }

    suspend fun saveSpk(
        project: Project,
        existingId: String?,
        spkNumber: String,
        title: String,
        contractorName: String,
        scopeOfWork: String,
        contractValue: Long,
        startDate: String,
        endDate: String,
        status: SpkStatus,
        notes: String
    ): Result<Unit> {
        val col = db.collection("projects").document(project.id).collection("spks")
        val docRef = if (existingId.isNullOrBlank()) col.document() else col.document(existingId)
        return try {
            requireUserId()
            require(spkNumber.trim().isNotEmpty()) { "Nomor SPK tidak boleh kosong." }
            require(title.trim().length in 2..150) { "Judul SPK harus 2-150 karakter." }
            require(contractorName.trim().isNotEmpty()) { "Nama pelaksana tidak boleh kosong." }
            require(contractValue >= 0L) { "Nilai kontrak harus >= 0." }
            if (existingId.isNullOrBlank()) {
                docRef.set(
                    mapOf(
                        "projectId" to project.id,
                        "ownerId" to project.ownerId,
                        "publicProject" to project.publicProject,
                        "spkNumber" to spkNumber.trim().take(80),
                        "title" to title.trim().take(150),
                        "contractorName" to contractorName.trim().take(100),
                        "scopeOfWork" to scopeOfWork.trim().take(500),
                        "contractValue" to contractValue,
                        "startDate" to startDate.trim().take(32),
                        "endDate" to endDate.trim().take(32),
                        "status" to status.name,
                        "notes" to notes.trim().take(500),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.update(
                    mapOf(
                        "publicProject" to project.publicProject,
                        "spkNumber" to spkNumber.trim().take(80),
                        "title" to title.trim().take(150),
                        "contractorName" to contractorName.trim().take(100),
                        "scopeOfWork" to scopeOfWork.trim().take(500),
                        "contractValue" to contractValue,
                        "startDate" to startDate.trim().take(32),
                        "endDate" to endDate.trim().take(32),
                        "status" to status.name,
                        "notes" to notes.trim().take(500),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun deleteSpk(projectId: String, spkId: String): Result<Unit> {
        val docRef = db.collection("projects").document(projectId).collection("spks").document(spkId)
        return try {
            requireUserId()
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            Result.failure(e)
        }
    }

    // --- WORKERS (PENANGGUNG JAWAB, MANDOR, PEKERJA TUKANG/KENEK) ---
    fun observeWorkers(projectId: String, projectOwnerId: String, isAdminMode: Boolean): Flow<List<ProjectWorker>> = flow {
        requireUserId()
        val path = "projects/$projectId/workers"
        emitAll(
            subcollectionQuery(projectId, "workers", projectOwnerId, isAdminMode)
                .snapshots()
                .map { snap ->
                    snap.toObjects(ProjectWorker::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.role }
                }
                .catch { e -> logStreamErrorIfActive(e, OperationType.LIST, path); throw e }
        )
    }

    suspend fun saveWorker(
        project: Project,
        existingId: String?,
        name: String,
        role: WorkerRole,
        workerStatus: WorkerStatus,
        workArea: String,
        activeStatus: WorkerActiveStatus,
        notes: String
    ): Result<Unit> {
        val col = db.collection("projects").document(project.id).collection("workers")
        val docRef = if (existingId.isNullOrBlank()) col.document() else col.document(existingId)
        return try {
            requireUserId()
            val safeName = name.trim()
            require(safeName.length in 1..100) { "Nama personil wajib diisi." }
            val normalizedStatus = when (role) {
                WorkerRole.PENANGGUNG_JAWAB -> WorkerStatus.PENANGGUNG_JAWAB
                WorkerRole.MANDOR -> WorkerStatus.MANDOR
                WorkerRole.PEKERJA -> if (workerStatus == WorkerStatus.KENEK) WorkerStatus.KENEK else WorkerStatus.TUKANG
            }
            if (existingId.isNullOrBlank()) {
                docRef.set(
                    mapOf(
                        "projectId" to project.id,
                        "ownerId" to project.ownerId,
                        "publicProject" to project.publicProject,
                        "name" to safeName,
                        "role" to role.name,
                        "workerStatus" to normalizedStatus.name,
                        "workArea" to workArea.trim().take(100),
                        "activeStatus" to activeStatus.name,
                        "notes" to notes.trim().take(300),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.update(
                    mapOf(
                        "publicProject" to project.publicProject,
                        "name" to safeName,
                        "role" to role.name,
                        "workerStatus" to normalizedStatus.name,
                        "workArea" to workArea.trim().take(100),
                        "activeStatus" to activeStatus.name,
                        "notes" to notes.trim().take(300),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun deleteWorker(projectId: String, workerId: String): Result<Unit> {
        val docRef = db.collection("projects").document(projectId).collection("workers").document(workerId)
        return try {
            requireUserId()
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            Result.failure(e)
        }
    }

    // --- OKNAM & AUTOMATIC THURSDAY WEEKLY / MONTHLY RECAP ---
    fun observeOknamItems(projectId: String, projectOwnerId: String, isAdminMode: Boolean): Flow<List<OknamItem>> = flow {
        requireUserId()
        val path = "projects/$projectId/oknam_items"
        emitAll(
            subcollectionQuery(projectId, "oknam_items", projectOwnerId, isAdminMode)
                .snapshots()
                .map { snap ->
                    snap.toObjects(OknamItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(compareBy<OknamItem> { it.groupName }.thenBy { it.itemName })
                }
                .catch { e -> logStreamErrorIfActive(e, OperationType.LIST, path); throw e }
        )
    }

    fun observeWeeklyRecaps(projectId: String, projectOwnerId: String, isAdminMode: Boolean): Flow<List<WeeklyRecap>> = flow {
        requireUserId()
        val path = "projects/$projectId/weekly_recaps"
        emitAll(
            subcollectionQuery(projectId, "weekly_recaps", projectOwnerId, isAdminMode)
                .snapshots()
                .map { snap ->
                    snap.toObjects(WeeklyRecap::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.thursdayDate }
                }
                .catch { e -> logStreamErrorIfActive(e, OperationType.LIST, path); throw e }
        )
    }

    fun observeMonthlyRecaps(projectId: String, projectOwnerId: String, isAdminMode: Boolean): Flow<List<MonthlyRecap>> = flow {
        requireUserId()
        val path = "projects/$projectId/monthly_recaps"
        emitAll(
            subcollectionQuery(projectId, "monthly_recaps", projectOwnerId, isAdminMode)
                .snapshots()
                .map { snap ->
                    snap.toObjects(MonthlyRecap::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.monthKey }
                }
                .catch { e -> logStreamErrorIfActive(e, OperationType.LIST, path); throw e }
        )
    }

    suspend fun saveOknamItemAndSyncRecaps(
        project: Project,
        existingId: String?,
        groupName: String,
        itemName: String,
        unit: String,
        targetVolume: Double,
        previousWeekVolume: Double,
        currentWeekVolume: Double,
        unitPrice: Long,
        weightPercent: Double
    ): Result<Unit> {
        val col = db.collection("projects").document(project.id).collection("oknam_items")
        val docRef = if (existingId.isNullOrBlank()) col.document() else col.document(existingId)
        return try {
            requireUserId()
            require(groupName.trim().isNotEmpty()) { "Kelompok pekerjaan wajib diisi." }
            require(itemName.trim().isNotEmpty()) { "Nama item pekerjaan wajib diisi." }
            require(unit.trim().isNotEmpty()) { "Satuan wajib diisi." }
            require(targetVolume > 0.0) { "Volume target harus > 0." }
            require(previousWeekVolume >= 0.0 && currentWeekVolume >= 0.0) { "Volume tidak boleh negatif." }
            val thursdayKey = project.latestThursdayCutoff.ifBlank { ThursdayCalendarUtils.currentThursdayKey() }
            val monthKey = thursdayKey.take(7).ifBlank { ThursdayCalendarUtils.currentMonthKey() }
            val safeWeight = weightPercent.coerceIn(0.0, 100.0)

            if (existingId.isNullOrBlank()) {
                docRef.set(
                    mapOf(
                        "projectId" to project.id,
                        "ownerId" to project.ownerId,
                        "publicProject" to project.publicProject,
                        "groupName" to groupName.trim().take(80),
                        "itemName" to itemName.trim().take(150),
                        "unit" to unit.trim().take(24),
                        "targetVolume" to targetVolume,
                        "previousWeekVolume" to previousWeekVolume,
                        "currentWeekVolume" to currentWeekVolume,
                        "unitPrice" to unitPrice.coerceAtLeast(0L),
                        "weightPercent" to safeWeight,
                        "thursdayCutoffKey" to thursdayKey,
                        "monthKey" to monthKey,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.update(
                    mapOf(
                        "publicProject" to project.publicProject,
                        "groupName" to groupName.trim().take(80),
                        "itemName" to itemName.trim().take(150),
                        "unit" to unit.trim().take(24),
                        "targetVolume" to targetVolume,
                        "previousWeekVolume" to previousWeekVolume,
                        "currentWeekVolume" to currentWeekVolume,
                        "unitPrice" to unitPrice.coerceAtLeast(0L),
                        "weightPercent" to safeWeight,
                        "thursdayCutoffKey" to thursdayKey,
                        "monthKey" to monthKey,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            syncAutomaticRecapsForProject(project, thursdayKey, closed = false)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun deleteOknamItemAndSyncRecaps(project: Project, itemId: String): Result<Unit> {
        val docRef = db.collection("projects").document(project.id).collection("oknam_items").document(itemId)
        return try {
            requireUserId()
            docRef.delete().await()
            val thursdayKey = project.latestThursdayCutoff.ifBlank { ThursdayCalendarUtils.currentThursdayKey() }
            syncAutomaticRecapsForProject(project, thursdayKey, closed = false)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun closeThursdayBookAndAdvanceWeek(project: Project): Result<Unit> {
        val path = "projects/${project.id}"
        return try {
            requireUserId()
            val currentThursday = project.latestThursdayCutoff.ifBlank { ThursdayCalendarUtils.currentThursdayKey() }
            // 1. Lock/close current Thursday weekly recap & update monthly recap
            syncAutomaticRecapsForProject(project, currentThursday, closed = true)

            // 2. Roll over each Oknam item: previousWeekVolume += currentWeekVolume, currentWeekVolume = 0
            val nextThursday = ThursdayCalendarUtils.nextThursdayDate(currentThursday).toString()
            val nextMonthKey = nextThursday.take(7)
            val oknamSnap = db.collection("projects").document(project.id)
                .collection("oknam_items")
                .whereEqualTo("ownerId", project.ownerId)
                .get()
                .await()

            val batch = db.batch()
            for (doc in oknamSnap.documents) {
                val prev = (doc.getDouble("previousWeekVolume") ?: 0.0)
                val curr = (doc.getDouble("currentWeekVolume") ?: 0.0)
                val target = (doc.getDouble("targetVolume") ?: 1.0)
                val rolledPrev = (prev + curr).coerceAtMost(target * 2.0)
                batch.update(
                    doc.reference,
                    mapOf(
                        "previousWeekVolume" to rolledPrev,
                        "currentWeekVolume" to 0.0,
                        "thursdayCutoffKey" to nextThursday,
                        "monthKey" to nextMonthKey,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.update(
                db.collection("projects").document(project.id),
                mapOf(
                    "latestThursdayCutoff" to nextThursday,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()

            // 3. Create next Thursday's open recap draft automatically
            syncAutomaticRecapsForProject(
                project.copy(latestThursdayCutoff = nextThursday),
                nextThursday,
                closed = false
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    private suspend fun syncAutomaticRecapsForProject(
        project: Project,
        thursdayKey: String,
        closed: Boolean
    ) {
        val oknamSnap = db.collection("projects").document(project.id)
            .collection("oknam_items")
            .whereEqualTo("ownerId", project.ownerId)
            .get()
            .await()
        val items = oknamSnap.toObjects(OknamItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)

        val totalWeight = items.sumOf { it.weightPercent }
        val useWeights = totalWeight > 0.0

        val prevPct: Double
        val currPct: Double
        val cumPct: Double
        if (items.isEmpty()) {
            prevPct = 0.0
            currPct = 0.0
            cumPct = 0.0
        } else if (useWeights) {
            prevPct = items.sumOf { (it.previousPercent / 100.0) * it.weightPercent } * (100.0 / totalWeight).coerceAtMost(1.0)
            currPct = items.sumOf { (it.currentWeekPercent / 100.0) * it.weightPercent } * (100.0 / totalWeight).coerceAtMost(1.0)
            cumPct = items.sumOf { (it.cumulativePercent / 100.0) * it.weightPercent } * (100.0 / totalWeight).coerceAtMost(1.0)
        } else {
            prevPct = items.map { it.previousPercent }.average()
            currPct = items.map { it.currentWeekPercent }.average()
            cumPct = items.map { it.cumulativePercent }.average()
        }

        val safePrev = prevPct.coerceIn(0.0, 100.0)
        val safeCurr = currPct.coerceIn(0.0, 100.0)
        val safeCum = cumPct.coerceIn(0.0, 100.0)
        val totalOpnameValue = items.sumOf { (it.cumulativeVolume * it.unitPrice).toLong() }

        val groupSummary = items.groupBy { it.groupName.ifBlank { "Umum" } }
            .entries
            .joinToString("\n") { (group, groupItems) ->
                val avgCum = groupItems.map { it.cumulativePercent }.average().coerceIn(0.0, 100.0)
                val avgWeek = groupItems.map { it.currentWeekPercent }.average().coerceIn(0.0, 100.0)
                "$group (${groupItems.size} item): Minggu ini +${String.format(Locale.US, "%.1f", avgWeek)}% • Total ${String.format(Locale.US, "%.1f", avgCum)}%"
            }.take(2000)

        val monthKey = thursdayKey.take(7).ifBlank { ThursdayCalendarUtils.currentMonthKey() }
        val weekDocId = "w_${thursdayKey.replace("-", "_")}"
        val weekRef = db.collection("projects").document(project.id)
            .collection("weekly_recaps").document(weekDocId)
        val weekExisting = weekRef.get().await()

        val weekLabel = ThursdayCalendarUtils.formatThursdayLabelFromKey(thursdayKey)
        if (weekExisting.exists()) {
            weekRef.update(
                mapOf(
                    "publicProject" to project.publicProject,
                    "thursdayDate" to thursdayKey,
                    "weekLabel" to weekLabel,
                    "monthKey" to monthKey,
                    "previousWeekPercent" to safePrev,
                    "currentWeekPercent" to safeCurr,
                    "cumulativePercent" to safeCum,
                    "totalItemsCount" to items.size.toLong(),
                    "totalOpnameValue" to totalOpnameValue,
                    "closed" to (closed || (weekExisting.getBoolean("closed") == true)),
                    "groupSummaryText" to groupSummary,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } else {
            weekRef.set(
                mapOf(
                    "projectId" to project.id,
                    "ownerId" to project.ownerId,
                    "publicProject" to project.publicProject,
                    "thursdayDate" to thursdayKey,
                    "weekLabel" to weekLabel,
                    "monthKey" to monthKey,
                    "previousWeekPercent" to safePrev,
                    "currentWeekPercent" to safeCurr,
                    "cumulativePercent" to safeCum,
                    "totalItemsCount" to items.size.toLong(),
                    "totalOpnameValue" to totalOpnameValue,
                    "closed" to closed,
                    "groupSummaryText" to groupSummary,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }

        // Aggregate Monthly Recap from weekly recaps of the same monthKey
        val weeklySnap = db.collection("projects").document(project.id)
            .collection("weekly_recaps")
            .whereEqualTo("ownerId", project.ownerId)
            .get()
            .await()
        val monthWeeks = weeklySnap.toObjects(WeeklyRecap::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            .filter { it.monthKey == monthKey }
        val monthlyDelta = monthWeeks.sumOf { it.currentWeekPercent }.coerceIn(0.0, 100.0)
        val closingCount = monthWeeks.count { it.closed }.toLong().coerceAtLeast(if (closed) 1L else 0L)

        val monthDocId = "m_${monthKey.replace("-", "_")}"
        val monthRef = db.collection("projects").document(project.id)
            .collection("monthly_recaps").document(monthDocId)
        val monthExisting = monthRef.get().await()
        val monthLabel = ThursdayCalendarUtils.formatMonthLabelFromKey(monthKey)

        if (monthExisting.exists()) {
            monthRef.update(
                mapOf(
                    "publicProject" to project.publicProject,
                    "monthKey" to monthKey,
                    "monthLabel" to monthLabel,
                    "monthlyDeltaPercent" to monthlyDelta,
                    "cumulativePercent" to safeCum,
                    "thursdayClosingCount" to closingCount,
                    "totalOpnameValue" to totalOpnameValue,
                    "groupSummaryText" to groupSummary,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } else {
            monthRef.set(
                mapOf(
                    "projectId" to project.id,
                    "ownerId" to project.ownerId,
                    "publicProject" to project.publicProject,
                    "monthKey" to monthKey,
                    "monthLabel" to monthLabel,
                    "monthlyDeltaPercent" to monthlyDelta,
                    "cumulativePercent" to safeCum,
                    "thursdayClosingCount" to closingCount,
                    "totalOpnameValue" to totalOpnameValue,
                    "groupSummaryText" to groupSummary,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }

        // Sync summary percentages on parent Project doc
        db.collection("projects").document(project.id).update(
            mapOf(
                "overallProgressPercent" to safeCum,
                "previousWeekPercent" to safePrev,
                "currentWeekPercent" to safeCurr,
                "latestThursdayCutoff" to thursdayKey,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    // --- BILLINGS (PENGAJUAN PROGRESS TAGIHAN) ---
    fun observeBillings(projectId: String, projectOwnerId: String, isAdminMode: Boolean): Flow<List<BillingSubmission>> = flow {
        requireUserId()
        val path = "projects/$projectId/billings"
        emitAll(
            subcollectionQuery(projectId, "billings", projectOwnerId, isAdminMode)
                .snapshots()
                .map { snap ->
                    snap.toObjects(BillingSubmission::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { e -> logStreamErrorIfActive(e, OperationType.LIST, path); throw e }
        )
    }

    suspend fun saveBilling(
        project: Project,
        existingId: String?,
        billingNumber: String,
        termName: String,
        progressPercent: Double,
        amount: Long,
        submittedDate: String,
        status: BillingStatus,
        notes: String
    ): Result<Unit> {
        val col = db.collection("projects").document(project.id).collection("billings")
        val docRef = if (existingId.isNullOrBlank()) col.document() else col.document(existingId)
        return try {
            requireUserId()
            require(billingNumber.trim().isNotEmpty()) { "Nomor pengajuan tagihan wajib diisi." }
            require(termName.trim().isNotEmpty()) { "Nama termin / progress wajib diisi." }
            val safePct = progressPercent.coerceIn(0.0, 100.0)
            if (existingId.isNullOrBlank()) {
                docRef.set(
                    mapOf(
                        "projectId" to project.id,
                        "ownerId" to project.ownerId,
                        "publicProject" to project.publicProject,
                        "billingNumber" to billingNumber.trim().take(80),
                        "termName" to termName.trim().take(120),
                        "progressPercent" to safePct,
                        "amount" to amount.coerceAtLeast(0L),
                        "submittedDate" to submittedDate.trim().take(32),
                        "status" to status.name,
                        "notes" to notes.trim().take(500),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.update(
                    mapOf(
                        "publicProject" to project.publicProject,
                        "billingNumber" to billingNumber.trim().take(80),
                        "termName" to termName.trim().take(120),
                        "progressPercent" to safePct,
                        "amount" to amount.coerceAtLeast(0L),
                        "submittedDate" to submittedDate.trim().take(32),
                        "status" to status.name,
                        "notes" to notes.trim().take(500),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            // Update latestBillingStatus summary on Project
            db.collection("projects").document(project.id).update(
                mapOf(
                    "latestBillingStatus" to status.label.uppercase(Locale.US),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun updateBillingStatusQuick(project: Project, billingId: String, newStatus: BillingStatus): Result<Unit> {
        val docRef = db.collection("projects").document(project.id).collection("billings").document(billingId)
        return try {
            requireUserId()
            docRef.update(
                mapOf(
                    "status" to newStatus.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            db.collection("projects").document(project.id).update(
                mapOf(
                    "latestBillingStatus" to newStatus.label.uppercase(Locale.US),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun deleteBilling(projectId: String, billingId: String): Result<Unit> {
        val docRef = db.collection("projects").document(projectId).collection("billings").document(billingId)
        return try {
            requireUserId()
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            Result.failure(e)
        }
    }

    // --- SHOPDRAWINGS (PDF/JPG + STABILO & TEXT ANNOTATIONS) ---
    fun observeShopdrawings(projectId: String, projectOwnerId: String, isAdminMode: Boolean): Flow<List<Shopdrawing>> = flow {
        requireUserId()
        val path = "projects/$projectId/shopdrawings"
        emitAll(
            subcollectionQuery(projectId, "shopdrawings", projectOwnerId, isAdminMode)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Shopdrawing::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { e -> logStreamErrorIfActive(e, OperationType.LIST, path); throw e }
        )
    }

    suspend fun createShopdrawing(
        project: Project,
        title: String,
        fileName: String,
        fileType: ShopdrawingFileType,
        localFileUri: String,
        pageCount: Int
    ): Result<String> {
        val docRef = db.collection("projects").document(project.id).collection("shopdrawings").document()
        return try {
            requireUserId()
            require(title.trim().isNotEmpty()) { "Judul shopdrawing wajib diisi." }
            docRef.set(
                mapOf(
                    "projectId" to project.id,
                    "ownerId" to project.ownerId,
                    "publicProject" to project.publicProject,
                    "title" to title.trim().take(120),
                    "fileName" to fileName.trim().take(150),
                    "fileType" to fileType.name,
                    "localFileUri" to localFileUri.take(500),
                    "pageCount" to pageCount.coerceIn(1, 500),
                    "strokes" to emptyList<Map<String, Any>>(),
                    "textAnnotations" to emptyList<Map<String, Any>>(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun saveShopdrawingAnnotations(
        projectId: String,
        drawingId: String,
        strokes: List<DrawingStroke>,
        textAnnotations: List<DrawingTextAnnotation>
    ): Result<Unit> {
        val docRef = db.collection("projects").document(projectId).collection("shopdrawings").document(drawingId)
        return try {
            requireUserId()
            val serializedStrokes = strokes.take(300).map { stroke ->
                mapOf(
                    "colorHex" to stroke.colorHex,
                    "widthDp" to stroke.widthDp,
                    "isHighlighter" to stroke.isHighlighter,
                    "pageIndex" to stroke.pageIndex,
                    "points" to stroke.points.take(400).map { pt -> mapOf("x" to pt.x, "y" to pt.y) }
                )
            }
            val serializedTexts = textAnnotations.take(100).map { txt ->
                mapOf(
                    "id" to txt.id,
                    "text" to txt.text.take(120),
                    "x" to txt.x,
                    "y" to txt.y,
                    "colorHex" to txt.colorHex,
                    "fontSizeSp" to txt.fontSizeSp,
                    "pageIndex" to txt.pageIndex
                )
            }
            docRef.update(
                mapOf(
                    "strokes" to serializedStrokes,
                    "textAnnotations" to serializedTexts,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun deleteShopdrawing(projectId: String, drawingId: String): Result<Unit> {
        val docRef = db.collection("projects").document(projectId).collection("shopdrawings").document(drawingId)
        return try {
            requireUserId()
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            Result.failure(e)
        }
    }

    // --- GUEST COMMENTS & USER-ONLY BUBBLE NOTIFICATIONS ---
    fun observeProjectComments(projectId: String, projectOwnerId: String, isAdminMode: Boolean): Flow<List<GuestComment>> = flow {
        val uid = requireUserId()
        val path = "guest_comments"
        val base = db.collection("guest_comments").whereEqualTo("projectId", projectId)
        val query = when {
            isAdminMode -> base
            uid == projectOwnerId -> base.whereEqualTo("projectOwnerId", uid)
            else -> base.whereEqualTo("publicProject", true)
        }
        emitAll(
            query.snapshots()
                .map { snap ->
                    snap.toObjects(GuestComment::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { e -> logStreamErrorIfActive(e, OperationType.LIST, path); throw e }
        )
    }

    fun observeUnreadCommentsForOwner(ownerId: String): Flow<List<GuestComment>> = flow {
        val uid = requireUserId()
        check(uid == ownerId) { "Sesi pengguna tidak cocok." }
        val path = "guest_comments"
        emitAll(
            db.collection("guest_comments")
                .whereEqualTo("projectOwnerId", ownerId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(GuestComment::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .filter { !it.readByOwner && it.authorUid != ownerId }
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { e -> logStreamErrorIfActive(e, OperationType.LIST, path); throw e }
        )
    }

    suspend fun postGuestComment(
        project: Project,
        authorName: String,
        authorRole: String,
        message: String
    ): Result<Unit> {
        val docRef = db.collection("guest_comments").document()
        return try {
            val uid = requireUserId()
            val safeMessage = message.trim()
            require(safeMessage.length in 1..500) { "Komentar wajib diisi (maksimal 500 karakter)." }
            val safeAuthor = authorName.trim().ifBlank { "Tamu Proyek" }.take(80)
            val safeRole = if (authorRole in listOf("TAMU", "USER", "ADMIN")) authorRole else "TAMU"
            docRef.set(
                mapOf(
                    "projectId" to project.id,
                    "projectName" to project.name.take(120),
                    "projectOwnerId" to project.ownerId,
                    "publicProject" to project.publicProject,
                    "authorUid" to uid,
                    "authorName" to safeAuthor,
                    "authorRole" to safeRole,
                    "message" to safeMessage,
                    "readByOwner" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun markCommentRead(commentId: String): Result<Unit> {
        val docRef = db.collection("guest_comments").document(commentId)
        return try {
            requireUserId()
            docRef.update(
                mapOf(
                    "readByOwner" to true,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun markAllProjectCommentsRead(comments: List<GuestComment>): Result<Unit> {
        return try {
            val uid = requireUserId()
            val unread = comments.filter { !it.readByOwner && it.projectOwnerId == uid }
            if (unread.isEmpty()) return Result.success(Unit)
            val batch = db.batch()
            unread.forEach { cmt ->
                batch.update(
                    db.collection("guest_comments").document(cmt.id),
                    mapOf(
                        "readByOwner" to true,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "guest_comments")
            Result.failure(e)
        }
    }

    private fun logStreamErrorIfActive(error: Throwable, op: OperationType, path: String) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) return
        val toLog = firestoreError ?: error
        if (auth.currentUser != null) {
            handleFirestoreError(toLog, op, path)
        }
    }

    companion object {
        const val ADMIN_EMAIL = "bongsang8788@gmail.com"
    }
}
