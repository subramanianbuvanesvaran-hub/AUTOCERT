package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.Cancel
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.FormatBold
import androidx.compose.material.icons.outlined.FormatItalic
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.MailOutline
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.WorkspacePremium
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.AutomationProject
import com.example.data.model.CertGenStatus
import com.example.data.model.EmailDeliveryStatus
import com.example.data.model.ParticipantRecord
import com.example.data.model.ValidationStatus
import com.example.engine.CertificatePdfEngine
import com.example.engine.GmailEmailEngine
import com.example.engine.SpreadsheetEngine
import com.example.ui.components.BadgeTone
import com.example.ui.components.CertificateCanvas
import com.example.ui.components.ConfirmationModal
import com.example.ui.components.InfoBanner
import com.example.ui.components.PrimaryButton
import com.example.ui.components.SecondaryButton
import com.example.ui.components.StatusBadge
import com.example.ui.theme.LocalAutoCertColors
import com.example.viewmodel.AutoCertViewModel

@Composable
fun WizardStep5EmailConfig(
    viewModel: AutoCertViewModel,
    automation: AutomationProject,
    participants: List<ParticipantRecord>
) {
    val colors = LocalAutoCertColors.current
    val context = LocalContext.current

    var subject by remember(automation.id) { mutableStateOf(automation.emailSubject) }
    var body by remember(automation.id) { mutableStateOf(automation.emailBody) }
    var attachmentPattern by remember(automation.id) { mutableStateOf(automation.attachmentPattern) }
    var testEmail by remember(automation.senderEmail) { mutableStateOf(automation.senderEmail) }

    val sampleParticipant = participants.firstOrNull { !it.excluded }
        ?: ParticipantRecord(name = "Rahul Sharma", email = "rahul@example.com", certificateType = "Participation")

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = colors.deepCharcoal),
        border = BorderStroke(1.dp, colors.subtleBorder)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Email Message Configuration", style = MaterialTheme.typography.titleLarge)

            OutlinedTextField(
                value = subject,
                onValueChange = {
                    subject = it
                    viewModel.updateAutomationFields(automation.id, mapOf("emailSubject" to it))
                },
                label = { Text("Email Subject") },
                modifier = Modifier.fillMaxWidth().testTag("email_subject_input")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = {
                    body += " **Highlight** "
                    viewModel.updateAutomationFields(automation.id, mapOf("emailBody" to body))
                }) { Icon(Icons.Outlined.FormatBold, contentDescription = "Insert bold") }
                IconButton(onClick = {
                    body += " _Note_ "
                    viewModel.updateAutomationFields(automation.id, mapOf("emailBody" to body))
                }) { Icon(Icons.Outlined.FormatItalic, contentDescription = "Insert italic") }
                IconButton(onClick = {
                    body += " https://autocert.app "
                    viewModel.updateAutomationFields(automation.id, mapOf("emailBody" to body))
                }) { Icon(Icons.Outlined.Link, contentDescription = "Insert link") }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    "{{PARTICIPANT_NAME}}",
                    "{{EVENT_NAME}}",
                    "{{ORGANIZATION_NAME}}",
                    "{{CERTIFICATE_TYPE}}",
                    "{{EVENT_DATE}}"
                ).forEach { token ->
                    FilterChip(
                        selected = false,
                        onClick = {
                            body += " $token"
                            viewModel.updateAutomationFields(automation.id, mapOf("emailBody" to body))
                        },
                        label = { Text(token) }
                    )
                }
            }

            OutlinedTextField(
                value = body,
                onValueChange = {
                    body = it
                    viewModel.updateAutomationFields(automation.id, mapOf("emailBody" to it))
                },
                label = { Text("Email Body") },
                minLines = 6,
                modifier = Modifier.fillMaxWidth().testTag("email_body_input")
            )

            OutlinedTextField(
                value = attachmentPattern,
                onValueChange = {
                    attachmentPattern = it
                    viewModel.updateAutomationFields(automation.id, mapOf("attachmentPattern" to it))
                },
                label = { Text("Attachment Name Pattern") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = testEmail,
                    onValueChange = { testEmail = it },
                    label = { Text("Send Test Email To") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                SecondaryButton(
                    text = "Test Email",
                    icon = Icons.Outlined.MailOutline,
                    onClick = {
                        if (testEmail.isNotBlank()) {
                            viewModel.sendTestEmail(context, automation.copy(emailSubject = subject, emailBody = body), testEmail)
                        }
                    }
                )
            }
        }
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = colors.deepCharcoal),
        border = BorderStroke(1.dp, colors.subtleBorder)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Live Email Preview", style = MaterialTheme.typography.titleMedium, color = colors.auroraGreen)
            Text(
                text = "Subject: ${CertificatePdfEngine.resolveVariables(subject, automation, sampleParticipant)}",
                style = MaterialTheme.typography.titleSmall
            )
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = colors.elevatedCharcoal,
                border = BorderStroke(1.dp, colors.subtleBorder)
            ) {
                Text(
                    text = CertificatePdfEngine.resolveVariables(body, automation, sampleParticipant),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }
    }
}

@Composable
fun WizardStep6PreviewValidation(
    automation: AutomationProject,
    participants: List<ParticipantRecord>,
    gmailConnected: Boolean,
    isDemoMode: Boolean,
    onStartAutomation: () -> Unit
) {
    val colors = LocalAutoCertColors.current
    var showConfirmBulkModal by remember { mutableStateOf(false) }

    val validRecipients = participants.filter {
        !it.excluded && it.validationEnum() == ValidationStatus.VALID
    }
    val sample = validRecipients.firstOrNull()

    val canLaunch = validRecipients.isNotEmpty() &&
        automation.emailSubject.isNotBlank() &&
        automation.emailBody.isNotBlank()

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = colors.deepCharcoal),
        border = BorderStroke(1.dp, colors.subtleBorder)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Final Validation Checklist", style = MaterialTheme.typography.titleLarge)
            ChecklistItem("Sender email configured (${automation.senderEmail})", automation.senderEmail.contains("@"))
            ChecklistItem(
                if (gmailConnected) "Gmail API OAuth authorized"
                else if (isDemoMode) "Demo Mode active (PDF generation + queued demo log)"
                else "Gmail API authorization pending (connect in Step 1 for live send)",
                gmailConnected || isDemoMode
            )
            ChecklistItem("Excel uploaded (${automation.excelFileName})", automation.excelFileName.isNotBlank())
            ChecklistItem("Participant records validated (${validRecipients.size} eligible)", validRecipients.isNotEmpty())
            ChecklistItem("Certificate template selected (${automation.templateName})", automation.templateName.isNotBlank())
            ChecklistItem("Text mapping configured (${automation.parsedMappings().size} layers)", automation.parsedMappings().isNotEmpty())
            ChecklistItem("Email message configured", automation.emailSubject.isNotBlank() && automation.emailBody.isNotBlank())
        }
    }

    if (sample != null) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.cardColors(containerColor = colors.deepCharcoal),
            border = BorderStroke(1.dp, colors.subtleBorder)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Sample Personalized Certificate (${sample.name})", style = MaterialTheme.typography.titleMedium)
                CertificateCanvas(
                    automation = automation,
                    participant = sample,
                    mappings = automation.parsedMappings(),
                    interactive = false
                )
            }
        }
    }

    if (!gmailConnected && !isDemoMode) {
        InfoBanner(
            message = "Gmail API is not authorized yet. Connecting Gmail in Step 1 enables live email dispatch; otherwise emails will fail with an authorization notice while PDFs are still generated."
        )
    }

    PrimaryButton(
        text = "Generate & Send Certificates (${validRecipients.size})",
        icon = Icons.AutoMirrored.Outlined.Send,
        enabled = canLaunch,
        onClick = { showConfirmBulkModal = true },
        modifier = Modifier.fillMaxWidth(),
        testTag = "confirm_bulk_send_button"
    )

    if (showConfirmBulkModal) {
        ConfirmationModal(
            title = "Confirm Bulk Certificate Automation",
            message = "AutoCert will generate ${validRecipients.size} personalized PDF certificates and process email delivery for '${automation.projectName}'. Continue?",
            confirmLabel = "Start Automation",
            onConfirm = {
                showConfirmBulkModal = false
                onStartAutomation()
            },
            onDismiss = { showConfirmBulkModal = false }
        )
    }
}

@Composable
fun WizardStep7Processing(
    automation: AutomationProject,
    participants: List<ParticipantRecord>,
    isRunning: Boolean,
    isPaused: Boolean,
    currentLabel: String,
    logs: List<String>,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onCancel: () -> Unit,
    onGoToReport: () -> Unit
) {
    val colors = LocalAutoCertColors.current
    var showLogs by remember { mutableStateOf(true) }

    val eligibleTotal = participants.count { !it.excluded && it.validationEnum() == ValidationStatus.VALID }.coerceAtLeast(1)
    val doneCount = (automation.emailsSent + automation.emailsFailed).toInt()
    val progress = (doneCount.toFloat() / eligibleTotal.toFloat()).coerceIn(0f, 1f)

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = colors.deepCharcoal),
        border = BorderStroke(1.dp, colors.subtleBorder)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Automation Processing Engine", style = MaterialTheme.typography.titleLarge)
                StatusBadge(
                    text = if (isPaused) "PAUSED" else if (isRunning) "RUNNING" else automation.status,
                    tone = if (isPaused) BadgeTone.WARNING else if (isRunning) BadgeTone.INFO else BadgeTone.SUCCESS
                )
            }

            Text(currentLabel, style = MaterialTheme.typography.bodyMedium, color = colors.auroraGreen)

            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(10.dp)
                    .clip(RoundedCornerShape(5.dp)),
                color = colors.auroraGreen,
                trackColor = colors.elevatedCharcoal
            )
            Text(
                text = "${(progress * 100).toInt()}% complete",
                style = MaterialTheme.typography.labelMedium,
                color = colors.mutedGrey
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                StatusBadge("Total: $eligibleTotal", BadgeTone.NEUTRAL)
                StatusBadge("PDFs: ${automation.certsGenerated}", BadgeTone.INFO)
                StatusBadge("Sent: ${automation.emailsSent}", BadgeTone.SUCCESS)
                StatusBadge("Failed: ${automation.emailsFailed}", if (automation.emailsFailed > 0) BadgeTone.DANGER else BadgeTone.NEUTRAL)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (isRunning) {
                    if (isPaused) {
                        PrimaryButton(
                            text = "Resume",
                            icon = Icons.Outlined.PlayArrow,
                            onClick = onResume,
                            modifier = Modifier.weight(1f)
                        )
                    } else {
                        SecondaryButton(
                            text = "Pause",
                            icon = Icons.Outlined.Pause,
                            onClick = onPause,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    SecondaryButton(
                        text = "Cancel",
                        icon = Icons.Outlined.Cancel,
                        destructive = true,
                        onClick = onCancel,
                        modifier = Modifier.weight(1f)
                    )
                } else {
                    PrimaryButton(
                        text = "View Completion Report",
                        onClick = onGoToReport,
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "view_completion_report_button"
                    )
                }
            }
        }
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = colors.deepCharcoal),
        border = BorderStroke(1.dp, colors.subtleBorder)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Execution Logs", style = MaterialTheme.typography.titleMedium)
                SecondaryButton(
                    text = if (showLogs) "Hide Logs" else "View Logs",
                    onClick = { showLogs = !showLogs }
                )
            }
            if (showLogs) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(colors.charcoalBlack)
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (logs.isEmpty()) {
                        Text("Waiting for logs...", style = MaterialTheme.typography.bodySmall, color = colors.mutedGrey)
                    } else {
                        logs.takeLast(25).forEach { line ->
                            Text(line, style = MaterialTheme.typography.bodySmall, color = colors.mutedGrey)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun WizardStep8CompletionReport(
    automation: AutomationProject,
    participants: List<ParticipantRecord>,
    onRetryFailed: () -> Unit,
    onViewCertificates: () -> Unit,
    onCreateNew: () -> Unit,
    onBackToDashboard: () -> Unit
) {
    val colors = LocalAutoCertColors.current
    val context = LocalContext.current
    val activeRows = participants.filter { !it.excluded }
    val failedRows = activeRows.filter { it.emailStatusEnum() == EmailDeliveryStatus.FAILED }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = colors.deepCharcoal),
        border = BorderStroke(1.dp, colors.subtleBorder)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Completion Report", style = MaterialTheme.typography.headlineMedium, color = colors.brightAuroraGreen)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                StatusBadge("Total: ${activeRows.size}", BadgeTone.NEUTRAL)
                StatusBadge("PDFs: ${automation.certsGenerated}", BadgeTone.INFO)
                StatusBadge("Sent: ${automation.emailsSent}", BadgeTone.SUCCESS)
                StatusBadge("Failed: ${failedRows.size}", if (failedRows.isNotEmpty()) BadgeTone.DANGER else BadgeTone.NEUTRAL)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                PrimaryButton(
                    text = "Download ZIP",
                    icon = Icons.Outlined.Archive,
                    onClick = {
                        val paths = activeRows.mapNotNull { it.certLocalPath.takeIf { p -> p.isNotBlank() } }
                        CertificatePdfEngine.createCertificatesZip(context, automation.projectName, paths)
                            .onSuccess { zip ->
                                GmailEmailEngine.shareOrOpenFile(context, zip, "application/zip", "Certificates ZIP")
                            }
                    },
                    modifier = Modifier.weight(1f),
                    testTag = "download_zip_button"
                )
                SecondaryButton(
                    text = "Excel Report",
                    icon = Icons.Outlined.Download,
                    onClick = {
                        val reportFile = SpreadsheetEngine.createExcelReportFile(context, automation.projectName, activeRows)
                        GmailEmailEngine.shareOrOpenFile(
                            context,
                            reportFile,
                            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                            "Completion Report Excel"
                        )
                    },
                    modifier = Modifier.weight(1f),
                    testTag = "download_excel_report_button"
                )
            }

            if (failedRows.isNotEmpty()) {
                SecondaryButton(
                    text = "Retry Failed Emails (${failedRows.size})",
                    icon = Icons.Outlined.Refresh,
                    destructive = true,
                    onClick = onRetryFailed,
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "retry_failed_button"
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SecondaryButton(
                    text = "Certificates",
                    icon = Icons.Outlined.WorkspacePremium,
                    onClick = onViewCertificates,
                    modifier = Modifier.weight(1f)
                )
                SecondaryButton(
                    text = "Dashboard",
                    onClick = onBackToDashboard,
                    modifier = Modifier.weight(1f)
                )
            }
            TextButton(onClick = onCreateNew, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                Text("+ Create New Automation", color = colors.auroraGreen)
            }
        }
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = colors.deepCharcoal),
        border = BorderStroke(1.dp, colors.subtleBorder)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Participant Delivery Breakdown", style = MaterialTheme.typography.titleMedium)
            activeRows.forEach { p ->
                val tone = when (p.emailStatusEnum()) {
                    EmailDeliveryStatus.SENT -> BadgeTone.SUCCESS
                    EmailDeliveryStatus.FAILED -> BadgeTone.DANGER
                    EmailDeliveryStatus.QUEUED -> BadgeTone.INFO
                    EmailDeliveryStatus.PENDING -> BadgeTone.NEUTRAL
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = colors.elevatedCharcoal,
                    border = BorderStroke(1.dp, colors.subtleBorder)
                ) {
                    Column(modifier = Modifier.fillMaxWidth().padding(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(p.name, style = MaterialTheme.typography.titleSmall)
                                Text("${p.email} • ${p.certFileName.ifBlank { "No PDF" }}", style = MaterialTheme.typography.bodySmall, color = colors.mutedGrey)
                            }
                            StatusBadge(p.emailStatus, tone)
                        }
                        if (p.errorDetails.isNotBlank()) {
                            Spacer(Modifier.height(4.dp))
                            Text(p.errorDetails, style = MaterialTheme.typography.bodySmall, color = colors.christmasRed)
                        }
                    }
                }
            }
        }
    }
}
