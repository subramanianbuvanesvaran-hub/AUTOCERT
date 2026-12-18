package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.AutomationProject
import com.example.data.model.CertificateTemplate
import com.example.data.model.ParticipantRecord
import com.example.data.model.UserProfile
import com.example.data.model.ValidationStatus
import com.example.ui.components.ErrorBanner
import com.example.ui.components.PrimaryButton
import com.example.ui.components.ProgressStepper
import com.example.ui.components.SecondaryButton
import com.example.ui.theme.LocalAutoCertColors
import com.example.viewmodel.AutoCertViewModel

private val WIZARD_STEPS = listOf(
    "Sender",
    "Excel",
    "Template",
    "Mapping",
    "Email",
    "Review",
    "Process",
    "Report"
)

private val STEP_TITLES = listOf(
    "Step 1: Sender Email Setup",
    "Step 2: Excel Upload & Validation",
    "Step 3: Certificate Upload",
    "Step 4: Certificate Text Mapping",
    "Step 5: Email Message Configuration",
    "Step 6: Preview & Validation",
    "Step 7: Automation Processing",
    "Step 8: Completion Report"
)

private val STEP_DESCRIPTIONS = listOf(
    "Authorize your Gmail account and verify sender identity.",
    "Upload .xlsx, .xls, or .csv participant records and resolve any validation issues.",
    "Select a built-in design or upload a PNG, JPG, or PDF certificate template.",
    "Drag and customize dynamic variables with live participant preview.",
    "Compose personalized email subject, body, and PDF attachment naming.",
    "Inspect every check before confirming bulk certificate delivery.",
    "Generate individual PDF certificates and dispatch personalized emails.",
    "Download certificates, ZIP archive, Excel report, or retry failed sends."
)

@Composable
fun WizardScreen(
    viewModel: AutoCertViewModel,
    userProfile: UserProfile?,
    automation: AutomationProject?,
    participants: List<ParticipantRecord>,
    templates: List<CertificateTemplate>,
    gmailAccessToken: String?,
    isProcessingRunning: Boolean,
    isProcessingPaused: Boolean,
    processingLogs: List<String>,
    processingLabel: String,
    onBackToDashboard: () -> Unit,
    onNavigateToCertificates: () -> Unit
) {
    val colors = LocalAutoCertColors.current
    val context = LocalContext.current

    var currentStep by remember(automation?.id) {
        mutableIntStateOf((automation?.currentStep?.toInt() ?: 1).coerceIn(1, 8))
    }
    var validationBanner by remember { mutableStateOf<String?>(null) }
    var showCreateProjectDialog by remember(automation?.id) {
        mutableStateOf(automation == null)
    }

    LaunchedEffect(automation?.currentStep) {
        val serverStep = automation?.currentStep?.toInt()
        if (serverStep != null && (serverStep == 7 || serverStep == 8) && isProcessingRunning) {
            currentStep = serverStep
        }
    }

    if (automation == null || showCreateProjectDialog) {
        NewAutomationDialog(
            onDismiss = {
                if (automation == null) onBackToDashboard()
                else showCreateProjectDialog = false
            },
            onCreate = { project, event, org, date ->
                viewModel.createNewAutomation(project, event, org, date) {
                    showCreateProjectDialog = false
                }
            }
        )
    }

    if (automation == null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.charcoalBlack),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "Configure your new automation project...",
                style = MaterialTheme.typography.bodyLarge,
                color = colors.mutedGrey
            )
        }
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.charcoalBlack)
    ) {
        // Top Wizard Header & Breadcrumbs
        Surface(
            color = colors.deepCharcoal,
            border = BorderStroke(1.dp, colors.subtleBorder)
        ) {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Automations / ${automation.projectName}",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.auroraGreen
                        )
                        Text(
                            text = STEP_TITLES[currentStep - 1],
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = STEP_DESCRIPTIONS[currentStep - 1],
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.mutedGrey
                        )
                    }
                    TextButton(
                        onClick = {
                            viewModel.updateAutomationFields(
                                automation.id,
                                mapOf("currentStep" to currentStep),
                                silent = false
                            )
                        },
                        modifier = Modifier.testTag("save_draft_button")
                    ) {
                        androidx.compose.material3.Icon(
                            Icons.Outlined.Save,
                            contentDescription = "Save Draft",
                            tint = colors.auroraGreen
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("Save Draft", color = colors.auroraGreen)
                    }
                }
                Spacer(Modifier.height(8.dp))
                ProgressStepper(
                    currentStep = currentStep,
                    steps = WIZARD_STEPS,
                    onStepClick = { target ->
                        validationBanner = null
                        if (target <= currentStep || target <= 6) {
                            currentStep = target
                            viewModel.updateAutomationFields(automation.id, mapOf("currentStep" to target))
                        }
                    }
                )
            }
        }

        // Scrollable Step Content
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (validationBanner != null) {
                ErrorBanner(message = validationBanner!!)
            }

            when (currentStep) {
                1 -> WizardStep1SenderSetup(
                    viewModel = viewModel,
                    userProfile = userProfile,
                    automation = automation,
                    gmailAccessToken = gmailAccessToken
                )
                2 -> WizardStep2ExcelUpload(
                    viewModel = viewModel,
                    automation = automation,
                    participants = participants
                )
                3 -> WizardStep3CertificateUpload(
                    viewModel = viewModel,
                    automation = automation,
                    templates = templates
                )
                4 -> WizardStep4TextMapping(
                    viewModel = viewModel,
                    automation = automation,
                    participants = participants
                )
                5 -> WizardStep5EmailConfig(
                    viewModel = viewModel,
                    automation = automation,
                    participants = participants
                )
                6 -> WizardStep6PreviewValidation(
                    automation = automation,
                    participants = participants,
                    gmailConnected = !gmailAccessToken.isNullOrBlank(),
                    isDemoMode = userProfile?.demoModeEnabled == true || automation.projectName.startsWith("[DEMO]"),
                    onStartAutomation = {
                        currentStep = 7
                        viewModel.startAutomationEngine(context, automation, participants, retryFailedOnly = false)
                    }
                )
                7 -> WizardStep7Processing(
                    automation = automation,
                    participants = participants,
                    isRunning = isProcessingRunning,
                    isPaused = isProcessingPaused,
                    currentLabel = processingLabel,
                    logs = processingLogs,
                    onPause = { viewModel.pauseProcessing(automation.id) },
                    onResume = { viewModel.resumeProcessing(automation.id) },
                    onCancel = { viewModel.cancelProcessing() },
                    onGoToReport = { currentStep = 8 }
                )
                8 -> WizardStep8CompletionReport(
                    automation = automation,
                    participants = participants,
                    onRetryFailed = {
                        currentStep = 7
                        viewModel.startAutomationEngine(context, automation, participants, retryFailedOnly = true)
                    },
                    onViewCertificates = onNavigateToCertificates,
                    onCreateNew = { showCreateProjectDialog = true },
                    onBackToDashboard = onBackToDashboard
                )
            }
        }

        // Bottom Wizard Controls
        if (currentStep in 1..5) {
            Surface(
                color = colors.deepCharcoal,
                border = BorderStroke(1.dp, colors.subtleBorder)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SecondaryButton(
                        text = if (currentStep == 1) "Dashboard" else "Previous",
                        icon = Icons.AutoMirrored.Outlined.ArrowBack,
                        onClick = {
                            validationBanner = null
                            if (currentStep == 1) onBackToDashboard()
                            else {
                                currentStep -= 1
                                viewModel.updateAutomationFields(automation.id, mapOf("currentStep" to currentStep))
                            }
                        },
                        testTag = "wizard_prev_button"
                    )
                    PrimaryButton(
                        text = "Continue",
                        icon = Icons.AutoMirrored.Outlined.ArrowForward,
                        onClick = {
                            val err = validateStep(currentStep, automation, participants)
                            if (err != null) {
                                validationBanner = err
                            } else {
                                validationBanner = null
                                currentStep += 1
                                viewModel.updateAutomationFields(automation.id, mapOf("currentStep" to currentStep))
                            }
                        },
                        testTag = "wizard_next_button"
                    )
                }
            }
        }
    }
}

private fun validateStep(
    step: Int,
    automation: AutomationProject,
    participants: List<ParticipantRecord>
): String? = when (step) {
    1 -> if (automation.senderEmail.isBlank()) "Please enter a valid Sender Email address." else null
    2 -> {
        val active = participants.filter { !it.excluded }
        val unresolved = active.count { it.validationEnum() != ValidationStatus.VALID }
        when {
            participants.isEmpty() -> "Please upload an Excel (.xlsx, .xls) or CSV file with participants."
            active.isEmpty() -> "At least one non-excluded valid participant is required."
            unresolved > 0 -> "$unresolved participant row(s) have validation issues. Edit or exclude them before continuing."
            else -> null
        }
    }
    3 -> if (automation.templateUriOrKey.isBlank() && automation.templateName.isBlank()) {
        "Please select or upload a certificate template."
    } else null
    4 -> if (automation.parsedMappings().isEmpty()) "Add at least one text mapping field." else null
    5 -> if (automation.emailSubject.isBlank() || automation.emailBody.isBlank()) {
        "Email subject and message body cannot be empty."
    } else null
    else -> null
}

@Composable
private fun NewAutomationDialog(
    onDismiss: () -> Unit,
    onCreate: (String, String, String, String) -> Unit
) {
    val colors = LocalAutoCertColors.current
    var projectName by remember { mutableStateOf("") }
    var eventName by remember { mutableStateOf("") }
    var orgName by remember { mutableStateOf("") }
    var eventDate by remember { mutableStateOf("December 18, 2026") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.deepCharcoal,
        title = {
            Text(
                text = "New Automation Project",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = projectName,
                    onValueChange = { projectName = it },
                    label = { Text("Project Name *") },
                    placeholder = { Text("e.g. Convocation 2026") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("new_project_name_input")
                )
                OutlinedTextField(
                    value = eventName,
                    onValueChange = { eventName = it },
                    label = { Text("Event Name") },
                    placeholder = { Text("e.g. Annual Tech Symposium") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = orgName,
                    onValueChange = { orgName = it },
                    label = { Text("Organization Name") },
                    placeholder = { Text("e.g. National University") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = eventDate,
                    onValueChange = { eventDate = it },
                    label = { Text("Event Date") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            PrimaryButton(
                text = "Create Project",
                onClick = {
                    onCreate(
                        projectName.ifBlank { "Certificate Automation" },
                        eventName.ifBlank { projectName.ifBlank { "Annual Event" } },
                        orgName.ifBlank { "AutoCert Organization" },
                        eventDate
                    )
                },
                testTag = "create_project_confirm"
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = colors.mutedGrey)
            }
        }
    )
}
