package com.example.ui.screens

import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.AutomationProject
import com.example.data.model.AutomationStatus
import com.example.data.model.CertificateTemplate
import com.example.data.model.EmailDeliveryStatus
import com.example.data.model.EmailLog
import com.example.data.model.GeneratedCertificate
import com.example.data.model.TemplateSourceType
import com.example.data.model.TextMappingField
import com.example.data.model.UiState
import com.example.engine.CertificatePdfEngine
import com.example.engine.GmailEmailEngine
import com.example.engine.SpreadsheetEngine
import com.example.ui.components.BadgeTone
import com.example.ui.components.ConfirmationModal
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ErrorBanner
import com.example.ui.components.PrimaryButton
import com.example.ui.components.SecondaryButton
import com.example.ui.components.StatusBadge
import com.example.ui.theme.LocalAutoCertColors
import com.example.viewmodel.AutoCertViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun MyAutomationsScreen(
    viewModel: AutoCertViewModel,
    automationsState: UiState<List<AutomationProject>>,
    onOpenAutomation: (AutomationProject) -> Unit,
    onCreateNew: () -> Unit
) {
    val colors = LocalAutoCertColors.current
    val items = (automationsState as? UiState.Success)?.data ?: emptyList()
    var search by remember { mutableStateOf("") }
    var filterStatus by remember { mutableStateOf("ALL") }
    var deleteTarget by remember { mutableStateOf<AutomationProject?>(null) }

    val filtered = remember(items, search, filterStatus) {
        items.filter { p ->
            val matchQuery = search.isBlank() ||
                p.projectName.contains(search, ignoreCase = true) ||
                p.eventName.contains(search, ignoreCase = true)
            val matchStatus = filterStatus == "ALL" || p.status.equals(filterStatus, ignoreCase = true)
            matchQuery && matchStatus
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(colors.charcoalBlack),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("My Automations", style = MaterialTheme.typography.headlineLarge)
                PrimaryButton(
                    text = "New",
                    icon = Icons.Outlined.Add,
                    onClick = onCreateNew,
                    testTag = "my_automations_new_button"
                )
            }
        }

        if (automationsState is UiState.Error) {
            item { ErrorBanner(automationsState.message) }
        }

        item {
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                placeholder = { Text("Search automations...") },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf("ALL", "DRAFT", "COMPLETED", "PAUSED", "ARCHIVED").forEach { st ->
                    FilterChip(
                        selected = filterStatus == st,
                        onClick = { filterStatus = st },
                        label = { Text(st) }
                    )
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Outlined.WorkspacePremium,
                    title = "No automations found",
                    description = "Create a new certificate automation or clear your active filters.",
                    actionLabel = "+ Create New Automation",
                    onAction = onCreateNew
                )
            }
        } else {
            items(filtered, key = { it.id }) { project ->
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
                            Column(modifier = Modifier.weight(1f)) {
                                Text(project.projectName, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(project.eventName.ifBlank { "No event name" }, style = MaterialTheme.typography.bodySmall, color = colors.mutedGrey)
                            }
                            StatusBadge(
                                text = project.status,
                                tone = when (project.statusEnum()) {
                                    AutomationStatus.COMPLETED -> BadgeTone.SUCCESS
                                    AutomationStatus.PAUSED -> BadgeTone.WARNING
                                    AutomationStatus.CANCELLED -> BadgeTone.DANGER
                                    else -> BadgeTone.NEUTRAL
                                }
                            )
                        }
                        Text(
                            text = "Participants: ${project.totalParticipants} • PDFs: ${project.certsGenerated} • Sent: ${project.emailsSent}",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.mutedGrey
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(onClick = { viewModel.duplicateAutomation(project) {} }) {
                                Icon(Icons.Outlined.ContentCopy, contentDescription = "Duplicate", tint = colors.mutedGrey)
                            }
                            IconButton(onClick = {
                                viewModel.updateAutomationFields(project.id, mapOf("status" to AutomationStatus.ARCHIVED.name), silent = false)
                            }) {
                                Icon(Icons.Outlined.Archive, contentDescription = "Archive", tint = colors.mutedGrey)
                            }
                            IconButton(onClick = { deleteTarget = project }) {
                                Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete", tint = colors.christmasRed)
                            }
                            Spacer(Modifier.width(4.dp))
                            PrimaryButton(
                                text = if (project.statusEnum() == AutomationStatus.COMPLETED) "Report" else "Edit",
                                icon = Icons.Outlined.Edit,
                                onClick = { onOpenAutomation(project) }
                            )
                        }
                    }
                }
            }
        }
    }

    deleteTarget?.let { target ->
        ConfirmationModal(
            title = "Delete Automation",
            message = "Permanently remove '${target.projectName}'?",
            confirmLabel = "Delete",
            destructive = true,
            onConfirm = {
                viewModel.deleteAutomation(target.id)
                deleteTarget = null
            },
            onDismiss = { deleteTarget = null }
        )
    }
}

@Composable
fun CertificateTemplatesScreen(
    viewModel: AutoCertViewModel,
    templatesState: UiState<List<CertificateTemplate>>,
    onUseTemplateInNewAutomation: (CertificateTemplate) -> Unit
) {
    val colors = LocalAutoCertColors.current
    val context = LocalContext.current
    val templates = (templatesState as? UiState.Success)?.data ?: emptyList()
    var selectedCategory by remember { mutableStateOf("All") }
    var showCreateTextDialog by remember { mutableStateOf(false) }
    var deleteCandidate by remember { mutableStateOf<CertificateTemplate?>(null) }

    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.saveCustomUploadedTemplate(context, null, uri, "Custom Image Template", "Custom", isPdf = false)
        }
    }

    val pdfPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.saveCustomUploadedTemplate(context, null, uri, "Custom PDF Template", "Custom", isPdf = true)
        }
    }

    val categories = listOf("All", "Participation", "Winner", "Appreciation", "Achievement", "Workshop", "Seminar", "Competition", "Custom")
    val filtered = remember(templates, selectedCategory) {
        if (selectedCategory == "All") templates
        else templates.filter { it.category.equals(selectedCategory, ignoreCase = true) }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(colors.charcoalBlack),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("Certificate Templates", style = MaterialTheme.typography.headlineLarge)
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PrimaryButton(
                    text = "Upload Image",
                    icon = Icons.Outlined.CloudUpload,
                    onClick = {
                        imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    modifier = Modifier.weight(1f)
                )
                SecondaryButton(
                    text = "Upload PDF",
                    icon = Icons.Outlined.PictureAsPdf,
                    onClick = { pdfPicker.launch(arrayOf("application/pdf")) },
                    modifier = Modifier.weight(1f)
                )
            }
            Spacer(Modifier.height(8.dp))
            SecondaryButton(
                text = "Create Text-Based Template",
                icon = Icons.Outlined.Add,
                onClick = { showCreateTextDialog = true },
                modifier = Modifier.fillMaxWidth()
            )
        }

        if (templatesState is UiState.Error) {
            item { ErrorBanner(templatesState.message) }
        }

        item {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                categories.forEach { cat ->
                    FilterChip(
                        selected = selectedCategory == cat,
                        onClick = { selectedCategory = cat },
                        label = { Text(cat) }
                    )
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Outlined.WorkspacePremium,
                    title = "No templates in $selectedCategory",
                    description = "Upload a PNG, JPG, or PDF template or create a reusable vector text layout."
                )
            }
        } else {
            items(filtered, key = { it.id }) { tpl ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = colors.deepCharcoal),
                    border = BorderStroke(1.dp, colors.subtleBorder)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (tpl.sourceEnum() == TemplateSourceType.BUILTIN) {
                            val resId = when (tpl.builtInKey.lowercase()) {
                                "winner" -> R.drawable.img_tpl_winner
                                "appreciation" -> R.drawable.img_tpl_appreciation
                                else -> R.drawable.img_tpl_participation
                            }
                            Image(
                                painter = painterResource(resId),
                                contentDescription = tpl.name,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(140.dp)
                                    .clip(RoundedCornerShape(10.dp)),
                                contentScale = ContentScale.Crop
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(tpl.name, style = MaterialTheme.typography.titleMedium)
                                Text("${tpl.category} • ${tpl.orientation} • ${tpl.sourceType}", style = MaterialTheme.typography.bodySmall, color = colors.mutedGrey)
                            }
                            if (tpl.sourceEnum() != TemplateSourceType.BUILTIN) {
                                IconButton(onClick = { deleteCandidate = tpl }) {
                                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete template", tint = colors.christmasRed)
                                }
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            PrimaryButton(
                                text = "Use Template",
                                onClick = { onUseTemplateInNewAutomation(tpl) },
                                modifier = Modifier.weight(1f)
                            )
                            SecondaryButton(
                                text = "Duplicate",
                                icon = Icons.Outlined.ContentCopy,
                                onClick = {
                                    viewModel.saveTemplate(
                                        tpl.copy(id = "", name = "${tpl.name} Copy")
                                    )
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showCreateTextDialog) {
        var name by remember { mutableStateOf("") }
        var cat by remember { mutableStateOf("Workshop") }
        AlertDialog(
            onDismissRequest = { showCreateTextDialog = false },
            containerColor = colors.deepCharcoal,
            title = { Text("New Text-Based Template") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Template Name") })
                    OutlinedTextField(value = cat, onValueChange = { cat = it }, label = { Text("Category (Workshop, Seminar, etc.)") })
                }
            },
            confirmButton = {
                PrimaryButton(
                    text = "Create",
                    onClick = {
                        viewModel.saveTemplate(
                            CertificateTemplate(
                                userId = viewModel.currentUserId,
                                name = name.ifBlank { "Custom Vector Certificate" },
                                category = cat.ifBlank { "Custom" },
                                sourceType = TemplateSourceType.CUSTOM_TEXT.name,
                                orientation = "LANDSCAPE",
                                defaultMappings = TextMappingField.defaultMappings().map { it.toMap() }
                            )
                        )
                        showCreateTextDialog = false
                    }
                )
            },
            dismissButton = { TextButton(onClick = { showCreateTextDialog = false }) { Text("Cancel") } }
        )
    }

    deleteCandidate?.let { target ->
        ConfirmationModal(
            title = "Delete Template",
            message = "Delete '${target.name}' from your template library?",
            confirmLabel = "Delete",
            destructive = true,
            onConfirm = {
                viewModel.deleteTemplate(target.id)
                deleteCandidate = null
            },
            onDismiss = { deleteCandidate = null }
        )
    }
}

@Composable
fun GeneratedCertificatesScreen(
    certificatesState: UiState<List<GeneratedCertificate>>
) {
    val colors = LocalAutoCertColors.current
    val context = LocalContext.current
    val certs = (certificatesState as? UiState.Success)?.data ?: emptyList()

    var search by remember { mutableStateOf("") }
    var selectedType by remember { mutableStateOf("All") }
    var previewCert by remember { mutableStateOf<GeneratedCertificate?>(null) }

    val types = remember(certs) {
        listOf("All") + certs.map { it.certificateType.ifBlank { "Participation" } }.distinct()
    }
    val filtered = remember(certs, search, selectedType) {
        certs.filter { c ->
            val matchQuery = search.isBlank() ||
                c.participantName.contains(search, ignoreCase = true) ||
                c.eventName.contains(search, ignoreCase = true) ||
                c.fileName.contains(search, ignoreCase = true)
            val matchType = selectedType == "All" || c.certificateType.equals(selectedType, ignoreCase = true)
            matchQuery && matchType
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(colors.charcoalBlack),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("Generated Certificates", style = MaterialTheme.typography.headlineLarge)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PrimaryButton(
                    text = "Bulk ZIP",
                    icon = Icons.Outlined.Download,
                    enabled = filtered.isNotEmpty(),
                    onClick = {
                        val paths = filtered.mapNotNull { it.localPdfPath.takeIf { p -> p.isNotBlank() } }
                        CertificatePdfEngine.createCertificatesZip(context, "AutoCert_All_Certificates", paths)
                            .onSuccess { zip -> GmailEmailEngine.shareOrOpenFile(context, zip, "application/zip", "Certificates ZIP") }
                    },
                    modifier = Modifier.weight(1f)
                )
                SecondaryButton(
                    text = "Export CSV",
                    icon = Icons.Outlined.Download,
                    enabled = filtered.isNotEmpty(),
                    onClick = {
                        val csv = SpreadsheetEngine.createCsvExportFile(
                            context,
                            "Generated_Certificates.csv",
                            listOf("Participant", "Email", "Event", "Type", "File Name"),
                            filtered.map { listOf(it.participantName, it.participantEmail, it.eventName, it.certificateType, it.fileName) }
                        )
                        GmailEmailEngine.shareOrOpenFile(context, csv, "text/csv", "Certificates CSV")
                    },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        if (certificatesState is UiState.Error) {
            item { ErrorBanner(certificatesState.message) }
        }

        item {
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                placeholder = { Text("Search participant, event, or PDF...") },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                types.forEach { t ->
                    FilterChip(selected = selectedType == t, onClick = { selectedType = t }, label = { Text(t) })
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Outlined.PictureAsPdf,
                    title = "No certificates generated yet",
                    description = "Run an automation to generate personalized PDF certificates for your participants."
                )
            }
        } else {
            items(filtered, key = { it.id }) { cert ->
                val dateFmt = remember { SimpleDateFormat("MMM dd, yyyy", Locale.getDefault()) }
                val dateStr = cert.createdAt?.toDate()?.let { dateFmt.format(it) } ?: "Today"
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = colors.deepCharcoal),
                    border = BorderStroke(1.dp, colors.subtleBorder)
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(cert.participantName, style = MaterialTheme.typography.titleMedium)
                            Text("${cert.eventName.ifBlank { cert.projectName }} • ${cert.certificateType}", style = MaterialTheme.typography.bodySmall, color = colors.mutedGrey)
                            Text("${cert.fileName} • $dateStr", style = MaterialTheme.typography.labelSmall, color = colors.auroraGreen)
                        }
                        IconButton(onClick = { previewCert = cert }) {
                            Icon(Icons.Outlined.Visibility, contentDescription = "Preview PDF", tint = colors.auroraGreen)
                        }
                        IconButton(onClick = {
                            val file = File(cert.localPdfPath)
                            if (file.exists()) {
                                GmailEmailEngine.shareOrOpenFile(context, file, "application/pdf", cert.fileName)
                            }
                        }) {
                            Icon(Icons.Outlined.Download, contentDescription = "Download PDF", tint = colors.brightAuroraGreen)
                        }
                    }
                }
            }
        }
    }

    previewCert?.let { cert ->
        var previewBmp by remember(cert.id) { mutableStateOf<Bitmap?>(null) }
        LaunchedEffect(cert.localPdfPath) {
            previewBmp = withContext(Dispatchers.IO) {
                CertificatePdfEngine.renderPdfPreviewBitmap(cert.localPdfPath)
            }
        }
        AlertDialog(
            onDismissRequest = { previewCert = null },
            containerColor = colors.deepCharcoal,
            title = { Text(cert.fileName) },
            text = {
                val bmp = previewBmp
                if (bmp != null) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = "Certificate PDF preview",
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(842f / 595f)
                            .clip(RoundedCornerShape(10.dp)),
                        contentScale = ContentScale.Fit
                    )
                } else {
                    Text(
                        text = "PDF file is stored on the originating device (${cert.localPdfPath}). Re-run or download to regenerate locally.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.mutedGrey
                    )
                }
            },
            confirmButton = {
                PrimaryButton(
                    text = "Share / Open",
                    onClick = {
                        val f = File(cert.localPdfPath)
                        if (f.exists()) GmailEmailEngine.shareOrOpenFile(context, f, "application/pdf", cert.fileName)
                        previewCert = null
                    }
                )
            },
            dismissButton = { TextButton(onClick = { previewCert = null }) { Text("Close") } }
        )
    }
}

@Composable
fun EmailHistoryScreen(
    emailLogsState: UiState<List<EmailLog>>,
    onOpenAutomationById: (String) -> Unit
) {
    val colors = LocalAutoCertColors.current
    val context = LocalContext.current
    val logs = (emailLogsState as? UiState.Success)?.data ?: emptyList()

    var search by remember { mutableStateOf("") }
    var statusFilter by remember { mutableStateOf("ALL") }
    var selectedLog by remember { mutableStateOf<EmailLog?>(null) }

    val filtered = remember(logs, search, statusFilter) {
        logs.filter { log ->
            val matchQuery = search.isBlank() ||
                log.participantName.contains(search, ignoreCase = true) ||
                log.recipientEmail.contains(search, ignoreCase = true) ||
                log.subject.contains(search, ignoreCase = true)
            val matchStatus = statusFilter == "ALL" || log.status.equals(statusFilter, ignoreCase = true)
            matchQuery && matchStatus
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(colors.charcoalBlack),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Email History", style = MaterialTheme.typography.headlineLarge)
                SecondaryButton(
                    text = "Export CSV",
                    icon = Icons.Outlined.Download,
                    enabled = filtered.isNotEmpty(),
                    onClick = {
                        val csv = SpreadsheetEngine.createCsvExportFile(
                            context,
                            "Email_Audit_History.csv",
                            listOf("Participant", "Email", "Subject", "Attachment", "Status", "Provider", "Error"),
                            filtered.map {
                                listOf(it.participantName, it.recipientEmail, it.subject, it.attachmentName, it.status, it.provider, it.errorDetails)
                            }
                        )
                        GmailEmailEngine.shareOrOpenFile(context, csv, "text/csv", "Email History CSV")
                    }
                )
            }
        }

        if (emailLogsState is UiState.Error) {
            item { ErrorBanner(emailLogsState.message) }
        }

        item {
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                placeholder = { Text("Search recipient, participant, or subject...") },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf("ALL", "SENT", "FAILED", "QUEUED", "PENDING").forEach { st ->
                    FilterChip(selected = statusFilter == st, onClick = { statusFilter = st }, label = { Text(st) })
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Outlined.Email,
                    title = "No email audit entries",
                    description = "All email dispatch attempts and delivery outcomes will appear here as a permanent audit trail."
                )
            }
        } else {
            items(filtered, key = { it.id }) { log ->
                val tone = when (log.statusEnum()) {
                    EmailDeliveryStatus.SENT -> BadgeTone.SUCCESS
                    EmailDeliveryStatus.FAILED -> BadgeTone.DANGER
                    EmailDeliveryStatus.QUEUED -> BadgeTone.INFO
                    EmailDeliveryStatus.PENDING -> BadgeTone.NEUTRAL
                }
                val dateFmt = remember { SimpleDateFormat("MMM dd, HH:mm", Locale.getDefault()) }
                val ts = (log.sentAt ?: log.createdAt)?.toDate()?.let { dateFmt.format(it) } ?: "Now"

                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { selectedLog = log },
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = colors.deepCharcoal),
                    border = BorderStroke(1.dp, colors.subtleBorder)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(log.participantName.ifBlank { log.recipientEmail }, style = MaterialTheme.typography.titleSmall)
                                Text(log.recipientEmail, style = MaterialTheme.typography.bodySmall, color = colors.mutedGrey)
                            }
                            StatusBadge(log.status, tone)
                        }
                        Text(log.subject, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("${log.attachmentName} • ${log.provider} • $ts", style = MaterialTheme.typography.labelSmall, color = colors.mutedGrey)
                        if (log.errorDetails.isNotBlank()) {
                            Text(log.errorDetails, style = MaterialTheme.typography.bodySmall, color = colors.christmasRed)
                        }
                    }
                }
            }
        }
    }

    selectedLog?.let { log ->
        AlertDialog(
            onDismissRequest = { selectedLog = null },
            containerColor = colors.deepCharcoal,
            title = { Text("Email Audit Details") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Recipient: ${log.recipientEmail}", style = MaterialTheme.typography.bodyMedium)
                    Text("Subject: ${log.subject}", style = MaterialTheme.typography.bodyMedium)
                    Text("Attachment: ${log.attachmentName}", style = MaterialTheme.typography.bodySmall, color = colors.mutedGrey)
                    Text("Status: ${log.status} (${log.provider})", style = MaterialTheme.typography.bodySmall, color = colors.auroraGreen)
                    Text("Idempotency Key: ${log.idempotencyKey}", style = MaterialTheme.typography.labelSmall, color = colors.mutedGrey)
                    if (log.errorDetails.isNotBlank()) {
                        Text("Error: ${log.errorDetails}", style = MaterialTheme.typography.bodySmall, color = colors.christmasRed)
                    }
                }
            },
            confirmButton = {
                if (log.statusEnum() == EmailDeliveryStatus.FAILED) {
                    PrimaryButton(
                        text = "Open Automation to Retry",
                        onClick = {
                            selectedLog = null
                            onOpenAutomationById(log.automationId)
                        }
                    )
                }
            },
            dismissButton = { TextButton(onClick = { selectedLog = null }) { Text("Close") } }
        )
    }
}
