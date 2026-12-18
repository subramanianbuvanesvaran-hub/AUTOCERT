package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.LinkOff
import androidx.compose.material.icons.outlined.MailOutline
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.WorkspacePremium
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.AutomationProject
import com.example.data.model.EmailDeliveryStatus
import com.example.data.model.EmailLog
import com.example.data.model.GeneratedCertificate
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.engine.GmailEmailEngine
import com.example.engine.SpreadsheetEngine
import com.example.ui.components.BadgeTone
import com.example.ui.components.PrimaryButton
import com.example.ui.components.SecondaryButton
import com.example.ui.components.StatCard
import com.example.ui.components.StatusBadge
import com.example.ui.theme.LocalAutoCertColors
import com.example.viewmodel.AutoCertViewModel
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun ReportsAnalyticsScreen(
    automationsState: UiState<List<AutomationProject>>,
    certificatesState: UiState<List<GeneratedCertificate>>,
    emailLogsState: UiState<List<EmailLog>>
) {
    val colors = LocalAutoCertColors.current
    val context = LocalContext.current

    val automations = (automationsState as? UiState.Success)?.data ?: emptyList()
    val certificates = (certificatesState as? UiState.Success)?.data ?: emptyList()
    val emailLogs = (emailLogsState as? UiState.Success)?.data ?: emptyList()

    val sentCount = emailLogs.count { it.statusEnum() == EmailDeliveryStatus.SENT }
    val failedCount = emailLogs.count { it.statusEnum() == EmailDeliveryStatus.FAILED }
    val totalAttempts = (sentCount + failedCount).coerceAtLeast(1)
    val failureRate = (failedCount * 100f) / totalAttempts

    val monthlyMap = remember(certificates) {
        val fmt = SimpleDateFormat("MMM", Locale.getDefault())
        certificates.groupBy { cert ->
            cert.createdAt?.toDate()?.let { fmt.format(it) } ?: "Dec"
        }.mapValues { it.value.size }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(colors.charcoalBlack),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Reports & Analytics", style = MaterialTheme.typography.headlineLarge)
                SecondaryButton(
                    text = "Export CSV",
                    icon = Icons.Outlined.Download,
                    enabled = automations.isNotEmpty(),
                    onClick = {
                        val csv = SpreadsheetEngine.createCsvExportFile(
                            context,
                            "AutoCert_Analytics_Summary.csv",
                            listOf("Project Name", "Event", "Status", "Participants", "PDFs Generated", "Emails Sent", "Emails Failed"),
                            automations.map {
                                listOf(
                                    it.projectName,
                                    it.eventName,
                                    it.status,
                                    it.totalParticipants.toString(),
                                    it.certsGenerated.toString(),
                                    it.emailsSent.toString(),
                                    it.emailsFailed.toString()
                                )
                            }
                        )
                        GmailEmailEngine.shareOrOpenFile(context, csv, "text/csv", "Analytics Report")
                    }
                )
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatCard(
                    title = "Automations",
                    value = "${automations.size}",
                    subtitle = "Total projects",
                    icon = Icons.Outlined.Analytics,
                    accentColor = colors.auroraGreen,
                    modifier = Modifier.weight(1f)
                )
                StatCard(
                    title = "PDFs Created",
                    value = "${certificates.size}",
                    subtitle = "Stored certificates",
                    icon = Icons.Outlined.WorkspacePremium,
                    accentColor = colors.brightAuroraGreen,
                    modifier = Modifier.weight(1f)
                )
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatCard(
                    title = "Emails Sent",
                    value = "$sentCount",
                    subtitle = "${emailLogs.size} total attempts",
                    icon = Icons.Outlined.MailOutline,
                    accentColor = colors.auroraGreen,
                    modifier = Modifier.weight(1f)
                )
                StatCard(
                    title = "Failure Rate",
                    value = String.format(Locale.US, "%.1f%%", failureRate),
                    subtitle = "$failedCount failed sends",
                    icon = Icons.Outlined.Analytics,
                    accentColor = colors.christmasRed,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = colors.deepCharcoal),
                border = BorderStroke(1.dp, colors.subtleBorder)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Email Delivery Outcome Distribution", style = MaterialTheme.typography.titleMedium)
                    val queuedCount = emailLogs.count { it.statusEnum() == EmailDeliveryStatus.QUEUED }
                    val pendingCount = emailLogs.count { it.statusEnum() == EmailDeliveryStatus.PENDING }
                    val bars = listOf(
                        Triple("Sent", sentCount, colors.auroraGreen),
                        Triple("Failed", failedCount, colors.christmasRed),
                        Triple("Queued", queuedCount, colors.queuedBlue),
                        Triple("Pending", pendingCount, colors.mutedGrey)
                    )
                    val maxBar = (bars.maxOfOrNull { it.second } ?: 1).coerceAtLeast(1)

                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(150.dp)
                    ) {
                        val barWidth = size.width / (bars.size * 2f)
                        bars.forEachIndexed { idx, (_, count, barColor) ->
                            val left = (idx * 2f + 0.5f) * barWidth
                            val barHeight = (count.toFloat() / maxBar.toFloat()) * (size.height - 20f)
                            drawRoundRect(
                                color = colors.elevatedCharcoal,
                                topLeft = Offset(left, 10f),
                                size = Size(barWidth, size.height - 20f),
                                cornerRadius = CornerRadius(10f, 10f)
                            )
                            if (barHeight > 0f) {
                                drawRoundRect(
                                    color = barColor,
                                    topLeft = Offset(left, size.height - 10f - barHeight),
                                    size = Size(barWidth, barHeight),
                                    cornerRadius = CornerRadius(10f, 10f)
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceAround
                    ) {
                        bars.forEach { (label, count, _) ->
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("$count", style = MaterialTheme.typography.titleSmall)
                                Text(label, style = MaterialTheme.typography.labelSmall, color = colors.mutedGrey)
                            }
                        }
                    }
                }
            }
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = colors.deepCharcoal),
                border = BorderStroke(1.dp, colors.subtleBorder)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Monthly Certificate Activity", style = MaterialTheme.typography.titleMedium)
                    if (monthlyMap.isEmpty()) {
                        Text("No monthly data yet. Generate certificates to populate trends.", style = MaterialTheme.typography.bodySmall, color = colors.mutedGrey)
                    } else {
                        monthlyMap.forEach { (month, count) ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(month, style = MaterialTheme.typography.bodyMedium)
                                StatusBadge("$count certificates", BadgeTone.SUCCESS)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SettingsScreen(
    viewModel: AutoCertViewModel,
    userProfile: UserProfile?,
    gmailConnected: Boolean,
    onSignOut: () -> Unit
) {
    val colors = LocalAutoCertColors.current
    var displayName by remember(userProfile?.displayName) { mutableStateOf(userProfile?.displayName ?: "") }
    var senderName by remember(userProfile?.senderName) { mutableStateOf(userProfile?.senderName ?: "") }
    var certFormat by remember(userProfile?.defaultCertFormat) { mutableStateOf(userProfile?.defaultCertFormat ?: "PDF") }
    var notifyCompletion by remember(userProfile?.notifyCompletion) { mutableStateOf(userProfile?.notifyCompletion ?: true) }
    var notifyFailures by remember(userProfile?.notifyFailures) { mutableStateOf(userProfile?.notifyFailures ?: true) }
    var notifySecurity by remember(userProfile?.notifySecurity) { mutableStateOf(userProfile?.notifySecurity ?: true) }
    var demoMode by remember(userProfile?.demoModeEnabled) { mutableStateOf(userProfile?.demoModeEnabled ?: false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(colors.charcoalBlack),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item { Text("Settings", style = MaterialTheme.typography.headlineLarge) }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = colors.deepCharcoal),
                border = BorderStroke(1.dp, colors.subtleBorder)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Account & Sender Identity", style = MaterialTheme.typography.titleMedium)
                    OutlinedTextField(
                        value = displayName,
                        onValueChange = { displayName = it },
                        label = { Text("Display Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = userProfile?.email ?: "",
                        onValueChange = {},
                        enabled = false,
                        label = { Text("Google Account Email") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = senderName,
                        onValueChange = { senderName = it },
                        label = { Text("Default Sender Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    PrimaryButton(
                        text = "Save Profile",
                        onClick = {
                            viewModel.updateSettings(
                                mapOf(
                                    "displayName" to displayName.ifBlank { "AutoCert User" },
                                    "senderName" to senderName.ifBlank { displayName }
                                )
                            )
                        },
                        testTag = "save_profile_settings_button"
                    )
                }
            }
        }

        item {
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
                        Text("Email Provider Connection", style = MaterialTheme.typography.titleMedium)
                        StatusBadge(
                            if (gmailConnected) "Connected" else "Disconnected",
                            if (gmailConnected) BadgeTone.SUCCESS else BadgeTone.NEUTRAL
                        )
                    }
                    Text(
                        text = "Provider: ${userProfile?.emailProvider ?: "GMAIL_API"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.mutedGrey
                    )
                    if (gmailConnected) {
                        SecondaryButton(
                            text = "Disconnect Gmail OAuth",
                            icon = Icons.Outlined.LinkOff,
                            destructive = true,
                            onClick = { viewModel.setGmailToken(null) }
                        )
                    }
                }
            }
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = colors.deepCharcoal),
                border = BorderStroke(1.dp, colors.subtleBorder)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.Notifications, contentDescription = null, tint = colors.auroraGreen)
                        Spacer(Modifier.width(8.dp))
                        Text("Notifications & Mode Preferences", style = MaterialTheme.typography.titleMedium)
                    }
                    SettingsToggleRow("Automation Completion Alerts", notifyCompletion) {
                        notifyCompletion = it
                        viewModel.updateSettings(mapOf("notifyCompletion" to it))
                    }
                    SettingsToggleRow("Failed Email Alerts", notifyFailures) {
                        notifyFailures = it
                        viewModel.updateSettings(mapOf("notifyFailures" to it))
                    }
                    SettingsToggleRow("Security Alerts", notifySecurity) {
                        notifySecurity = it
                        viewModel.updateSettings(mapOf("notifySecurity" to it))
                    }
                    SettingsToggleRow("Demo Mode (Clearly Labelled)", demoMode) {
                        demoMode = it
                        viewModel.updateSettings(mapOf("demoModeEnabled" to it))
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("Default Format:", style = MaterialTheme.typography.bodySmall, color = colors.mutedGrey)
                        listOf("PDF", "PNG").forEach { fmt ->
                            FilterChip(
                                selected = certFormat == fmt,
                                onClick = {
                                    certFormat = fmt
                                    viewModel.updateSettings(mapOf("defaultCertFormat" to fmt))
                                },
                                label = { Text(fmt) }
                            )
                        }
                    }
                }
            }
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = colors.deepCharcoal),
                border = BorderStroke(1.dp, colors.subtleBorder)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.Security, contentDescription = null, tint = colors.auroraGreen)
                        Spacer(Modifier.width(8.dp))
                        Text("Session & Security", style = MaterialTheme.typography.titleMedium)
                    }
                    Text(
                        text = "Authenticated via Google Identity Credential Manager. Time Zone: ${userProfile?.timeZone ?: "UTC"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.mutedGrey
                    )
                    SecondaryButton(
                        text = "Sign Out of AutoCert",
                        icon = Icons.AutoMirrored.Outlined.Logout,
                        destructive = true,
                        onClick = onSignOut,
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "settings_logout_button"
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val colors = LocalAutoCertColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = colors.charcoalBlack,
                checkedTrackColor = colors.auroraGreen
            )
        )
    }
}

@Composable
fun HelpSupportScreen() {
    val colors = LocalAutoCertColors.current
    val context = LocalContext.current

    val faqs = listOf(
        "1. Getting Started & Creating an Automation" to "Tap '+ Create New Automation' on the Dashboard, enter your Project Name, Event Name, and Organization, then follow the 8-step wizard.",
        "2. How to Upload Excel / CSV Files" to "In Step 2, tap Browse Files to select an .xlsx, .xls, or .csv file. You can download a ready-to-use Sample Excel file directly from Step 2.",
        "3. How to Upload Certificate Templates" to "In Step 3, pick a built-in template (Participation, Winner, Appreciation) or upload a custom PNG, JPG, or PDF background.",
        "4. How to Map Certificate Text" to "In Step 4, tap any placeholder layer on the certificate canvas and drag to position it. Use the participant selector to verify live rendering.",
        "5. How to Connect Gmail Safely" to "In Step 1, tap 'Connect Gmail' to authorize the gmail.send OAuth scope via Google Identity. AutoCert never asks for passwords or OTPs.",
        "6. Troubleshooting Failed Emails" to "Open Step 8 Completion Report or Email History, inspect the provider error message, ensure Gmail OAuth is active, and tap 'Retry Failed Emails'."
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(colors.charcoalBlack),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.AutoMirrored.Outlined.HelpOutline, contentDescription = null, tint = colors.auroraGreen)
                Spacer(Modifier.width(8.dp))
                Text("Help & Support", style = MaterialTheme.typography.headlineLarge)
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Step-by-step documentation and troubleshooting for AutoCert.",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.mutedGrey
            )
        }

        items(faqs.size) { idx ->
            var expanded by remember { mutableStateOf(idx == 0) }
            val (title, body) = faqs[idx]
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded },
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = colors.deepCharcoal),
                border = BorderStroke(1.dp, colors.subtleBorder)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                        Icon(
                            imageVector = if (expanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                            contentDescription = if (expanded) "Collapse" else "Expand",
                            tint = colors.auroraGreen
                        )
                    }
                    if (expanded) {
                        Spacer(Modifier.height(8.dp))
                        Text(body, style = MaterialTheme.typography.bodyMedium, color = colors.mutedGrey)
                    }
                }
            }
        }

        item {
            PrimaryButton(
                text = "Contact Support",
                icon = Icons.Outlined.MailOutline,
                onClick = {
                    val intent = Intent(Intent.ACTION_SENDTO).apply {
                        data = Uri.parse("mailto:support@autocert.app?subject=AutoCert%20Support%20Request")
                    }
                    runCatching { context.startActivity(intent) }
                },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
