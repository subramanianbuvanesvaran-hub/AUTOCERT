package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.firebase.OperationType
import com.example.data.firebase.handleFirestoreError
import com.example.data.model.AutomationProject
import com.example.data.model.AutomationStatus
import com.example.data.model.CertGenStatus
import com.example.data.model.CertificateTemplate
import com.example.data.model.DEFAULT_EMAIL_BODY
import com.example.data.model.EmailDeliveryStatus
import com.example.data.model.EmailLog
import com.example.data.model.GeneratedCertificate
import com.example.data.model.ParticipantRecord
import com.example.data.model.TemplateSourceType
import com.example.data.model.TextMappingField
import com.example.data.model.UserProfile
import com.example.data.model.ValidationStatus
import com.example.data.model.createAutomationPayload
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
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
import java.util.UUID

class AutoCertRepository(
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
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    private fun userDoc(uid: String) = db.collection("users").document(uid)
    private fun automationsCol(uid: String) = userDoc(uid).collection("automations")
    private fun participantsCol(uid: String, automationId: String) =
        automationsCol(uid).document(automationId).collection("participants")
    private fun templatesCol(uid: String) = userDoc(uid).collection("templates")
    private fun certificatesCol(uid: String) = userDoc(uid).collection("certificates")
    private fun emailLogsCol(uid: String) = userDoc(uid).collection("emailLogs")

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Cross-user observation denied." }
        val path = "users/$uid"
        emitAll(
            userDoc(uid).snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .catch { error -> logFlowError(error, OperationType.GET, path, uid) }
        )
    }

    fun observeAutomations(userId: String): Flow<List<AutomationProject>> = flow {
        val uid = requireUserId()
        check(uid == userId)
        val path = "users/$uid/automations"
        emitAll(
            automationsCol(uid)
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snap ->
                    snap.toObjects(AutomationProject::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error -> logFlowError(error, OperationType.LIST, path, uid) }
        )
    }

    fun observeAutomation(userId: String, automationId: String): Flow<AutomationProject?> = flow {
        val uid = requireUserId()
        check(uid == userId)
        val path = "users/$uid/automations/$automationId"
        emitAll(
            automationsCol(uid).document(automationId)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(AutomationProject::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .catch { error -> logFlowError(error, OperationType.GET, path, uid) }
        )
    }

    fun observeParticipants(userId: String, automationId: String): Flow<List<ParticipantRecord>> = flow {
        val uid = requireUserId()
        check(uid == userId)
        val path = "users/$uid/automations/$automationId/participants"
        emitAll(
            participantsCol(uid, automationId)
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .snapshots()
                .map { snap ->
                    snap.toObjects(ParticipantRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error -> logFlowError(error, OperationType.LIST, path, uid) }
        )
    }

    fun observeTemplates(userId: String): Flow<List<CertificateTemplate>> = flow {
        val uid = requireUserId()
        check(uid == userId)
        val path = "users/$uid/templates"
        emitAll(
            templatesCol(uid)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snap ->
                    snap.toObjects(CertificateTemplate::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error -> logFlowError(error, OperationType.LIST, path, uid) }
        )
    }

    fun observeCertificates(userId: String): Flow<List<GeneratedCertificate>> = flow {
        val uid = requireUserId()
        check(uid == userId)
        val path = "users/$uid/certificates"
        emitAll(
            certificatesCol(uid)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snap ->
                    snap.toObjects(GeneratedCertificate::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error -> logFlowError(error, OperationType.LIST, path, uid) }
        )
    }

    fun observeEmailLogs(userId: String): Flow<List<EmailLog>> = flow {
        val uid = requireUserId()
        check(uid == userId)
        val path = "users/$uid/emailLogs"
        emitAll(
            emailLogsCol(uid)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snap ->
                    snap.toObjects(EmailLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error -> logFlowError(error, OperationType.LIST, path, uid) }
        )
    }

    private fun logFlowError(error: Throwable, op: OperationType, path: String, uid: String): Nothing {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, op, path)
        }
        throw error
    }

    suspend fun ensureUserProfileInitialized(
        displayName: String,
        email: String,
        photoUrl: String?
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not authenticated"))
        val docRef = userDoc(uid)
        return try {
            val existing = docRef.get().await()
            if (!existing.exists()) {
                val safeName = displayName.ifBlank { "AutoCert User" }.take(120)
                val safeEmail = email.ifBlank { "user@autocert.app" }.take(200)
                val payload = buildMap<String, Any> {
                    put("userId", uid)
                    put("displayName", safeName)
                    put("email", safeEmail)
                    if (!photoUrl.isNullOrBlank()) put("photoUrl", photoUrl.take(500))
                    put("senderName", safeName)
                    put("senderEmail", safeEmail)
                    put("emailProvider", "GMAIL_API")
                    put("emailConnected", false)
                    put("defaultCertFormat", "PDF")
                    put("defaultEmailTemplate", DEFAULT_EMAIL_BODY)
                    put("dateFormat", "MMM dd, yyyy")
                    put("timeZone", java.util.TimeZone.getDefault().id.take(60))
                    put("notifyCompletion", true)
                    put("notifyFailures", true)
                    put("notifySecurity", true)
                    put("demoModeEnabled", false)
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                docRef.set(payload).await()
                seedBuiltInTemplatesIfEmpty(uid)
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    private suspend fun seedBuiltInTemplatesIfEmpty(uid: String) {
        val existingTemplates = templatesCol(uid).limit(1).get().await()
        if (!existingTemplates.isEmpty) return

        val defaults = listOf(
            Triple("builtin_participation", "Emerald Geometric Participation", "Participation" to "participation"),
            Triple("builtin_winner", "Crimson Prestige Winner", "Winner" to "winner"),
            Triple("builtin_appreciation", "Modern Architectural Appreciation", "Appreciation" to "appreciation")
        )
        val batch = db.batch()
        defaults.forEach { (id, name, catKey) ->
            val ref = templatesCol(uid).document(id)
            batch.set(
                ref,
                mapOf(
                    "userId" to uid,
                    "name" to name,
                    "category" to catKey.first,
                    "sourceType" to TemplateSourceType.BUILTIN.name,
                    "builtInKey" to catKey.second,
                    "localUri" to "",
                    "orientation" to "LANDSCAPE",
                    "widthPx" to 1684,
                    "heightPx" to 1190,
                    "defaultMappings" to TextMappingField.defaultMappings().map { it.toMap() },
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
        }
        batch.commit().await()
    }

    suspend fun updateUserProfile(updates: Map<String, Any>): Result<Unit> {
        var path = "users/unknown"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid)
            path = ref.path
            val safeUpdates = updates.toMutableMap().apply {
                put("updatedAt", FieldValue.serverTimestamp())
            }
            ref.update(safeUpdates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun createAutomation(
        projectName: String,
        eventName: String,
        organizationName: String,
        eventDate: String,
        senderName: String,
        senderEmail: String
    ): Result<String> {
        var path = "users/unknown/automations"
        return try {
            val uid = requireUserId()
            val ref = automationsCol(uid).document()
            path = ref.path
            val payload = createAutomationPayload(
                userId = uid,
                projectName = projectName.ifBlank { "Untitled Automation" },
                eventName = eventName,
                organizationName = organizationName,
                eventDate = eventDate,
                senderName = senderName,
                senderEmail = senderEmail
            )
            ref.set(payload).await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateAutomation(automationId: String, updates: Map<String, Any>): Result<Unit> {
        var path = "users/unknown/automations/$automationId"
        return try {
            val uid = requireUserId()
            require(automationId.isNotBlank())
            val ref = automationsCol(uid).document(automationId)
            path = ref.path
            val safeUpdates = updates.toMutableMap().apply {
                put("updatedAt", FieldValue.serverTimestamp())
            }
            ref.update(safeUpdates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteAutomation(automationId: String): Result<Unit> {
        var path = "users/unknown/automations/$automationId"
        return try {
            val uid = requireUserId()
            val autoRef = automationsCol(uid).document(automationId)
            path = autoRef.path
            val parts = participantsCol(uid, automationId).get().await()
            val batch = db.batch()
            parts.documents.forEach { batch.delete(it.reference) }
            batch.delete(autoRef)
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun duplicateAutomation(source: AutomationProject): Result<String> {
        var path = "users/unknown/automations"
        return try {
            val uid = requireUserId()
            val ref = automationsCol(uid).document()
            path = ref.path
            val payload = mapOf(
                "userId" to uid,
                "projectName" to "${source.projectName} (Copy)".take(150),
                "eventName" to source.eventName.take(150),
                "organizationName" to source.organizationName.take(150),
                "eventDate" to source.eventDate.take(60),
                "status" to AutomationStatus.DRAFT.name,
                "currentStep" to 1,
                "senderName" to source.senderName.take(120),
                "senderEmail" to source.senderEmail.take(200),
                "excelFileName" to "",
                "excelFileSizeBytes" to 0,
                "templateId" to source.templateId,
                "templateName" to source.templateName,
                "templateSourceType" to source.templateSourceType,
                "templateUriOrKey" to source.templateUriOrKey,
                "emailSubject" to source.emailSubject,
                "emailBody" to source.emailBody,
                "attachmentPattern" to source.attachmentPattern,
                "testEmailVerified" to false,
                "totalParticipants" to 0,
                "validParticipants" to 0,
                "certsGenerated" to 0,
                "emailsSent" to 0,
                "emailsFailed" to 0,
                "emailsPending" to 0,
                "mappings" to source.mappings,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ref.set(payload).await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun replaceParticipants(
        automationId: String,
        rows: List<ParticipantRecord>
    ): Result<Unit> {
        var path = "users/unknown/automations/$automationId/participants"
        return try {
            val uid = requireUserId()
            val col = participantsCol(uid, automationId)
            path = col.path
            val existing = col.get().await()
            val deleteBatch = db.batch()
            existing.documents.forEach { deleteBatch.delete(it.reference) }
            if (!existing.isEmpty) deleteBatch.commit().await()

            rows.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { row ->
                    val docId = row.id.ifBlank { "p_${UUID.randomUUID().toString().replace("-", "").take(12)}" }
                    val docRef = col.document(docId)
                    val payload = mapOf(
                        "userId" to uid,
                        "automationId" to automationId,
                        "name" to row.name.take(150),
                        "email" to row.email.take(200),
                        "certificateType" to row.certificateType.take(100),
                        "customFields" to row.customFields,
                        "validationStatus" to row.validationStatus,
                        "excluded" to row.excluded,
                        "certStatus" to row.certStatus,
                        "emailStatus" to row.emailStatus,
                        "certFileName" to row.certFileName.take(255),
                        "certLocalPath" to row.certLocalPath.take(1000),
                        "errorDetails" to row.errorDetails.take(1000),
                        "idempotencyKey" to row.idempotencyKey.ifBlank { "${automationId}_$docId" }.take(200),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    batch.set(docRef, payload)
                }
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updateParticipant(
        automationId: String,
        participantId: String,
        updates: Map<String, Any>
    ): Result<Unit> {
        var path = "users/unknown/automations/$automationId/participants/$participantId"
        return try {
            val uid = requireUserId()
            val ref = participantsCol(uid, automationId).document(participantId)
            path = ref.path
            val safeUpdates = updates.toMutableMap().apply {
                put("updatedAt", FieldValue.serverTimestamp())
            }
            ref.update(safeUpdates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun recordGeneratedCertificate(cert: GeneratedCertificate): Result<String> {
        var path = "users/unknown/certificates"
        return try {
            val uid = requireUserId()
            val ref = certificatesCol(uid).document()
            path = ref.path
            ref.set(
                mapOf(
                    "userId" to uid,
                    "automationId" to cert.automationId,
                    "projectName" to cert.projectName.take(150),
                    "eventName" to cert.eventName.take(150),
                    "participantId" to cert.participantId,
                    "participantName" to cert.participantName.take(150),
                    "participantEmail" to cert.participantEmail.take(200),
                    "certificateType" to cert.certificateType.take(100),
                    "fileName" to cert.fileName.take(255),
                    "localPdfPath" to cert.localPdfPath.take(1000),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun recordEmailLog(log: EmailLog): Result<String> {
        var path = "users/unknown/emailLogs"
        return try {
            val uid = requireUserId()
            val ref = emailLogsCol(uid).document()
            path = ref.path
            val payload = buildMap<String, Any> {
                put("userId", uid)
                put("automationId", log.automationId)
                if (log.certificateId.isNotBlank()) put("certificateId", log.certificateId)
                put("participantId", log.participantId)
                put("participantName", log.participantName.take(150))
                put("recipientEmail", log.recipientEmail.take(200))
                put("subject", log.subject.take(300))
                put("attachmentName", log.attachmentName.take(255))
                put("status", log.status)
                put("provider", log.provider.take(60))
                put("errorDetails", log.errorDetails.take(1000))
                put("idempotencyKey", log.idempotencyKey.take(200))
                if (log.status == EmailDeliveryStatus.SENT.name) {
                    put("sentAt", FieldValue.serverTimestamp())
                }
                put("createdAt", FieldValue.serverTimestamp())
            }
            ref.set(payload).await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun saveTemplate(template: CertificateTemplate): Result<String> {
        var path = "users/unknown/templates"
        return try {
            val uid = requireUserId()
            val docRef = if (template.id.isNotBlank()) templatesCol(uid).document(template.id) else templatesCol(uid).document()
            path = docRef.path
            if (template.id.isNotBlank()) {
                docRef.update(
                    mapOf(
                        "name" to template.name.take(120),
                        "category" to template.category.take(60),
                        "sourceType" to template.sourceType,
                        "builtInKey" to template.builtInKey.take(100),
                        "localUri" to template.localUri.take(1000),
                        "orientation" to template.orientation,
                        "widthPx" to template.widthPx,
                        "heightPx" to template.heightPx,
                        "defaultMappings" to template.defaultMappings,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "name" to template.name.take(120),
                        "category" to template.category.take(60),
                        "sourceType" to template.sourceType,
                        "builtInKey" to template.builtInKey.take(100),
                        "localUri" to template.localUri.take(1000),
                        "orientation" to template.orientation,
                        "widthPx" to template.widthPx,
                        "heightPx" to template.heightPx,
                        "defaultMappings" to template.defaultMappings,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteTemplate(templateId: String): Result<Unit> {
        var path = "users/unknown/templates/$templateId"
        return try {
            val uid = requireUserId()
            val ref = templatesCol(uid).document(templateId)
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

    suspend fun createDemoAutomation(senderName: String, senderEmail: String): Result<String> {
        return try {
            val uid = requireUserId()
            val autoId = createAutomation(
                projectName = "[DEMO] Annual Tech Symposium 2026",
                eventName = "Annual Tech Symposium 2026",
                organizationName = "AutoCert Academy",
                eventDate = "December 18, 2026",
                senderName = senderName,
                senderEmail = senderEmail
            ).getOrThrow()

            val demoParticipants = listOf(
                ParticipantRecord(
                    userId = uid,
                    automationId = autoId,
                    name = "Rahul Verma",
                    email = "rahul@example.com",
                    certificateType = "Participation",
                    validationStatus = ValidationStatus.VALID.name,
                    excluded = false,
                    certStatus = CertGenStatus.PENDING.name,
                    emailStatus = EmailDeliveryStatus.PENDING.name,
                    idempotencyKey = "${autoId}_demo_1"
                ),
                ParticipantRecord(
                    userId = uid,
                    automationId = autoId,
                    name = "Priya Nair",
                    email = "priya@example.com",
                    certificateType = "Winner",
                    validationStatus = ValidationStatus.VALID.name,
                    excluded = false,
                    certStatus = CertGenStatus.PENDING.name,
                    emailStatus = EmailDeliveryStatus.PENDING.name,
                    idempotencyKey = "${autoId}_demo_2"
                ),
                ParticipantRecord(
                    userId = uid,
                    automationId = autoId,
                    name = "Arjun Mehta",
                    email = "arjun@example.com",
                    certificateType = "Appreciation",
                    validationStatus = ValidationStatus.VALID.name,
                    excluded = false,
                    certStatus = CertGenStatus.PENDING.name,
                    emailStatus = EmailDeliveryStatus.PENDING.name,
                    idempotencyKey = "${autoId}_demo_3"
                )
            )
            replaceParticipants(autoId, demoParticipants).getOrThrow()
            updateAutomation(
                autoId,
                mapOf(
                    "currentStep" to 4,
                    "excelFileName" to "demo_symposium_participants.xlsx",
                    "excelFileSizeBytes" to 4820,
                    "totalParticipants" to 3,
                    "validParticipants" to 3,
                    "emailsPending" to 3
                )
            )
            Result.success(autoId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
