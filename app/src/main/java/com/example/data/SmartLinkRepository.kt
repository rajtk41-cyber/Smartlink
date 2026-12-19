package com.example.data

import android.content.Context
import com.example.R
import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class SmartLinkRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
        }
        return uid
    }

    private fun userDoc(uid: String) = db.collection("users").document(uid)

    private fun <T> Flow<T>.logAndRethrow(uid: String, path: String, op: OperationType): Flow<T> =
        this.catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val toLog = firestoreError ?: (error as? Exception)
            if (toLog != null && auth.currentUser?.uid == uid) {
                handleFirestoreError(toLog, op, path)
            }
            throw error
        }

    fun observeProfile(uid: String): Flow<UserProfile?> = flow {
        require(uid.isNotBlank()) { "UID must not be blank" }
        val path = "users/$uid"
        emitAll(
            userDoc(uid)
                .snapshots()
                .map { snap ->
                    if (!snap.exists()) null
                    else snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .logAndRethrow(uid, path, OperationType.GET)
        )
    }

    suspend fun ensureProfileExists(displayName: String, email: String?): Result<Unit> {
        var path = "users/unknown"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid)
            path = ref.path
            val snap = ref.get().await()
            if (!snap.exists()) {
                val safeName = displayName.trim().ifBlank { "Operator" }.take(100)
                val payload = mutableMapOf<String, Any?>(
                    "userId" to uid,
                    "displayName" to safeName,
                    "email" to email?.take(254),
                    "themeMode" to ThemeMode.DARK.name,
                    "defaultTabs" to 3L,
                    "refreshIntervalSec" to 30L,
                    "scrollIntervalSec" to 10L,
                    "lowMemoryThresholdMb" to 256L,
                    "keepAlive" to false,
                    "autoResume" to false,
                    "selectedDeviceId" to "google_pixel",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                ref.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateProfilePreferences(
        themeMode: ThemeMode,
        defaultTabs: Int,
        refreshIntervalSec: Int,
        scrollIntervalSec: Int,
        lowMemoryThresholdMb: Int,
        keepAlive: Boolean,
        autoResume: Boolean,
        selectedDeviceId: String
    ): Result<Unit> {
        var path = "users/unknown"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid)
            path = ref.path
            val updates = mapOf(
                "themeMode" to themeMode.name,
                "defaultTabs" to defaultTabs.coerceIn(1, 10).toLong(),
                "refreshIntervalSec" to refreshIntervalSec.coerceIn(5, 300).toLong(),
                "scrollIntervalSec" to scrollIntervalSec.coerceIn(3, 120).toLong(),
                "lowMemoryThresholdMb" to lowMemoryThresholdMb.coerceIn(64, 2048).toLong(),
                "keepAlive" to keepAlive,
                "autoResume" to autoResume,
                "selectedDeviceId" to selectedDeviceId.take(64).ifBlank { "google_pixel" },
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ref.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- Workflows ---
    fun observeWorkflows(uid: String): Flow<List<Workflow>> = flow {
        require(uid.isNotBlank())
        val path = "users/$uid/workflows"
        emitAll(
            userDoc(uid).collection("workflows")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { it.toObjects(Workflow::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logAndRethrow(uid, path, OperationType.LIST)
        )
    }

    suspend fun saveWorkflow(workflow: Workflow): Result<String> {
        var path = "users/unknown/workflows"
        return try {
            val uid = requireUserId()
            val coll = userDoc(uid).collection("workflows")
            val isNew = workflow.id.isBlank()
            val docRef = if (isNew) coll.document() else coll.document(workflow.id)
            path = docRef.path

            val safeName = workflow.name.trim().ifBlank { "QA Workflow" }.take(120)
            val safeUrls = workflow.targetUrls.map { it.trim().take(2048) }.filter { it.isNotBlank() }.take(10)
            val safeSteps = workflow.steps.map { it.trim().take(300) }.filter { it.isNotBlank() }.take(20)
            val safeSchedule = workflow.scheduleLabel.trim().ifBlank { "Manual" }.take(100)
            val safeMode = TestingMode.fromRaw(workflow.mode).name
            val safeStatus = WorkflowStatus.fromRaw(workflow.status).name
            val safeDevice = workflow.deviceProfileId.take(64).ifBlank { "google_pixel" }

            if (isNew) {
                val payload = mutableMapOf<String, Any?>(
                    "userId" to uid,
                    "name" to safeName,
                    "mode" to safeMode,
                    "targetUrls" to safeUrls,
                    "steps" to safeSteps,
                    "tabCount" to workflow.tabCount.coerceIn(1L, 10L),
                    "refreshIntervalSec" to workflow.refreshIntervalSec.coerceIn(5L, 300L),
                    "scrollIntervalSec" to workflow.scrollIntervalSec.coerceIn(3L, 120L),
                    "sessionDurationSec" to workflow.sessionDurationSec.coerceIn(15L, 3600L),
                    "scheduleLabel" to safeSchedule,
                    "status" to safeStatus,
                    "humanTiming" to workflow.humanTiming,
                    "lowMemoryPause" to workflow.lowMemoryPause,
                    "deviceProfileId" to safeDevice,
                    "runsCount" to workflow.runsCount.coerceAtLeast(0L),
                    "scrollsCount" to workflow.scrollsCount.coerceAtLeast(0L),
                    "refreshesCount" to workflow.refreshesCount.coerceAtLeast(0L),
                    "errorCount" to workflow.errorCount.coerceAtLeast(0L),
                    "lastError" to workflow.lastError?.take(500),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.set(payload).await()
            } else {
                val updates = mutableMapOf<String, Any?>(
                    "name" to safeName,
                    "mode" to safeMode,
                    "targetUrls" to safeUrls,
                    "steps" to safeSteps,
                    "tabCount" to workflow.tabCount.coerceIn(1L, 10L),
                    "refreshIntervalSec" to workflow.refreshIntervalSec.coerceIn(5L, 300L),
                    "scrollIntervalSec" to workflow.scrollIntervalSec.coerceIn(3L, 120L),
                    "sessionDurationSec" to workflow.sessionDurationSec.coerceIn(15L, 3600L),
                    "scheduleLabel" to safeSchedule,
                    "status" to safeStatus,
                    "humanTiming" to workflow.humanTiming,
                    "lowMemoryPause" to workflow.lowMemoryPause,
                    "deviceProfileId" to safeDevice,
                    "runsCount" to workflow.runsCount.coerceAtLeast(0L),
                    "scrollsCount" to workflow.scrollsCount.coerceAtLeast(0L),
                    "refreshesCount" to workflow.refreshesCount.coerceAtLeast(0L),
                    "errorCount" to workflow.errorCount.coerceAtLeast(0L),
                    "lastError" to workflow.lastError?.take(500),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.update(updates).await()
            }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updateWorkflowRuntime(
        workflowId: String,
        status: WorkflowStatus,
        runsCount: Long,
        scrollsCount: Long,
        refreshesCount: Long,
        errorCount: Long,
        lastError: String? = null
    ): Result<Unit> {
        var path = "users/unknown/workflows/$workflowId"
        return try {
            val uid = requireUserId()
            require(workflowId.isNotBlank())
            val ref = userDoc(uid).collection("workflows").document(workflowId)
            path = ref.path
            val updates = mutableMapOf<String, Any?>(
                "status" to status.name,
                "runsCount" to runsCount.coerceAtLeast(0L),
                "scrollsCount" to scrollsCount.coerceAtLeast(0L),
                "refreshesCount" to refreshesCount.coerceAtLeast(0L),
                "errorCount" to errorCount.coerceAtLeast(0L),
                "lastError" to lastError?.take(500),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            ref.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteWorkflow(workflowId: String): Result<Unit> {
        var path = "users/unknown/workflows/$workflowId"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("workflows").document(workflowId)
            path = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Monetization Campaigns ---
    fun observeCampaigns(uid: String): Flow<List<MonetizationCampaign>> = flow {
        require(uid.isNotBlank())
        val path = "users/$uid/campaigns"
        emitAll(
            userDoc(uid).collection("campaigns")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { it.toObjects(MonetizationCampaign::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logAndRethrow(uid, path, OperationType.LIST)
        )
    }

    suspend fun saveCampaign(campaign: MonetizationCampaign): Result<String> {
        var path = "users/unknown/campaigns"
        return try {
            val uid = requireUserId()
            val coll = userDoc(uid).collection("campaigns")
            val isNew = campaign.id.isBlank()
            val docRef = if (isNew) coll.document() else coll.document(campaign.id)
            path = docRef.path

            val safeName = campaign.campaignName.trim().ifBlank { "Campaign" }.take(120)
            val safeBase = campaign.baseUrl.trim().take(2048)
            val safeTracking = campaign.trackingUrl.trim().take(2048).ifBlank { safeBase }
            require(safeBase.isNotBlank()) { "Base URL is required" }

            val fields = mutableMapOf<String, Any?>(
                "provider" to MonetizationProvider.fromRaw(campaign.provider).name,
                "campaignName" to safeName,
                "baseUrl" to safeBase,
                "trackingUrl" to safeTracking,
                "utmSource" to campaign.utmSource.trim().take(80).ifBlank { "smartlink" },
                "countryCode" to campaign.countryCode.trim().uppercase().take(10).ifBlank { "US" },
                "status" to CampaignStatus.fromRaw(campaign.status).name,
                "verifiedVisitors" to campaign.verifiedVisitors.coerceAtLeast(0L),
                "validClicks" to campaign.validClicks.coerceAtLeast(0L),
                "verifiedEarningsUsd" to campaign.verifiedEarningsUsd.coerceAtLeast(0.0),
                "notes" to campaign.notes?.trim()?.take(500)?.ifBlank { null },
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (isNew) {
                fields["userId"] = uid
                fields["createdAt"] = FieldValue.serverTimestamp()
                docRef.set(fields.filterValues { it != null }).await()
            } else {
                docRef.update(fields.filterValues { it != null }).await()
            }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteCampaign(campaignId: String): Result<Unit> {
        var path = "users/unknown/campaigns/$campaignId"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("campaigns").document(campaignId)
            path = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- VPN Profiles ---
    fun observeVpnProfiles(uid: String): Flow<List<VpnProfile>> = flow {
        require(uid.isNotBlank())
        val path = "users/$uid/vpnProfiles"
        emitAll(
            userDoc(uid).collection("vpnProfiles")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { it.toObjects(VpnProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logAndRethrow(uid, path, OperationType.LIST)
        )
    }

    suspend fun saveVpnProfile(profile: VpnProfile): Result<String> {
        var path = "users/unknown/vpnProfiles"
        return try {
            val uid = requireUserId()
            val coll = userDoc(uid).collection("vpnProfiles")
            val isNew = profile.id.isBlank()
            val docRef = if (isNew) coll.document() else coll.document(profile.id)
            path = docRef.path

            val safeEndpoint = profile.endpoint.trim().take(253)
            require(safeEndpoint.length >= 3) { "Valid endpoint host or IP is required" }

            val fields = mutableMapOf<String, Any?>(
                "label" to profile.label.trim().ifBlank { "VPN Node" }.take(80),
                "engine" to VpnEngine.fromRaw(profile.engine).name,
                "countryCode" to profile.countryCode.trim().uppercase().take(10).ifBlank { "US" },
                "countryName" to profile.countryName.trim().take(60).ifBlank { "United States" },
                "endpoint" to safeEndpoint,
                "port" to profile.port.coerceIn(1L, 65535L),
                "autoConnect" to profile.autoConnect,
                "autoFailover" to profile.autoFailover,
                "maxLatencyMs" to profile.maxLatencyMs.coerceIn(100L, 15000L),
                "lastLatencyMs" to profile.lastLatencyMs.coerceIn(0L, 60000L),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (isNew) {
                fields["userId"] = uid
                fields["createdAt"] = FieldValue.serverTimestamp()
                docRef.set(fields.filterValues { it != null }).await()
            } else {
                docRef.update(fields.filterValues { it != null }).await()
            }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteVpnProfile(profileId: String): Result<Unit> {
        var path = "users/unknown/vpnProfiles/$profileId"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("vpnProfiles").document(profileId)
            path = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Activity Logs ---
    fun observeActivityLogs(uid: String): Flow<List<ActivityLog>> = flow {
        require(uid.isNotBlank())
        val path = "users/$uid/activityLogs"
        emitAll(
            userDoc(uid).collection("activityLogs")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(100)
                .snapshots()
                .map { it.toObjects(ActivityLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logAndRethrow(uid, path, OperationType.LIST)
        )
    }

    suspend fun addActivityLog(
        category: LogCategory,
        tabLabel: String,
        url: String,
        message: String,
        pageTitle: String? = null,
        httpStatus: Int = 0,
        loadTimeMs: Int = 0,
        popupDetected: Boolean = false,
        brokenPage: Boolean = false
    ): Result<Unit> {
        var path = "users/unknown/activityLogs"
        return try {
            val uid = requireUserId()
            val docRef = userDoc(uid).collection("activityLogs").document()
            path = docRef.path
            val payload = mutableMapOf<String, Any?>(
                "userId" to uid,
                "category" to category.name,
                "tabLabel" to tabLabel.take(40).ifBlank { "SYS" },
                "url" to url.take(2048),
                "message" to message.trim().ifBlank { "Event recorded" }.take(500),
                "pageTitle" to pageTitle?.trim()?.take(300)?.ifBlank { null },
                "httpStatus" to httpStatus.coerceIn(0, 599).toLong(),
                "loadTimeMs" to loadTimeMs.coerceIn(0, 600000).toLong(),
                "popupDetected" to popupDetected,
                "brokenPage" to brokenPage,
                "createdAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun clearActivityLogs(ids: List<String>): Result<Unit> {
        var path = "users/unknown/activityLogs"
        return try {
            val uid = requireUserId()
            val coll = userDoc(uid).collection("activityLogs")
            path = coll.path
            val batch = db.batch()
            ids.take(400).forEach { id ->
                batch.delete(coll.document(id))
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
