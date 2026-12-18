package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.MarkEmailRead
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AutomationProject
import com.example.data.model.AutomationStatus
import com.example.data.model.EmailDeliveryStatus
import com.example.data.model.EmailLog
import com.example.data.model.GeneratedCertificate
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.ui.components.BadgeTone
import com.example.ui.components.ConfirmationModal
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ErrorBanner
import com.example.ui.components.SecondaryButton
import com.example.ui.components.StatCard
import com.example.ui.components.StatusBadge
import com.example.ui.theme.LocalAutoCertColors
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun DashboardScreen(
    userProfile: UserProfile?,
    automationsState: UiState<List<AutomationProject>>,
    certificatesState: UiState<List<GeneratedCertificate>>,
    emailLogsState: UiState<List<EmailLog>>,
    onCreateNewAutomation: () -> Unit,
    onCreateDemoAutomation: () -> Unit,
    onOpenAutomation: (AutomationProject) -> Unit,
    onDeleteAutomation: (String) -> Unit,
    onNavigateTo: (String) -> Unit
) {
    val colors = LocalAutoCertColors.current
    var searchQuery by remember { mutableStateOf("") }
    var statusFilter by remember { mutableStateOf("ALL") }
    var sortNewest by remember { mutableStateOf(true) }
    var pageIndex by remember { mutableIntStateOf(0) }
    var deleteCandidate by remember { mutableStateOf<AutomationProject?>(null) }

    val automations = (automationsState as? UiState.Success)?.data ?: emptyList()
    val certificates = (certificatesState as? UiState.Success)?.data ?: emptyList()
    val emailLogs = (emailLogsState as? UiState.Success)?.data ?: emptyList()

    val sentCount = emailLogs.count { it.statusEnum() == EmailDeliveryStatus.SENT }
    val failedCount = emailLogs.count { it.statusEnum() == EmailDeliveryStatus.FAILED }

    val filtered = remember(automations, searchQuery, statusFilter, sortNewest) {
        automations
            .filter { item ->
                val matchesSearch = searchQuery.isBlank() ||
                    item.projectName.contains(searchQuery, ignoreCase = true) ||
                    item.eventName.contains(searchQuery, ignoreCase = true)
                val matchesStatus = statusFilter == "ALL" || item.status.equals(statusFilter, ignoreCase = true)
                matchesSearch && matchesStatus
            }
            .let { list ->
                if (sortNewest) list.sortedByDescending { it.updatedAt?.seconds ?: 0L }
                else list.sortedBy { it.projectName.lowercase() }
            }
    }
    val pageSize = 5
    val totalPages = ((filtered.size + pageSize - 1) / pageSize).coerceAtLeast(1)
    val safePage = pageIndex.coerceIn(0, totalPages - 1)
    val pageItems = filtered.drop(safePage * pageSize).take(pageSize)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.charcoalBlack),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "Welcome back, ${userProfile?.displayName?.substringBefore(' ') ?: "Organizer"}",
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Monitor certificate generation, email delivery, and active workflows.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.mutedGrey
                )
                Spacer(Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = onCreateNewAutomation,
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("create_automation_cta"),
                        shape = MaterialTheme.shapes.medium,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.auroraGreen,
                            contentColor = colors.charcoalBlack
                        )
                    ) {
                        Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "+ Create New Automation",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    SecondaryButton(
                        text = "Demo",
                        onClick = onCreateDemoAutomation,
                        icon = Icons.Outlined.AutoAwesome,
                        testTag = "demo_mode_button"
                    )
                }
            }
        }

        if (automationsState is UiState.Error) {
            item { ErrorBanner(message = automationsState.message) }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    StatCard(
                        title = "Total Automations",
                        value = "${automations.size}",
                        subtitle = "${automations.count { it.statusEnum() == AutomationStatus.COMPLETED }} completed",
                        icon = Icons.Outlined.AutoFixHigh,
                        accentColor = colors.auroraGreen,
                        modifier = Modifier.weight(1f)
                    )
                    StatCard(
                        title = "Certificates",
                        value = "${certificates.size}",
                        subtitle = "Generated PDFs",
                        icon = Icons.Outlined.WorkspacePremium,
                        accentColor = colors.brightAuroraGreen,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    StatCard(
                        title = "Emails Sent",
                        value = "$sentCount",
                        subtitle = "Provider confirmed",
                        icon = Icons.Outlined.MarkEmailRead,
                        accentColor = colors.auroraGreen,
                        modifier = Modifier.weight(1f)
                    )
                    StatCard(
                        title = "Failed Emails",
                        value = "$failedCount",
                        subtitle = if (failedCount > 0) "Retry eligible" else "All clear",
                        icon = Icons.Outlined.ErrorOutline,
                        accentColor = colors.christmasRed,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Recent Automations",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
                TextButton(onClick = { onNavigateTo("my_automations") }) {
                    Text("View all", color = colors.auroraGreen)
                }
            }
        }

        if (automations.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = {
                            searchQuery = it
                            pageIndex = 0
                        },
                        placeholder = { Text("Search project or event name...") },
                        leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = colors.auroraGreen,
                            unfocusedBorderColor = colors.subtleBorder,
                            focusedContainerColor = colors.deepCharcoal,
                            unfocusedContainerColor = colors.deepCharcoal
                        )
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        listOf("ALL", "DRAFT", "COMPLETED").forEach { status ->
                            FilterChip(
                                selected = statusFilter == status,
                                onClick = {
                                    statusFilter = status
                                    pageIndex = 0
                                },
                                label = { Text(status) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = colors.auroraGreen.copy(alpha = 0.2f),
                                    selectedLabelColor = colors.brightAuroraGreen
                                )
                            )
                        }
                        Spacer(Modifier.weight(1f))
                        TextButton(onClick = { sortNewest = !sortNewest }) {
                            Text(if (sortNewest) "Newest" else "A–Z", color = colors.mutedGrey)
                        }
                    }
                }
            }
        }

        if (automationsState is UiState.Success && automations.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Outlined.WorkspacePremium,
                    title = "Create your first automation",
                    description = "Upload an Excel/CSV participant list, customize your certificate template, and deliver personalized PDFs via Gmail.",
                    actionLabel = "+ Create New Automation",
                    onAction = onCreateNewAutomation
                )
            }
        } else {
            items(pageItems, key = { it.id }) { project ->
                AutomationSummaryCard(
                    project = project,
                    onOpen = { onOpenAutomation(project) },
                    onDelete = { deleteCandidate = project }
                )
            }
            if (totalPages > 1) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(
                            onClick = { if (safePage > 0) pageIndex = safePage - 1 },
                            enabled = safePage > 0
                        ) { Text("Previous") }
                        Text(
                            text = "Page ${safePage + 1} of $totalPages",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.mutedGrey
                        )
                        TextButton(
                            onClick = { if (safePage < totalPages - 1) pageIndex = safePage + 1 },
                            enabled = safePage < totalPages - 1
                        ) { Text("Next") }
                    }
                }
            }
        }
    }

    deleteCandidate?.let { target ->
        ConfirmationModal(
            title = "Delete Automation",
            message = "Delete '${target.projectName}' and its participant records? Existing email audit logs remain preserved.",
            confirmLabel = "Delete",
            destructive = true,
            onConfirm = {
                onDeleteAutomation(target.id)
                deleteCandidate = null
            },
            onDismiss = { deleteCandidate = null }
        )
    }
}

@Composable
fun AutomationSummaryCard(
    project: AutomationProject,
    onOpen: () -> Unit,
    onDelete: () -> Unit
) {
    val colors = LocalAutoCertColors.current
    val dateFmt = remember { SimpleDateFormat("MMM dd, yyyy", Locale.getDefault()) }
    val createdStr = project.createdAt?.toDate()?.let { dateFmt.format(it) } ?: "Just now"
    val tone = when (project.statusEnum()) {
        AutomationStatus.COMPLETED -> BadgeTone.SUCCESS
        AutomationStatus.PROCESSING -> BadgeTone.INFO
        AutomationStatus.PAUSED -> BadgeTone.WARNING
        AutomationStatus.CANCELLED -> BadgeTone.DANGER
        else -> BadgeTone.NEUTRAL
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onOpen() }
            .testTag("automation_card_${project.id}"),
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
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = project.projectName,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${project.eventName.ifBlank { "No event name" }} • $createdStr",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.mutedGrey,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.width(8.dp))
                StatusBadge(text = project.status, tone = tone)
            }

            Spacer(Modifier.height(12.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.elevatedCharcoal)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                MetricMini("Participants", "${project.totalParticipants}")
                MetricMini("PDFs", "${project.certsGenerated}")
                MetricMini("Sent", "${project.emailsSent}")
                MetricMini("Failed", "${project.emailsFailed}")
            }

            Spacer(Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Step ${project.currentStep}/8",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.auroraGreen
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onDelete) {
                        Icon(
                            imageVector = Icons.Outlined.DeleteOutline,
                            contentDescription = "Delete automation",
                            tint = colors.christmasRed,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = colors.auroraGreen.copy(alpha = 0.16f),
                        modifier = Modifier.clickable { onOpen() }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.PlayArrow,
                                contentDescription = null,
                                tint = colors.brightAuroraGreen,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = if (project.statusEnum() == AutomationStatus.COMPLETED) "Report" else "Continue",
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.brightAuroraGreen
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MetricMini(label: String, value: String) {
    val colors = LocalAutoCertColors.current
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = value, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = colors.mutedGrey)
    }
}
