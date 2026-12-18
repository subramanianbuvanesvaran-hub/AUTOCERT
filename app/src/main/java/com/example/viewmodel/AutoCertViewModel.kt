package com.example.viewmodel

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.firebase.unwrapFirestoreError
import com.example.data.model.AutomationProject
import com.example.data.model.AutomationStatus
import com.example.data.model.CertGenStatus
import com.example.data.model.CertificateTemplate
import com.example.data.model.EmailDeliveryStatus
import com.example.data.model.EmailLog
import com.example.data.model.GeneratedCertificate
import com.example.data.model.ParticipantRecord
import com.example.data.model.TemplateSourceType
import com.example.data.model.TextMappingField
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.data.model.ValidationStatus
import com.example.data.repository.AutoCertRepository
import com.example.engine.CertificatePdfEngine
import com.example.engine.EmailSendOutcome
import com.example.engine.GmailEmailEngine
import com.example.engine.ParsedSpreadsheet
import com.example.engine.SpreadsheetEngine
import com.google.firebase.Timestamp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalCoroutinesApi::class)
class AutoCertViewModel(
    private val repository: AutoCertRepository,
    val currentUserId: String,
    userDisplayName: String,
    userEmail: String,
    userPhotoUrl: String?
) : ViewModel() {

    private companion object {
        const val TAG = "AutoCertVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }

    init {
        viewModelScope.launch {
            repository.ensureUserProfileInitialized(userDisplayName, userEmail, userPhotoUrl)
        }
    }

    val userProfile: StateFlow<UiState<UserProfile?>> = repository.observeUserProfile(currentUserId)
        .map<UserProfile?, UiState<UserProfile?>> { UiState.Success(it) }
        .catch { error ->
            val root = unwrapFirestoreError(error)
            Log.w(TAG, "Error observing profile", root)
            emit(UiState.Error(root.message ?: "Failed to load profile"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)

    val automations: StateFlow<UiState<List<AutomationProject>>> = repository.observeAutomations(currentUserId)
        .map<List<AutomationProject>, UiState<List<AutomationProject>>> { UiState.Success(it) }
        .catch { error ->
            val root = unwrapFirestoreError(error)
            Log.w(TAG, "Error observing automations", root)
            emit(UiState.Error(root.message ?: "Failed to load automations"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)

    val templates: StateFlow<UiState<List<CertificateTemplate>>> = repository.observeTemplates(currentUserId)
        .map<List<CertificateTemplate>, UiState<List<CertificateTemplate>>> { UiState.Success(it) }
        .catch { error ->
            val root = unwrapFirestoreError(error)
            Log.w(TAG, "Error observing templates", root)
            emit(UiState.Error(root.message ?: "Failed to load templates"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)

    val certificates: StateFlow<UiState<List<GeneratedCertificate>>> = repository.observeCertificates(currentUserId)
        .map<List<GeneratedCertificate>, UiState<List<GeneratedCertificate>>> { UiState.Success(it) }
        .catch { error ->
            val root = unwrapFirestoreError(error)
            Log.w(TAG, "Error observing certificates", root)
            emit(UiState.Error(root.message ?: "Failed to load certificates"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)

    val emailLogs: StateFlow<UiState<List<EmailLog>>> = repository.observeEmailLogs(currentUserId)
        .map<List<EmailLog>, UiState<List<EmailLog>>> { UiState.Success(it) }
        .catch { error ->
            val root = unwrapFirestoreError(error)
            Log.w(TAG, "Error observing email logs", root)
            emit(UiState.Error(root.message ?: "Failed to load email logs"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)

    private val _activeAutomationId = MutableStateFlow<String?>(null)
    val activeAutomationId: StateFlow<String?> = _activeAutomationId.asStateFlow()

    val activeAutomation: StateFlow<AutomationProject?> = _activeAutomationId
        .flatMapLatest { id ->
            if (id.isNullOrBlank()) flowOf(null)
            else repository.observeAutomation(currentUserId, id)
        }
        .catch { error ->
            val root = unwrapFirestoreError(error)
            Log.w(TAG, "Error observing active automation", root)
            emit(null)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), null)

    val activeParticipants: StateFlow<List<ParticipantRecord>> = _activeAutomationId
        .flatMapLatest { id ->
            if (id.isNullOrBlank()) flowOf(emptyList())
            else repository.observeParticipants(currentUserId, id)
        }
        .catch { error ->
            val root = unwrapFirestoreError(error)
            Log.w(TAG, "Error observing participants", root)
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptyList())

    // In-memory Gmail API OAuth token for the active session (never persisted in plain text)
    private val _gmailAccessToken = MutableStateFlow<String?>(null)
    val gmailAccessToken: StateFlow<String?> = _gmailAccessToken.asStateFlow()

    private val _lastSpreadsheet = MutableStateFlow<ParsedSpreadsheet?>(null)
    val lastSpreadsheet: StateFlow<ParsedSpreadsheet?> = _lastSpreadsheet.asStateFlow()

    private val _isProcessingPaused = MutableStateFlow(false)
    val isProcessingPaused: StateFlow<Boolean> = _isProcessingPaused.asStateFlow()

    private val _isProcessingRunning = MutableStateFlow(false)
    val isProcessingRunning: StateFlow<Boolean> = _isProcessingRunning.asStateFlow()

    private val _processingLogs = MutableStateFlow<List<String>>(emptyList())
    val processingLogs: StateFlow<List<String>> = _processingLogs.asStateFlow()

    private val _currentProcessingLabel = MutableStateFlow("Idle")
    val currentProcessingLabel: StateFlow<String> = _currentProcessingLabel.asStateFlow()

    private val _toastMessage = MutableStateFlow<Pair<String, Boolean>?>(null)
    val toastMessage: StateFlow<Pair<String, Boolean>?> = _toastMessage.asStateFlow()

    private var processingJob: Job? = null

    fun showToast(message: String, isError: Boolean = false) {
        _toastMessage.value = message to isError
    }

    fun clearToast() {
        _toastMessage.value = null
    }

    fun selectAutomation(automationId: String?) {
        _activeAutomationId.value = automationId
        _lastSpreadsheet.value = null
    }

    fun setGmailToken(token: String?, connectedEmail: String? = null) {
        _gmailAccessToken.value = token
        viewModelScope.launch {
            val safeUpdates = buildMap<String, Any> {
                put("emailConnected", !token.isNullOrBlank())
                put("emailProvider", if (!token.isNullOrBlank()) "GMAIL_API" else "DEVICE_MAIL")
                if (!connectedEmail.isNullOrBlank()) put("senderEmail", connectedEmail)
                if (!token.isNullOrBlank()) {
                    put("lastConnectedAt", com.google.firebase.firestore.FieldValue.serverTimestamp())
                }
            }
            repository.updateUserProfile(safeUpdates)
        }
    }

    fun createNewAutomation(
        projectName: String,
        eventName: String,
        organizationName: String,
        eventDate: String,
        onCreated: (String) -> Unit
    ) {
        val profile = (userProfile.value as? UiState.Success)?.data
        val senderName = profile?.senderName?.ifBlank { profile.displayName } ?: "Event Organizer"
        val senderEmail = profile?.senderEmail?.ifBlank { profile.email } ?: ""
        viewModelScope.launch {
            val res = repository.createAutomation(
                projectName = projectName,
                eventName = eventName,
                organizationName = organizationName,
                eventDate = eventDate,
                senderName = senderName,
                senderEmail = senderEmail
            )
            res.onSuccess { id ->
                _activeAutomationId.value = id
                showToast("Automation project created")
                onCreated(id)
            }.onFailure {
                showToast(it.localizedMessage ?: "Failed to create automation", isError = true)
            }
        }
    }

    fun createDemoAutomation(onCreated: (String) -> Unit) {
        val profile = (userProfile.value as? UiState.Success)?.data
        val senderName = profile?.senderName?.ifBlank { profile.displayName } ?: "AutoCert Demo"
        val senderEmail = profile?.senderEmail?.ifBlank { profile.email } ?: "demo@autocert.app"
        viewModelScope.launch {
            repository.updateUserProfile(mapOf("demoModeEnabled" to true))
            val res = repository.createDemoAutomation(senderName, senderEmail)
            res.onSuccess { id ->
                _activeAutomationId.value = id
                showToast("Demo automation loaded with 3 sample participants")
                onCreated(id)
            }.onFailure {
                showToast(it.localizedMessage ?: "Failed to create demo automation", isError = true)
            }
        }
    }

    fun updateAutomationFields(automationId: String, updates: Map<String, Any>, silent: Boolean = true) {
        viewModelScope.launch {
            val res = repository.updateAutomation(automationId, updates)
            if (!silent) {
                res.onSuccess { showToast("Draft saved") }
                    .onFailure { showToast(it.localizedMessage ?: "Save failed", isError = true) }
            }
        }
    }

    fun deleteAutomation(automationId: String) {
        viewModelScope.launch {
            repository.deleteAutomation(automationId)
                .onSuccess {
                    if (_activeAutomationId.value == automationId) _activeAutomationId.value = null
                    showToast("Automation deleted")
                }
                .onFailure { showToast(it.localizedMessage ?: "Delete failed", isError = true) }
        }
    }

    fun duplicateAutomation(project: AutomationProject, onCreated: (String) -> Unit) {
        viewModelScope.launch {
            repository.duplicateAutomation(project)
                .onSuccess { newId ->
                    showToast("Project duplicated")
                    onCreated(newId)
                }
                .onFailure { showToast(it.localizedMessage ?: "Duplicate failed", isError = true) }
        }
    }

    fun importSpreadsheet(context: Context, automationId: String, uri: Uri) {
        viewModelScope.launch {
            val parseRes = SpreadsheetEngine.parseUri(context, uri)
            parseRes.onSuccess { parsed ->
                _lastSpreadsheet.value = parsed
                val participants = SpreadsheetEngine.buildValidatedParticipants(
                    userId = currentUserId,
                    automationId = automationId,
                    spreadsheet = parsed,
                    nameColIndex = parsed.nameColIndex,
                    emailColIndex = parsed.emailColIndex,
                    certTypeColIndex = parsed.certTypeColIndex
                )
                saveParticipantsAndSummary(automationId, parsed.fileName, parsed.fileSizeBytes, participants)
                showToast("Imported ${participants.size} rows from ${parsed.fileName}")
            }.onFailure {
                showToast(it.localizedMessage ?: "Failed to parse spreadsheet", isError = true)
            }
        }
    }

    fun remapSpreadsheetColumns(
        automationId: String,
        nameColIdx: Int,
        emailColIdx: Int,
        certTypeColIdx: Int
    ) {
        val current = _lastSpreadsheet.value ?: return
        val updated = current.copy(
            nameColIndex = nameColIdx,
            emailColIndex = emailColIdx,
            certTypeColIndex = certTypeColIdx
        )
        _lastSpreadsheet.value = updated
        viewModelScope.launch {
            val participants = SpreadsheetEngine.buildValidatedParticipants(
                userId = currentUserId,
                automationId = automationId,
                spreadsheet = updated,
                nameColIndex = nameColIdx,
                emailColIndex = emailColIdx,
                certTypeColIndex = certTypeColIdx
            )
            saveParticipantsAndSummary(automationId, updated.fileName, updated.fileSizeBytes, participants)
            showToast("Columns remapped (${participants.size} records)")
        }
    }

    private suspend fun saveParticipantsAndSummary(
        automationId: String,
        fileName: String,
        fileSize: Long,
        participants: List<ParticipantRecord>
    ) {
        repository.replaceParticipants(automationId, participants)
        val validCount = participants.count { !it.excluded && it.validationEnum() == ValidationStatus.VALID }
        repository.updateAutomation(
            automationId,
            mapOf(
                "excelFileName" to fileName.take(255),
                "excelFileSizeBytes" to fileSize,
                "totalParticipants" to participants.size,
                "validParticipants" to validCount,
                "emailsPending" to validCount
            )
        )
    }

    fun editParticipantRow(
        automationId: String,
        participant: ParticipantRecord,
        newName: String,
        newEmail: String,
        newType: String
    ) {
        viewModelScope.launch {
            val updatedList = activeParticipants.value.map {
                if (it.id == participant.id) it.copy(name = newName.trim(), email = newEmail.trim(), certificateType = newType.trim())
                else it
            }
            val revalidated = SpreadsheetEngine.revalidateParticipants(updatedList)
            val target = revalidated.firstOrNull { it.id == participant.id } ?: return@launch
            repository.updateParticipant(
                automationId,
                participant.id,
                mapOf(
                    "name" to target.name,
                    "email" to target.email,
                    "certificateType" to target.certificateType,
                    "validationStatus" to target.validationStatus
                )
            )
            val validCount = revalidated.count { !it.excluded && it.validationEnum() == ValidationStatus.VALID }
            repository.updateAutomation(automationId, mapOf("validParticipants" to validCount))
        }
    }

    fun toggleExcludeParticipant(automationId: String, participant: ParticipantRecord) {
        viewModelScope.launch {
            val toggled = !participant.excluded
            val updatedList = activeParticipants.value.map {
                if (it.id == participant.id) it.copy(excluded = toggled) else it
            }
            val revalidated = SpreadsheetEngine.revalidateParticipants(updatedList)
            val target = revalidated.firstOrNull { it.id == participant.id } ?: return@launch
            repository.updateParticipant(
                automationId,
                participant.id,
                mapOf(
                    "excluded" to toggled,
                    "validationStatus" to target.validationStatus
                )
            )
            val validCount = revalidated.count { !it.excluded && it.validationEnum() == ValidationStatus.VALID }
            repository.updateAutomation(automationId, mapOf("validParticipants" to validCount))
        }
    }

    fun selectTemplateForAutomation(
        automationId: String,
        template: CertificateTemplate
    ) {
        viewModelScope.launch {
            val uriOrKey = if (template.sourceEnum() == TemplateSourceType.BUILTIN) {
                template.builtInKey
            } else {
                template.localUri
            }
            repository.updateAutomation(
                automationId,
                mapOf(
                    "templateId" to template.id,
                    "templateName" to template.name,
                    "templateSourceType" to template.sourceType,
                    "templateUriOrKey" to uriOrKey,
                    "mappings" to template.defaultMappings
                )
            ).onSuccess { showToast("Template '${template.name}' applied") }
        }
    }

    fun saveCustomUploadedTemplate(
        context: Context,
        automationId: String?,
        uri: Uri,
        name: String,
        category: String,
        isPdf: Boolean
    ) {
        viewModelScope.launch {
            try {
                // Copy into internal app storage so URI permissions never expire across restarts
                val dir = File(context.filesDir, "templates").apply { mkdirs() }
                val ext = if (isPdf) "pdf" else "png"
                val dest = File(dir, "tpl_${System.currentTimeMillis()}.$ext")
                context.contentResolver.openInputStream(uri)?.use { input ->
                    dest.outputStream().use { output -> input.copyTo(output) }
                } ?: throw IllegalStateException("Could not read selected template file")

                val srcType = if (isPdf) TemplateSourceType.CUSTOM_PDF else TemplateSourceType.CUSTOM_IMAGE
                val tpl = CertificateTemplate(
                    userId = currentUserId,
                    name = name.ifBlank { "Custom Template" },
                    category = category.ifBlank { "Custom" },
                    sourceType = srcType.name,
                    builtInKey = "",
                    localUri = dest.absolutePath,
                    orientation = "LANDSCAPE",
                    widthPx = 1684L,
                    heightPx = 1190L,
                    defaultMappings = TextMappingField.defaultMappings().map { it.toMap() }
                )
                val savedId = repository.saveTemplate(tpl).getOrThrow()
                if (!automationId.isNullOrBlank()) {
                    repository.updateAutomation(
                        automationId,
                        mapOf(
                            "templateId" to savedId,
                            "templateName" to tpl.name,
                            "templateSourceType" to srcType.name,
                            "templateUriOrKey" to dest.absolutePath
                        )
                    )
                }
                showToast("Template uploaded and saved")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                showToast(e.localizedMessage ?: "Failed to import template", isError = true)
            }
        }
    }

    fun saveTemplate(template: CertificateTemplate) {
        viewModelScope.launch {
            repository.saveTemplate(template)
                .onSuccess { showToast("Template saved") }
                .onFailure { showToast(it.localizedMessage ?: "Save template failed", isError = true) }
        }
    }

    fun deleteTemplate(templateId: String) {
        viewModelScope.launch {
            repository.deleteTemplate(templateId)
                .onSuccess { showToast("Template removed") }
                .onFailure { showToast(it.localizedMessage ?: "Failed to remove template", isError = true) }
        }
    }

    fun sendTestEmail(
        context: Context,
        automation: AutomationProject,
        testRecipient: String
    ) {
        viewModelScope.launch {
            val token = _gmailAccessToken.value
            val sampleParticipant = activeParticipants.value.firstOrNull { !it.excluded }
                ?: ParticipantRecord(
                    id = "preview_sample",
                    userId = currentUserId,
                    automationId = automation.id,
                    name = "Rahul Sharma",
                    email = testRecipient,
                    certificateType = "Participation"
                )
            val pdfRes = CertificatePdfEngine.generateCertificatePdf(
                context = context,
                automation = automation,
                participant = sampleParticipant,
                mappings = automation.parsedMappings()
            )
            val pdfFile = pdfRes.getOrNull()
            val subject = CertificatePdfEngine.resolveVariables(automation.emailSubject, automation, sampleParticipant)
            val body = CertificatePdfEngine.resolveVariables(automation.emailBody, automation, sampleParticipant)

            if (!token.isNullOrBlank()) {
                val outcome = GmailEmailEngine.sendEmailWithGmailApi(
                    accessToken = token,
                    senderName = automation.senderName,
                    senderEmail = automation.senderEmail,
                    recipientEmail = testRecipient,
                    subject = "[TEST] $subject",
                    bodyText = body,
                    attachmentFile = pdfFile
                )
                when (outcome) {
                    is EmailSendOutcome.Sent -> {
                        repository.updateAutomation(automation.id, mapOf("testEmailVerified" to true))
                        showToast("Test email sent via Gmail API (ID: ${outcome.messageId.take(10)})")
                    }
                    is EmailSendOutcome.Failed -> {
                        showToast(outcome.errorMessage, isError = true)
                    }
                }
            } else {
                val launched = GmailEmailEngine.launchDeviceEmailClient(
                    context = context,
                    recipientEmail = testRecipient,
                    subject = "[TEST] $subject",
                    bodyText = body,
                    attachmentFile = pdfFile
                )
                if (launched) {
                    showToast("Opened device email client with test certificate PDF")
                } else {
                    showToast("Connect Gmail API in Step 1 or configure a mail app on this device.", isError = true)
                }
            }
        }
    }

    fun startAutomationEngine(
        context: Context,
        automation: AutomationProject,
        participants: List<ParticipantRecord>,
        retryFailedOnly: Boolean = false
    ) {
        if (_isProcessingRunning.value) return
        processingJob?.cancel()
        _isProcessingPaused.value = false
        _isProcessingRunning.value = true
        _processingLogs.value = emptyList()

        processingJob = viewModelScope.launch {
            val timeFmt = SimpleDateFormat("HH:mm:ss", Locale.getDefault())
            fun appendLog(msg: String) {
                val stamp = timeFmt.format(Date())
                _processingLogs.value = _processingLogs.value + "[$stamp] $msg"
            }

            try {
                val profile = (userProfile.value as? UiState.Success)?.data
                val demoMode = profile?.demoModeEnabled == true || automation.projectName.startsWith("[DEMO]")
                val token = _gmailAccessToken.value
                val mappings = automation.parsedMappings()

                val eligible = participants.filter { p ->
                    !p.excluded &&
                        p.validationEnum() == ValidationStatus.VALID &&
                        if (retryFailedOnly) p.emailStatusEnum() == EmailDeliveryStatus.FAILED
                        else p.emailStatusEnum() != EmailDeliveryStatus.SENT
                }

                appendLog("Starting engine for '${automation.projectName}' (${eligible.size} eligible recipients)")
                repository.updateAutomation(
                    automation.id,
                    mapOf(
                        "status" to AutomationStatus.PROCESSING.name,
                        "currentStep" to 7
                    )
                )

                var generatedCount = participants.count { it.certStatusEnum() == CertGenStatus.GENERATED }
                var sentCount = participants.count { it.emailStatusEnum() == EmailDeliveryStatus.SENT }
                var failedCount = if (retryFailedOnly) 0 else participants.count { it.emailStatusEnum() == EmailDeliveryStatus.FAILED }
                var pendingCount = eligible.size

                for ((index, participant) in eligible.withIndex()) {
                    while (_isProcessingPaused.value) {
                        _currentProcessingLabel.value = "Paused at ${index + 1}/${eligible.size}"
                        delay(350)
                    }

                    _currentProcessingLabel.value = "Processing ${participant.name} (${index + 1}/${eligible.size})"
                    appendLog("Generating PDF certificate for ${participant.name}...")

                    val pdfRes = CertificatePdfEngine.generateCertificatePdf(
                        context = context,
                        automation = automation,
                        participant = participant,
                        mappings = mappings
                    )
                    val pdfFile = pdfRes.getOrNull()
                    if (pdfFile == null) {
                        val err = pdfRes.exceptionOrNull()?.localizedMessage ?: "PDF generation failed"
                        appendLog("ERROR: PDF generation failed for ${participant.name}: $err")
                        repository.updateParticipant(
                            automation.id,
                            participant.id,
                            mapOf(
                                "certStatus" to CertGenStatus.FAILED.name,
                                "emailStatus" to EmailDeliveryStatus.FAILED.name,
                                "errorDetails" to err.take(1000)
                            )
                        )
                        failedCount++
                        pendingCount = (pendingCount - 1).coerceAtLeast(0)
                        continue
                    }

                    generatedCount++
                    val certId = repository.recordGeneratedCertificate(
                        GeneratedCertificate(
                            userId = currentUserId,
                            automationId = automation.id,
                            projectName = automation.projectName,
                            eventName = automation.eventName,
                            participantId = participant.id,
                            participantName = participant.name,
                            participantEmail = participant.email,
                            certificateType = participant.certificateType,
                            fileName = pdfFile.name,
                            localPdfPath = pdfFile.absolutePath
                        )
                    ).getOrDefault("")

                    val subject = CertificatePdfEngine.resolveVariables(automation.emailSubject, automation, participant)
                    val body = CertificatePdfEngine.resolveVariables(automation.emailBody, automation, participant)

                    val (finalEmailStatus, providerUsed, errMsg) = when {
                        !token.isNullOrBlank() -> {
                            appendLog("Sending via Gmail API to ${participant.email}...")
                            when (
                                val outcome = GmailEmailEngine.sendEmailWithGmailApi(
                                    accessToken = token,
                                    senderName = automation.senderName,
                                    senderEmail = automation.senderEmail,
                                    recipientEmail = participant.email,
                                    subject = subject,
                                    bodyText = body,
                                    attachmentFile = pdfFile
                                )
                            ) {
                                is EmailSendOutcome.Sent -> {
                                    appendLog("SENT to ${participant.email} (Gmail ID: ${outcome.messageId})")
                                    Triple(EmailDeliveryStatus.SENT, "GMAIL_API", "")
                                }
                                is EmailSendOutcome.Failed -> {
                                    appendLog("FAILED for ${participant.email}: ${outcome.errorMessage}")
                                    Triple(EmailDeliveryStatus.FAILED, "GMAIL_API", outcome.errorMessage)
                                }
                            }
                        }
                        demoMode -> {
                            delay(250)
                            appendLog("[DEMO] Simulated dispatch for ${participant.email} with ${pdfFile.name}")
                            Triple(EmailDeliveryStatus.QUEUED, "DEMO_MODE", "Demo mode: no live Gmail OAuth token; PDF generated locally")
                        }
                        else -> {
                            val msg = "Gmail API not authorized. Authorize Gmail in Step 1 to dispatch live emails."
                            appendLog("FAILED for ${participant.email}: $msg")
                            Triple(EmailDeliveryStatus.FAILED, "GMAIL_API", msg)
                        }
                    }

                    when (finalEmailStatus) {
                        EmailDeliveryStatus.SENT -> sentCount++
                        EmailDeliveryStatus.FAILED -> failedCount++
                        else -> {}
                    }
                    pendingCount = (pendingCount - 1).coerceAtLeast(0)

                    repository.updateParticipant(
                        automation.id,
                        participant.id,
                        mapOf(
                            "certStatus" to CertGenStatus.GENERATED.name,
                            "emailStatus" to finalEmailStatus.name,
                            "certFileName" to pdfFile.name,
                            "certLocalPath" to pdfFile.absolutePath,
                            "errorDetails" to errMsg.take(1000)
                        )
                    )

                    repository.recordEmailLog(
                        EmailLog(
                            userId = currentUserId,
                            automationId = automation.id,
                            certificateId = certId,
                            participantId = participant.id,
                            participantName = participant.name,
                            recipientEmail = participant.email,
                            subject = subject,
                            attachmentName = pdfFile.name,
                            status = finalEmailStatus.name,
                            provider = providerUsed,
                            errorDetails = errMsg.take(1000),
                            idempotencyKey = "${participant.idempotencyKey}_${System.currentTimeMillis()}"
                        )
                    )

                    repository.updateAutomation(
                        automation.id,
                        mapOf(
                            "certsGenerated" to generatedCount,
                            "emailsSent" to sentCount,
                            "emailsFailed" to failedCount,
                            "emailsPending" to pendingCount
                        )
                    )
                }

                repository.updateAutomation(
                    automation.id,
                    mapOf(
                        "status" to AutomationStatus.COMPLETED.name,
                        "currentStep" to 8,
                        "certsGenerated" to generatedCount,
                        "emailsSent" to sentCount,
                        "emailsFailed" to failedCount,
                        "emailsPending" to 0
                    )
                )
                _currentProcessingLabel.value = "Completed"
                appendLog("Automation completed. Sent: $sentCount, Failed: $failedCount")
            } catch (e: CancellationException) {
                repository.updateAutomation(
                    automation.id,
                    mapOf("status" to AutomationStatus.CANCELLED.name)
                )
                _currentProcessingLabel.value = "Cancelled"
                throw e
            } finally {
                _isProcessingRunning.value = false
                _isProcessingPaused.value = false
            }
        }
    }

    fun pauseProcessing(automationId: String) {
        _isProcessingPaused.value = true
        updateAutomationFields(automationId, mapOf("status" to AutomationStatus.PAUSED.name))
    }

    fun resumeProcessing(automationId: String) {
        _isProcessingPaused.value = false
        updateAutomationFields(automationId, mapOf("status" to AutomationStatus.PROCESSING.name))
    }

    fun cancelProcessing() {
        processingJob?.cancel()
        _isProcessingRunning.value = false
        _isProcessingPaused.value = false
    }

    fun updateSettings(updates: Map<String, Any>) {
        viewModelScope.launch {
            repository.updateUserProfile(updates)
                .onSuccess { showToast("Settings updated") }
                .onFailure { showToast(it.localizedMessage ?: "Update failed", isError = true) }
        }
    }
}
