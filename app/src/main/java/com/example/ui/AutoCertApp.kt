package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.AddCircleOutline
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.FolderCopy
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Style
import androidx.compose.material.icons.outlined.WorkspacePremium
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import coil.compose.AsyncImage
import com.example.R
import com.example.auth.authStateFlow
import com.example.auth.signOut
import com.example.data.model.EmailDeliveryStatus
import com.example.data.model.TemplateSourceType
import com.example.data.model.UiState
import com.example.data.repository.AutoCertRepository
import com.example.ui.components.AutoCertLogoMark
import com.example.ui.components.BadgeTone
import com.example.ui.components.StatusBadge
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.CertificateTemplatesScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.EmailHistoryScreen
import com.example.ui.screens.GeneratedCertificatesScreen
import com.example.ui.screens.HelpSupportScreen
import com.example.ui.screens.MyAutomationsScreen
import com.example.ui.screens.ReportsAnalyticsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.WizardScreen
import com.example.ui.theme.LocalAutoCertColors
import com.example.viewmodel.AutoCertViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

object AutoCertRoutes {
    const val DASHBOARD = "dashboard"
    const val CREATE_AUTOMATION = "create_automation"
    const val MY_AUTOMATIONS = "my_automations"
    const val TEMPLATES = "templates"
    const val CERTIFICATES = "certificates"
    const val EMAIL_HISTORY = "email_history"
    const val REPORTS = "reports"
    const val SETTINGS = "settings"
    const val HELP = "help"
}

private data class SidebarNavItem(
    val route: String,
    val label: String,
    val icon: ImageVector
)

private val SIDEBAR_ITEMS = listOf(
    SidebarNavItem(AutoCertRoutes.DASHBOARD, "Dashboard", Icons.Outlined.Dashboard),
    SidebarNavItem(AutoCertRoutes.CREATE_AUTOMATION, "Create Automation", Icons.Outlined.AddCircleOutline),
    SidebarNavItem(AutoCertRoutes.MY_AUTOMATIONS, "My Automations", Icons.Outlined.FolderCopy),
    SidebarNavItem(AutoCertRoutes.TEMPLATES, "Certificate Templates", Icons.Outlined.Style),
    SidebarNavItem(AutoCertRoutes.CERTIFICATES, "Generated Certificates", Icons.Outlined.WorkspacePremium),
    SidebarNavItem(AutoCertRoutes.EMAIL_HISTORY, "Email History", Icons.Outlined.History),
    SidebarNavItem(AutoCertRoutes.REPORTS, "Reports", Icons.Outlined.Analytics),
    SidebarNavItem(AutoCertRoutes.SETTINGS, "Settings", Icons.Outlined.Settings),
    SidebarNavItem(AutoCertRoutes.HELP, "Help & Support", Icons.AutoMirrored.Outlined.HelpOutline)
)

@Composable
fun AutoCertApp() {
    val auth = Firebase.auth
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    val user = currentUser

    if (user == null) {
        AuthScreen(onAuthSuccess = {})
    } else {
        key(user.uid) {
            AuthenticatedAutoCertShell(user = user)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AuthenticatedAutoCertShell(user: FirebaseUser) {
    val colors = LocalAutoCertColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: AutoCertViewModel = viewModel(
        key = user.uid,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val dbId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(dbId)
                AutoCertViewModel(
                    repository = AutoCertRepository(db),
                    currentUserId = user.uid,
                    userDisplayName = user.displayName ?: "Organizer",
                    userEmail = user.email ?: "",
                    userPhotoUrl = user.photoUrl?.toString()
                )
            }
        }
    )

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: AutoCertRoutes.DASHBOARD

    val userProfileState by viewModel.userProfile.collectAsStateWithLifecycle()
    val automationsState by viewModel.automations.collectAsStateWithLifecycle()
    val templatesState by viewModel.templates.collectAsStateWithLifecycle()
    val certificatesState by viewModel.certificates.collectAsStateWithLifecycle()
    val emailLogsState by viewModel.emailLogs.collectAsStateWithLifecycle()
    val activeAutomation by viewModel.activeAutomation.collectAsStateWithLifecycle()
    val activeParticipants by viewModel.activeParticipants.collectAsStateWithLifecycle()
    val gmailToken by viewModel.gmailAccessToken.collectAsStateWithLifecycle()
    val isProcessingRunning by viewModel.isProcessingRunning.collectAsStateWithLifecycle()
    val isProcessingPaused by viewModel.isProcessingPaused.collectAsStateWithLifecycle()
    val processingLogs by viewModel.processingLogs.collectAsStateWithLifecycle()
    val processingLabel by viewModel.currentProcessingLabel.collectAsStateWithLifecycle()
    val toastMessage by viewModel.toastMessage.collectAsStateWithLifecycle()

    val userProfile = (userProfileState as? UiState.Success)?.data
    val templates = (templatesState as? UiState.Success)?.data ?: emptyList()
    val emailLogs = (emailLogsState as? UiState.Success)?.data ?: emptyList()
    val failedLogsCount = emailLogs.count { it.statusEnum() == EmailDeliveryStatus.FAILED }

    LaunchedEffect(toastMessage) {
        if (toastMessage != null) {
            delay(3400)
            viewModel.clearToast()
        }
    }

    fun navigateTo(route: String) {
        if (route == AutoCertRoutes.CREATE_AUTOMATION) {
            viewModel.selectAutomation(null)
        }
        navController.navigate(route) {
            popUpTo(AutoCertRoutes.DASHBOARD) { saveState = false }
            launchSingleTop = true
        }
    }

    fun performLogout() {
        signOut(credentialManager, scope)
    }

    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    var profileMenuExpanded by remember { mutableStateOf(false) }
    var notificationsExpanded by remember { mutableStateOf(false) }

    if (currentRoute != AutoCertRoutes.DASHBOARD) {
        BackHandler { navigateTo(AutoCertRoutes.DASHBOARD) }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize().background(colors.charcoalBlack)) {
        val isWideScreen = maxWidth >= 840.dp

        @Composable
        fun MainScaffold(showMenuButton: Boolean) {
            Scaffold(
                containerColor = colors.charcoalBlack,
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                topBar = {
                    TopAppBar(
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = colors.deepCharcoal,
                            titleContentColor = MaterialTheme.colorScheme.onSurface
                        ),
                        navigationIcon = {
                            if (showMenuButton) {
                                IconButton(
                                    onClick = { scope.launch { drawerState.open() } },
                                    modifier = Modifier.testTag("drawer_menu_button")
                                ) {
                                    Icon(Icons.Outlined.Menu, contentDescription = "Open navigation menu")
                                }
                            }
                        },
                        title = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (showMenuButton) {
                                    AutoCertLogoMark(sizeDp = 28)
                                    Spacer(Modifier.width(8.dp))
                                }
                                Text(
                                    text = SIDEBAR_ITEMS.firstOrNull { it.route == currentRoute }?.label ?: "AutoCert",
                                    style = MaterialTheme.typography.titleLarge,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (userProfile?.demoModeEnabled == true) {
                                    Spacer(Modifier.width(8.dp))
                                    StatusBadge("DEMO MODE", BadgeTone.WARNING)
                                }
                            }
                        },
                        actions = {
                            Box {
                                IconButton(onClick = { notificationsExpanded = true }) {
                                    Icon(
                                        imageVector = Icons.Outlined.Notifications,
                                        contentDescription = "Notifications",
                                        tint = if (failedLogsCount > 0) colors.christmasRed else colors.mutedGrey
                                    )
                                }
                                DropdownMenu(
                                    expanded = notificationsExpanded,
                                    onDismissRequest = { notificationsExpanded = false }
                                ) {
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                if (failedLogsCount > 0) "$failedLogsCount failed email(s) need attention"
                                                else "All email deliveries healthy"
                                            )
                                        },
                                        onClick = {
                                            notificationsExpanded = false
                                            if (failedLogsCount > 0) navigateTo(AutoCertRoutes.EMAIL_HISTORY)
                                        }
                                    )
                                }
                            }

                            Box {
                                IconButton(
                                    onClick = { profileMenuExpanded = true },
                                    modifier = Modifier.testTag("profile_avatar_button")
                                ) {
                                    val photoUrl = userProfile?.photoUrl ?: user.photoUrl?.toString()
                                    if (!photoUrl.isNullOrBlank()) {
                                        AsyncImage(
                                            model = photoUrl,
                                            contentDescription = "Account menu",
                                            modifier = Modifier
                                                .size(32.dp)
                                                .clip(CircleShape)
                                                .border(1.dp, colors.auroraGreen, CircleShape),
                                            contentScale = ContentScale.Crop
                                        )
                                    } else {
                                        Box(
                                            modifier = Modifier
                                                .size(32.dp)
                                                .clip(CircleShape)
                                                .background(colors.auroraGreen),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = (userProfile?.displayName ?: user.displayName ?: "A").take(1).uppercase(),
                                                color = colors.charcoalBlack,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                                DropdownMenu(
                                    expanded = profileMenuExpanded,
                                    onDismissRequest = { profileMenuExpanded = false }
                                ) {
                                    DropdownMenuItem(
                                        text = { Text(userProfile?.email ?: user.email ?: "Signed in") },
                                        onClick = {
                                            profileMenuExpanded = false
                                            navigateTo(AutoCertRoutes.SETTINGS)
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Settings") },
                                        onClick = {
                                            profileMenuExpanded = false
                                            navigateTo(AutoCertRoutes.SETTINGS)
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Logout", color = colors.christmasRed) },
                                        onClick = {
                                            profileMenuExpanded = false
                                            performLogout()
                                        }
                                    )
                                }
                            }
                        }
                    )
                },
                bottomBar = {
                    if (!isWideScreen && currentRoute != AutoCertRoutes.CREATE_AUTOMATION) {
                        NavigationBar(
                            containerColor = colors.deepCharcoal,
                            modifier = Modifier.navigationBarsPadding()
                        ) {
                            listOf(
                                Triple(AutoCertRoutes.DASHBOARD, "Home", Icons.Outlined.Dashboard),
                                Triple(AutoCertRoutes.MY_AUTOMATIONS, "Projects", Icons.Outlined.FolderCopy),
                                Triple(AutoCertRoutes.CREATE_AUTOMATION, "Create", Icons.Outlined.AddCircleOutline),
                                Triple(AutoCertRoutes.CERTIFICATES, "Certs", Icons.Outlined.WorkspacePremium),
                                Triple(AutoCertRoutes.EMAIL_HISTORY, "History", Icons.Outlined.History)
                            ).forEach { (route, label, icon) ->
                                NavigationBarItem(
                                    selected = currentRoute == route,
                                    onClick = { navigateTo(route) },
                                    icon = { Icon(icon, contentDescription = label) },
                                    label = { Text(label, maxLines = 1) },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = colors.charcoalBlack,
                                        selectedTextColor = colors.brightAuroraGreen,
                                        indicatorColor = colors.auroraGreen,
                                        unselectedIconColor = colors.mutedGrey,
                                        unselectedTextColor = colors.mutedGrey
                                    )
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                    NavHost(
                        navController = navController,
                        startDestination = AutoCertRoutes.DASHBOARD
                    ) {
                        composable(AutoCertRoutes.DASHBOARD) {
                            DashboardScreen(
                                userProfile = userProfile,
                                automationsState = automationsState,
                                certificatesState = certificatesState,
                                emailLogsState = emailLogsState,
                                onCreateNewAutomation = { navigateTo(AutoCertRoutes.CREATE_AUTOMATION) },
                                onCreateDemoAutomation = {
                                    viewModel.createDemoAutomation {
                                        navController.navigate(AutoCertRoutes.CREATE_AUTOMATION)
                                    }
                                },
                                onOpenAutomation = { project ->
                                    viewModel.selectAutomation(project.id)
                                    navController.navigate(AutoCertRoutes.CREATE_AUTOMATION)
                                },
                                onDeleteAutomation = { id -> viewModel.deleteAutomation(id) },
                                onNavigateTo = { route -> navigateTo(route) }
                            )
                        }

                        composable(AutoCertRoutes.CREATE_AUTOMATION) {
                            WizardScreen(
                                viewModel = viewModel,
                                userProfile = userProfile,
                                automation = activeAutomation,
                                participants = activeParticipants,
                                templates = templates,
                                gmailAccessToken = gmailToken,
                                isProcessingRunning = isProcessingRunning,
                                isProcessingPaused = isProcessingPaused,
                                processingLogs = processingLogs,
                                processingLabel = processingLabel,
                                onBackToDashboard = { navigateTo(AutoCertRoutes.DASHBOARD) },
                                onNavigateToCertificates = { navigateTo(AutoCertRoutes.CERTIFICATES) }
                            )
                        }

                        composable(AutoCertRoutes.MY_AUTOMATIONS) {
                            MyAutomationsScreen(
                                viewModel = viewModel,
                                automationsState = automationsState,
                                onOpenAutomation = { project ->
                                    viewModel.selectAutomation(project.id)
                                    navController.navigate(AutoCertRoutes.CREATE_AUTOMATION)
                                },
                                onCreateNew = { navigateTo(AutoCertRoutes.CREATE_AUTOMATION) }
                            )
                        }

                        composable(AutoCertRoutes.TEMPLATES) {
                            CertificateTemplatesScreen(
                                viewModel = viewModel,
                                templatesState = templatesState,
                                onUseTemplateInNewAutomation = { tpl ->
                                    viewModel.createNewAutomation(
                                        projectName = "${tpl.name} Project",
                                        eventName = "${tpl.category} Event",
                                        organizationName = userProfile?.displayName ?: "AutoCert",
                                        eventDate = "December 18, 2026"
                                    ) { newId ->
                                        val uriOrKey = if (tpl.sourceEnum() == TemplateSourceType.BUILTIN) tpl.builtInKey else tpl.localUri
                                        viewModel.updateAutomationFields(
                                            newId,
                                            mapOf(
                                                "templateId" to tpl.id,
                                                "templateName" to tpl.name,
                                                "templateSourceType" to tpl.sourceType,
                                                "templateUriOrKey" to uriOrKey,
                                                "currentStep" to 4
                                            )
                                        )
                                        navController.navigate(AutoCertRoutes.CREATE_AUTOMATION)
                                    }
                                }
                            )
                        }

                        composable(AutoCertRoutes.CERTIFICATES) {
                            GeneratedCertificatesScreen(certificatesState = certificatesState)
                        }

                        composable(AutoCertRoutes.EMAIL_HISTORY) {
                            EmailHistoryScreen(
                                emailLogsState = emailLogsState,
                                onOpenAutomationById = { autoId ->
                                    viewModel.selectAutomation(autoId)
                                    navController.navigate(AutoCertRoutes.CREATE_AUTOMATION)
                                }
                            )
                        }

                        composable(AutoCertRoutes.REPORTS) {
                            ReportsAnalyticsScreen(
                                automationsState = automationsState,
                                certificatesState = certificatesState,
                                emailLogsState = emailLogsState
                            )
                        }

                        composable(AutoCertRoutes.SETTINGS) {
                            SettingsScreen(
                                viewModel = viewModel,
                                userProfile = userProfile,
                                gmailConnected = !gmailToken.isNullOrBlank(),
                                onSignOut = { performLogout() }
                            )
                        }

                        composable(AutoCertRoutes.HELP) {
                            HelpSupportScreen()
                        }
                    }

                    // Toast overlay
                    AnimatedVisibility(
                        visible = toastMessage != null,
                        enter = fadeIn(),
                        exit = fadeOut(),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(16.dp)
                    ) {
                        toastMessage?.let { (msg, isError) ->
                            Surface(
                                shape = MaterialTheme.shapes.medium,
                                color = if (isError) colors.deepChristmasRed else colors.deepCharcoal,
                                border = BorderStroke(
                                    1.dp,
                                    if (isError) colors.christmasRed else colors.auroraGreen
                                )
                            ) {
                                Text(
                                    text = msg,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        if (isWideScreen) {
            Row(modifier = Modifier.fillMaxSize()) {
                AppSidebarContent(
                    currentRoute = currentRoute,
                    onSelectRoute = { navigateTo(it) },
                    onLogout = { performLogout() },
                    modifier = Modifier.width(260.dp).fillMaxHeight()
                )
                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    MainScaffold(showMenuButton = false)
                }
            }
        } else {
            ModalNavigationDrawer(
                drawerState = drawerState,
                drawerContent = {
                    ModalDrawerSheet(
                        drawerContainerColor = colors.deepCharcoal,
                        modifier = Modifier.width(280.dp)
                    ) {
                        AppSidebarContent(
                            currentRoute = currentRoute,
                            onSelectRoute = { route ->
                                scope.launch { drawerState.close() }
                                navigateTo(route)
                            },
                            onLogout = {
                                scope.launch { drawerState.close() }
                                performLogout()
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            ) {
                MainScaffold(showMenuButton = true)
            }
        }
    }
}

@Composable
private fun AppSidebarContent(
    currentRoute: String,
    onSelectRoute: (String) -> Unit,
    onLogout: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalAutoCertColors.current
    Column(
        modifier = modifier
            .background(colors.deepCharcoal)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 18.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AutoCertLogoMark(sizeDp = 36)
            Spacer(Modifier.width(10.dp))
            Column {
                Text("AutoCert", style = MaterialTheme.typography.titleLarge)
                Text("Enterprise SaaS", style = MaterialTheme.typography.labelSmall, color = colors.auroraGreen)
            }
        }

        Spacer(Modifier.height(14.dp))
        HorizontalDivider(color = colors.subtleBorder)
        Spacer(Modifier.height(12.dp))

        SIDEBAR_ITEMS.forEach { item ->
            val selected = currentRoute == item.route
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 3.dp)
                    .height(48.dp)
                    .clickable { onSelectRoute(item.route) }
                    .testTag("sidebar_${item.route}"),
                shape = RoundedCornerShape(12.dp),
                color = if (selected) colors.auroraGreen.copy(alpha = 0.16f) else colors.deepCharcoal,
                border = if (selected) BorderStroke(1.dp, colors.auroraGreen.copy(alpha = 0.45f)) else null
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = item.icon,
                        contentDescription = item.label,
                        tint = if (selected) colors.brightAuroraGreen else colors.mutedGrey,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(12.dp))
                    Text(
                        text = item.label,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (selected) colors.brightAuroraGreen else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        HorizontalDivider(color = colors.subtleBorder)
        Spacer(Modifier.height(8.dp))

        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .clickable { onLogout() }
                .testTag("sidebar_logout"),
            shape = RoundedCornerShape(12.dp),
            color = colors.christmasRed.copy(alpha = 0.12f)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.Logout,
                    contentDescription = "Logout",
                    tint = colors.christmasRed,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(12.dp))
                Text(
                    text = "Logout",
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.christmasRed
                )
            }
        }
    }
}
