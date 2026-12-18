package com.example.ui.screens

import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FormatBold
import androidx.compose.material.icons.outlined.FormatItalic
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.LinkOff
import androidx.compose.material.icons.outlined.MailOutline
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.outlined.ZoomIn
import androidx.compose.material.icons.outlined.ZoomOut
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.auth.GmailAuthOutcome
import com.example.auth.extractGmailAccessTokenFromResult
import com.example.auth.requestGmailSendAuthorization
import com.example.data.model.AutomationProject
import com.example.data.model.CertificateTemplate
import com.example.data.model.ParticipantRecord
import com.example.data.model.TemplateSourceType
import com.example.data.model.TextMappingField
import com.example.data.model.UserProfile
import com.example.data.model.ValidationStatus
import com.example.engine.GmailEmailEngine
import com.example.engine.SpreadsheetEngine
import com.example.ui.components.BadgeTone
import com.example.ui.components.CertificateCanvas
import com.example.ui.components.InfoBanner
import com.example.ui.components.PrimaryButton
import com.example.ui.components.SecondaryButton
import com.example.ui.components.StatusBadge
import com.example.ui.theme.LocalAutoCertColors
import com.example.viewmodel.AutoCertViewModel
import kotlinx.coroutines.launch

@Composable
fun WizardStep1SenderSetup(
    viewModel: AutoCertViewModel,
    userProfile: UserProfile?,
    automation: AutomationProject,
    gmailAccessToken: String?
) {
    val colors = LocalAutoCertColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var senderName by remember(automation.id) {
        mutableStateOf(automation.senderName.ifBlank { userProfile?.displayName ?: "" })
    }
    var senderEmail by remember(automation.id) {
        mutableStateOf(automation.senderEmail.ifBlank { userProfile?.email ?: "" })
    }
    var testRecipient by remember(userProfile?.email) {
        mutableStateOf(userProfile?.email ?: "")
    }
    val isConnected = !gmailAccessToken.isNullOrBlank()

    val gmailConsentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val token = extractGmailAccessTokenFromResult(context, result.data)
            if (!token.isNullOrBlank()) {
                viewModel.setGmailToken(token, senderEmail)
                viewModel.showToast("Gmail API authorized for sending certificates")
            } else {
                viewModel.showToast("Gmail consent completed, but no token returned.", isError = true)
            }
        } else {
            viewModel.showToast("Gmail authorization cancelled.", isError = true)
        }
    }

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
                Text("Sender Configuration", style = MaterialTheme.typography.titleLarge)
                StatusBadge(
                    text = if (isConnected) "Gmail Connected" else "Not Authorized",
                    tone = if (isConnected) BadgeTone.SUCCESS else BadgeTone.WARNING
                )
            }

            OutlinedTextField(
                value = senderName,
                onValueChange = {
                    senderName = it
                    viewModel.updateAutomationFields(automation.id, mapOf("senderName" to it))
                },
                label = { Text("Sender Name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("sender_name_input")
            )
            OutlinedTextField(
                value = senderEmail,
                onValueChange = {
                    senderEmail = it
                    viewModel.updateAutomationFields(automation.id, mapOf("senderEmail" to it))
                },
                label = { Text("Sender Email Address") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("sender_email_input")
            )

            InfoBanner(
                message = "Google account login and Gmail sending authorization are separate OAuth grants. AutoCert uses official Google Identity OAuth (gmail.send) and never collects passwords or OTPs."
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (!isConnected) {
                    PrimaryButton(
                        text = "Connect Gmail",
                        icon = Icons.Outlined.Link,
                        onClick = {
                            scope.launch {
                                when (val out = requestGmailSendAuthorization(context)) {
                                    is GmailAuthOutcome.Authorized -> {
                                        viewModel.setGmailToken(out.accessToken, senderEmail)
                                        viewModel.showToast("Gmail API connected")
                                    }
                                    is GmailAuthOutcome.NeedsConsent -> {
                                        gmailConsentLauncher.launch(
                                            IntentSenderRequest.Builder(out.pendingIntent).build()
                                        )
                                    }
                                    is GmailAuthOutcome.Failed -> {
                                        viewModel.showToast(out.message, isError = true)
                                    }
                                }
                            }
                        },
                        modifier = Modifier.weight(1f),
                        testTag = "connect_gmail_button"
                    )
                } else {
                    SecondaryButton(
                        text = "Reconnect",
                        icon = Icons.Outlined.Refresh,
                        onClick = {
                            scope.launch {
                                when (val out = requestGmailSendAuthorization(context)) {
                                    is GmailAuthOutcome.Authorized -> {
                                        viewModel.setGmailToken(out.accessToken, senderEmail)
                                        viewModel.showToast("Gmail token refreshed")
                                    }
                                    is GmailAuthOutcome.NeedsConsent -> {
                                        gmailConsentLauncher.launch(
                                            IntentSenderRequest.Builder(out.pendingIntent).build()
                                        )
                                    }
                                    is GmailAuthOutcome.Failed -> viewModel.showToast(out.message, isError = true)
                                }
                            }
                        },
                        modifier = Modifier.weight(1f)
                    )
                    SecondaryButton(
                        text = "Disconnect",
                        icon = Icons.Outlined.LinkOff,
                        destructive = true,
                        onClick = {
                            viewModel.setGmailToken(null)
                            viewModel.showToast("Gmail disconnected")
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = testRecipient,
                    onValueChange = { testRecipient = it },
                    label = { Text("Test Recipient Email") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                SecondaryButton(
                    text = "Send Test",
                    icon = Icons.Outlined.MailOutline,
                    onClick = {
                        if (testRecipient.isNotBlank()) {
                            viewModel.sendTestEmail(context, automation, testRecipient)
                        }
                    },
                    testTag = "send_test_email_step1"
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
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.Security, contentDescription = null, tint = colors.auroraGreen)
                Spacer(Modifier.width(8.dp))
                Text("Sender Security Checklist", style = MaterialTheme.typography.titleMedium)
            }
            ChecklistItem("OAuth email authorization completed", isConnected)
            ChecklistItem("Gmail send scope granted (gmail.send)", isConnected)
            ChecklistItem("Sender email verified", senderEmail.contains("@"))
            ChecklistItem("Two-step verification recommended on Google account", true)
        }
    }
}

@Composable
fun ChecklistItem(label: String, checked: Boolean) {
    val colors = LocalAutoCertColors.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            imageVector = Icons.Outlined.CheckCircle,
            contentDescription = null,
            tint = if (checked) colors.auroraGreen else colors.mutedGrey.copy(alpha = 0.45f),
            modifier = Modifier.size(18.dp)
        )
        Spacer(Modifier.width(10.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = if (checked) MaterialTheme.colorScheme.onSurface else colors.mutedGrey
        )
    }
}

@Composable
fun WizardStep2ExcelUpload(
    viewModel: AutoCertViewModel,
    automation: AutomationProject,
    participants: List<ParticipantRecord>
) {
    val colors = LocalAutoCertColors.current
    val context = LocalContext.current
    val lastParsed by viewModel.lastSpreadsheet.collectAsState()

    var editingRow by remember { mutableStateOf<ParticipantRecord?>(null) }

    val excelPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.importSpreadsheet(context, automation.id, uri)
        }
    }

    val validCount = participants.count { !it.excluded && it.validationEnum() == ValidationStatus.VALID }
    val invalidCount = participants.count {
        !it.excluded && (it.validationEnum() == ValidationStatus.MISSING_NAME || it.validationEnum() == ValidationStatus.INVALID_EMAIL)
    }
    val dupCount = participants.count { !it.excluded && it.validationEnum() == ValidationStatus.DUPLICATE }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = colors.deepCharcoal),
        border = BorderStroke(1.dp, colors.subtleBorder)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Upload Participant Spreadsheet", style = MaterialTheme.typography.titleLarge)
            Text(
                text = "Supports .xlsx, .xls, and .csv with Participant Name, Email Address, and Certificate Type columns.",
                style = MaterialTheme.typography.bodySmall,
                color = colors.mutedGrey
            )

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        excelPicker.launch(
                            arrayOf(
                                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                                "application/vnd.ms-excel",
                                "text/csv",
                                "text/comma-separated-values",
                                "*/*"
                            )
                        )
                    }
                    .testTag("excel_upload_area"),
                shape = MaterialTheme.shapes.medium,
                color = colors.elevatedCharcoal,
                border = BorderStroke(1.dp, colors.auroraGreen.copy(alpha = 0.5f))
            ) {
                Column(
                    modifier = Modifier.padding(22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = Icons.Outlined.CloudUpload,
                        contentDescription = "Upload spreadsheet",
                        tint = colors.auroraGreen,
                        modifier = Modifier.size(34.dp)
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = if (automation.excelFileName.isBlank()) "Tap to Browse Excel / CSV File"
                        else "Uploaded: ${automation.excelFileName} (${automation.excelFileSizeBytes / 1024} KB)",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = "Required: Participant Name, Email Address",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.mutedGrey
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SecondaryButton(
                    text = "Sample Excel",
                    icon = Icons.Outlined.Download,
                    onClick = {
                        val file = SpreadsheetEngine.createSampleExcelFile(context)
                        GmailEmailEngine.shareOrOpenFile(
                            context,
                            file,
                            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                            "Sample Participant Excel"
                        )
                    },
                    modifier = Modifier.weight(1f),
                    testTag = "download_sample_excel"
                )
                PrimaryButton(
                    text = "Browse Files",
                    icon = Icons.Outlined.CloudUpload,
                    onClick = {
                        excelPicker.launch(arrayOf("*/*"))
                    },
                    modifier = Modifier.weight(1f),
                    testTag = "browse_excel_button"
                )
            }

            lastParsed?.let { parsed ->
                ColumnMappingRow(
                    headers = parsed.headers,
                    nameIdx = parsed.nameColIndex,
                    emailIdx = parsed.emailColIndex,
                    typeIdx = parsed.certTypeColIndex,
                    onRemap = { n, e, t -> viewModel.remapSpreadsheetColumns(automation.id, n, e, t) }
                )
            }
        }
    }

    if (participants.isNotEmpty()) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.cardColors(containerColor = colors.deepCharcoal),
            border = BorderStroke(1.dp, colors.subtleBorder)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Data Validation Summary", style = MaterialTheme.typography.titleMedium)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    StatusBadge("Total: ${participants.size}", BadgeTone.NEUTRAL)
                    StatusBadge("Valid: $validCount", BadgeTone.SUCCESS)
                    StatusBadge("Invalid: $invalidCount", if (invalidCount > 0) BadgeTone.DANGER else BadgeTone.NEUTRAL)
                    StatusBadge("Dup: $dupCount", if (dupCount > 0) BadgeTone.WARNING else BadgeTone.NEUTRAL)
                }

                participants.forEach { row ->
                    val tone = when {
                        row.excluded -> BadgeTone.NEUTRAL
                        row.validationEnum() == ValidationStatus.VALID -> BadgeTone.SUCCESS
                        row.validationEnum() == ValidationStatus.DUPLICATE -> BadgeTone.WARNING
                        else -> BadgeTone.DANGER
                    }
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = colors.elevatedCharcoal,
                        border = BorderStroke(1.dp, colors.subtleBorder)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = row.name.ifBlank { "(Missing Name)" },
                                    style = MaterialTheme.typography.titleSmall,
                                    color = if (row.excluded) colors.mutedGrey else MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "${row.email.ifBlank { "(No Email)" }} • ${row.certificateType}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.mutedGrey
                                )
                            }
                            StatusBadge(
                                text = if (row.excluded) "EXCLUDED" else row.validationStatus,
                                tone = tone
                            )
                            IconButton(onClick = { editingRow = row }) {
                                Icon(Icons.Outlined.Edit, contentDescription = "Edit row", tint = colors.auroraGreen)
                            }
                            IconButton(onClick = { viewModel.toggleExcludeParticipant(automation.id, row) }) {
                                Icon(
                                    Icons.Outlined.VisibilityOff,
                                    contentDescription = "Exclude row",
                                    tint = if (row.excluded) colors.auroraGreen else colors.christmasRed
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    editingRow?.let { row ->
        var editName by remember(row.id) { mutableStateOf(row.name) }
        var editEmail by remember(row.id) { mutableStateOf(row.email) }
        var editType by remember(row.id) { mutableStateOf(row.certificateType) }
        AlertDialog(
            onDismissRequest = { editingRow = null },
            containerColor = colors.deepCharcoal,
            title = { Text("Edit Participant Row") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = editName, onValueChange = { editName = it }, label = { Text("Participant Name") })
                    OutlinedTextField(value = editEmail, onValueChange = { editEmail = it }, label = { Text("Email Address") })
                    OutlinedTextField(value = editType, onValueChange = { editType = it }, label = { Text("Certificate Type") })
                }
            },
            confirmButton = {
                PrimaryButton(
                    text = "Save Row",
                    onClick = {
                        viewModel.editParticipantRow(automation.id, row, editName, editEmail, editType)
                        editingRow = null
                    }
                )
            },
            dismissButton = {
                TextButton(onClick = { editingRow = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun ColumnMappingRow(
    headers: List<String>,
    nameIdx: Int,
    emailIdx: Int,
    typeIdx: Int,
    onRemap: (Int, Int, Int) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Column Mapping", style = MaterialTheme.typography.titleSmall)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ColumnPickerChip("Name", headers, nameIdx, Modifier.weight(1f)) { onRemap(it, emailIdx, typeIdx) }
            ColumnPickerChip("Email", headers, emailIdx, Modifier.weight(1f)) { onRemap(nameIdx, it, typeIdx) }
            ColumnPickerChip("Type", headers, typeIdx, Modifier.weight(1f)) { onRemap(nameIdx, emailIdx, it) }
        }
    }
}

@Composable
private fun ColumnPickerChip(
    label: String,
    headers: List<String>,
    selectedIdx: Int,
    modifier: Modifier,
    onSelect: (Int) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val selectedName = headers.getOrNull(selectedIdx) ?: "None"
    Box(modifier = modifier) {
        SecondaryButton(
            text = "$label: $selectedName",
            onClick = { expanded = true },
            modifier = Modifier.fillMaxWidth()
        )
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            headers.forEachIndexed { idx, colName ->
                DropdownMenuItem(
                    text = { Text(colName) },
                    onClick = {
                        expanded = false
                        onSelect(idx)
                    }
                )
            }
        }
    }
}

@Composable
fun WizardStep3CertificateUpload(
    viewModel: AutoCertViewModel,
    automation: AutomationProject,
    templates: List<CertificateTemplate>
) {
    val colors = LocalAutoCertColors.current
    val context = LocalContext.current
    var zoomScale by remember { mutableFloatStateOf(1f) }

    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.saveCustomUploadedTemplate(
                context = context,
                automationId = automation.id,
                uri = uri,
                name = "Uploaded Image Template",
                category = "Custom",
                isPdf = false
            )
        }
    }

    val pdfPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.saveCustomUploadedTemplate(
                context = context,
                automationId = automation.id,
                uri = uri,
                name = "Uploaded PDF Template",
                category = "Custom",
                isPdf = true
            )
        }
    }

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
                Column {
                    Text("Certificate Template", style = MaterialTheme.typography.titleLarge)
                    Text(
                        text = "Active: ${automation.templateName} • Landscape 842 × 595 pt",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.auroraGreen
                    )
                }
                Row {
                    IconButton(onClick = { zoomScale = (zoomScale - 0.15f).coerceAtLeast(0.75f) }) {
                        Icon(Icons.Outlined.ZoomOut, contentDescription = "Zoom out")
                    }
                    IconButton(onClick = { zoomScale = (zoomScale + 0.15f).coerceAtMost(1.4f) }) {
                        Icon(Icons.Outlined.ZoomIn, contentDescription = "Zoom in")
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer(scaleX = zoomScale, scaleY = zoomScale)
            ) {
                CertificateCanvas(
                    automation = automation,
                    participant = null,
                    mappings = automation.parsedMappings(),
                    interactive = false
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                PrimaryButton(
                    text = "Upload PNG/JPG",
                    icon = Icons.Outlined.CloudUpload,
                    onClick = {
                        imagePicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    modifier = Modifier.weight(1f),
                    testTag = "upload_image_template_button"
                )
                SecondaryButton(
                    text = "Upload PDF",
                    icon = Icons.Outlined.PictureAsPdf,
                    onClick = {
                        pdfPicker.launch(arrayOf("application/pdf"))
                    },
                    modifier = Modifier.weight(1f),
                    testTag = "upload_pdf_template_button"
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
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Built-In & Saved Template Library", style = MaterialTheme.typography.titleMedium)

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                BuiltInTemplateCard(
                    title = "Participation",
                    resId = R.drawable.img_tpl_participation,
                    selected = automation.templateUriOrKey == "participation"
                ) {
                    viewModel.updateAutomationFields(
                        automation.id,
                        mapOf(
                            "templateId" to "builtin_participation",
                            "templateName" to "Participation Certificate",
                            "templateSourceType" to TemplateSourceType.BUILTIN.name,
                            "templateUriOrKey" to "participation"
                        )
                    )
                }
                BuiltInTemplateCard(
                    title = "Winner",
                    resId = R.drawable.img_tpl_winner,
                    selected = automation.templateUriOrKey == "winner"
                ) {
                    viewModel.updateAutomationFields(
                        automation.id,
                        mapOf(
                            "templateId" to "builtin_winner",
                            "templateName" to "Winner Certificate",
                            "templateSourceType" to TemplateSourceType.BUILTIN.name,
                            "templateUriOrKey" to "winner"
                        )
                    )
                }
                BuiltInTemplateCard(
                    title = "Appreciation",
                    resId = R.drawable.img_tpl_appreciation,
                    selected = automation.templateUriOrKey == "appreciation"
                ) {
                    viewModel.updateAutomationFields(
                        automation.id,
                        mapOf(
                            "templateId" to "builtin_appreciation",
                            "templateName" to "Appreciation Certificate",
                            "templateSourceType" to TemplateSourceType.BUILTIN.name,
                            "templateUriOrKey" to "appreciation"
                        )
                    )
                }
            }

            templates.filter { it.sourceEnum() != TemplateSourceType.BUILTIN }.forEach { tpl ->
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { viewModel.selectTemplateForAutomation(automation.id, tpl) },
                    shape = RoundedCornerShape(10.dp),
                    color = colors.elevatedCharcoal,
                    border = BorderStroke(
                        1.dp,
                        if (automation.templateId == tpl.id) colors.auroraGreen else colors.subtleBorder
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(tpl.name, style = MaterialTheme.typography.titleSmall)
                            Text("${tpl.category} • ${tpl.sourceType}", style = MaterialTheme.typography.bodySmall, color = colors.mutedGrey)
                        }
                        Text("Use Template", color = colors.auroraGreen, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
    }
}

@Composable
private fun BuiltInTemplateCard(
    title: String,
    resId: Int,
    selected: Boolean,
    onClick: () -> Unit
) {
    val colors = LocalAutoCertColors.current
    Surface(
        modifier = Modifier
            .width(164.dp)
            .clickable { onClick() },
        shape = MaterialTheme.shapes.medium,
        color = colors.elevatedCharcoal,
        border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) colors.auroraGreen else colors.subtleBorder)
    ) {
        Column(modifier = Modifier.padding(8.dp)) {
            Image(
                painter = painterResource(resId),
                contentDescription = "$title template",
                modifier = Modifier
                    .fillMaxWidth()
                    .height(92.dp)
                    .clip(RoundedCornerShape(8.dp)),
                contentScale = ContentScale.Crop
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                color = if (selected) colors.brightAuroraGreen else MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
fun WizardStep4TextMapping(
    viewModel: AutoCertViewModel,
    automation: AutomationProject,
    participants: List<ParticipantRecord>
) {
    val colors = LocalAutoCertColors.current
    var mappings by remember(automation.id, automation.mappings) {
        mutableStateOf(automation.parsedMappings())
    }
    var selectedFieldId by remember(automation.id) {
        mutableStateOf(mappings.firstOrNull()?.id ?: "")
    }
    val validParticipants = participants.filter { !it.excluded }
    var selectedParticipantIdx by remember { mutableStateOf(0) }
    var participantMenuOpen by remember { mutableStateOf(false) }

    val previewParticipant = validParticipants.getOrNull(selectedParticipantIdx)
        ?: ParticipantRecord(name = "Rahul Sharma", email = "rahul@example.com", certificateType = "Participation")

    fun persistMappings(updated: List<TextMappingField>) {
        mappings = updated
        viewModel.updateAutomationFields(
            automation.id,
            mapOf("mappings" to updated.map { it.toMap() })
        )
    }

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
                Text("Visual Certificate Editor", style = MaterialTheme.typography.titleLarge)
                Box {
                    SecondaryButton(
                        text = previewParticipant.name.ifBlank { "Sample" },
                        onClick = { participantMenuOpen = true }
                    )
                    DropdownMenu(
                        expanded = participantMenuOpen,
                        onDismissRequest = { participantMenuOpen = false }
                    ) {
                        validParticipants.forEachIndexed { idx, p ->
                            DropdownMenuItem(
                                text = { Text("${p.name} (${p.certificateType})") },
                                onClick = {
                                    selectedParticipantIdx = idx
                                    participantMenuOpen = false
                                }
                            )
                        }
                    }
                }
            }

            Text(
                text = "Tap any field on the certificate and drag to reposition it.",
                style = MaterialTheme.typography.bodySmall,
                color = colors.mutedGrey
            )

            CertificateCanvas(
                automation = automation,
                participant = previewParticipant,
                mappings = mappings,
                selectedMappingId = selectedFieldId,
                interactive = true,
                onSelectMapping = { selectedFieldId = it },
                onDragMapping = { id, newX, newY ->
                    val updated = mappings.map {
                        if (it.id == id) it.copy(xPercent = newX, yPercent = newY) else it
                    }
                    persistMappings(updated)
                }
            )

            // Dynamic Variable Inserter Chips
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
                    "{{EVENT_DATE}}",
                    "{{CERTIFICATE_TYPE}}"
                ).forEach { variable ->
                    FilterChip(
                        selected = false,
                        onClick = {
                            val newField = TextMappingField(
                                id = "m_${System.currentTimeMillis()}",
                                label = variable.removeSurrounding("{{", "}}"),
                                placeholder = variable,
                                xPercent = 0.5,
                                yPercent = 0.55,
                                fontFamily = "Inter",
                                fontSizeSp = 18,
                                colorHex = "#111315",
                                bold = true
                            )
                            val updated = mappings + newField
                            selectedFieldId = newField.id
                            persistMappings(updated)
                        },
                        label = { Text(variable) },
                        leadingIcon = { Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp)) }
                    )
                }
            }
        }
    }

    val selectedField = mappings.firstOrNull { it.id == selectedFieldId } ?: mappings.firstOrNull()
    if (selectedField != null) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.cardColors(containerColor = colors.deepCharcoal),
            border = BorderStroke(1.dp, colors.subtleBorder)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Selected Layer: ${selectedField.label}", style = MaterialTheme.typography.titleMedium)
                    if (mappings.size > 1) {
                        TextButton(onClick = {
                            val updated = mappings.filterNot { it.id == selectedField.id }
                            selectedFieldId = updated.firstOrNull()?.id ?: ""
                            persistMappings(updated)
                        }) {
                            Text("Remove", color = colors.christmasRed)
                        }
                    }
                }

                OutlinedTextField(
                    value = selectedField.placeholder,
                    onValueChange = { text ->
                        persistMappings(mappings.map {
                            if (it.id == selectedField.id) it.copy(placeholder = text) else it
                        })
                    },
                    label = { Text("Text & Placeholders") },
                    modifier = Modifier.fillMaxWidth()
                )

                Text("Font Size: ${selectedField.fontSizeSp} pt", style = MaterialTheme.typography.labelMedium)
                Slider(
                    value = selectedField.fontSizeSp.toFloat(),
                    onValueChange = { newVal ->
                        persistMappings(mappings.map {
                            if (it.id == selectedField.id) it.copy(fontSizeSp = newVal.toInt()) else it
                        })
                    },
                    valueRange = 10f..48f
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    listOf("Poppins", "Inter", "Serif").forEach { font ->
                        FilterChip(
                            selected = selectedField.fontFamily.equals(font, ignoreCase = true),
                            onClick = {
                                persistMappings(mappings.map {
                                    if (it.id == selectedField.id) it.copy(fontFamily = font) else it
                                })
                            },
                            label = { Text(font) }
                        )
                    }
                    IconButton(onClick = {
                        persistMappings(mappings.map {
                            if (it.id == selectedField.id) it.copy(bold = !it.bold) else it
                        })
                    }) {
                        Icon(
                            Icons.Outlined.FormatBold,
                            contentDescription = "Bold",
                            tint = if (selectedField.bold) colors.auroraGreen else colors.mutedGrey
                        )
                    }
                    IconButton(onClick = {
                        persistMappings(mappings.map {
                            if (it.id == selectedField.id) it.copy(italic = !it.italic) else it
                        })
                    }) {
                        Icon(
                            Icons.Outlined.FormatItalic,
                            contentDescription = "Italic",
                            tint = if (selectedField.italic) colors.auroraGreen else colors.mutedGrey
                        )
                    }
                }

                // Color swatches
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Color:", style = MaterialTheme.typography.labelMedium, color = colors.mutedGrey)
                    listOf("#111315", "#00A36C", "#A80F2D", "#1E3A8A", "#FFFFFF").forEach { hex ->
                        val swatchColor = Color(android.graphics.Color.parseColor(hex))
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(swatchColor)
                                .border(
                                    width = if (selectedField.colorHex.equals(hex, ignoreCase = true)) 2.5.dp else 1.dp,
                                    color = if (selectedField.colorHex.equals(hex, ignoreCase = true)) colors.auroraGreen else colors.subtleBorder,
                                    shape = CircleShape
                                )
                                .clickable {
                                    persistMappings(mappings.map {
                                        if (it.id == selectedField.id) it.copy(colorHex = hex) else it
                                    })
                                }
                        )
                    }
                }
            }
        }
    }
}
