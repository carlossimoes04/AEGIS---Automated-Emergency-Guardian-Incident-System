package cmov.grupo16.aegis.core.navigation

import android.widget.Toast
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddAlert
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Map
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.material.icons.filled.Person
import androidx.compose.foundation.layout.Box
import cmov.grupo16.aegis.feature_jarvis.domain.model.JarvisAction
import cmov.grupo16.aegis.feature_jarvis.ui.JarvisViewModel
import cmov.grupo16.aegis.feature_jarvis.ui.components.JarvisHudOverlay
import cmov.grupo16.aegis.feature_map.domain.incidents.IncidentStatus
import cmov.grupo16.aegis.feature_map.ui.MapUiState
import cmov.grupo16.aegis.feature_map.ui.distanceInMeters
import cmov.grupo16.aegis.feature_auth.ui.ProfileScreen
import cmov.grupo16.aegis.core.model.Villain
import cmov.grupo16.aegis.feature_map.ui.MapScreen
import cmov.grupo16.aegis.feature_map.ui.MapViewModel
import cmov.grupo16.aegis.feature_map.ui.components.IncidentStatusDialog
import cmov.grupo16.aegis.feature_map.ui.components.SafetyCheckDialog
import cmov.grupo16.aegis.feature_report.ui.ReportScreen
import cmov.grupo16.aegis.feature_scanner.ui.CameraScannerScreen
import cmov.grupo16.aegis.feature_scanner.ui.DetectionResultScreen
import cmov.grupo16.aegis.feature_scanner.ui.ScannerUiState
import cmov.grupo16.aegis.feature_scanner.ui.ScannerViewModel
import cmov.grupo16.aegis.feature_auth.ui.AuthViewModel
import cmov.grupo16.aegis.feature_auth.ui.LoginScreen
import cmov.grupo16.aegis.feature_auth.ui.RegisterScreen
import cmov.grupo16.aegis.feature_report.ui.ReportViewModel
import cmov.grupo16.aegis.feature_scanner.data.util.ImageUtils

private data class BottomNavItem(
    val route: String,
    val label: String,
    val icon: ImageVector
)

@Composable
fun AegisNavGraph(
    modifier: Modifier = Modifier,
    navController: NavHostController = rememberNavController()
) {
    val context = LocalContext.current
    val scannerViewModel: ScannerViewModel = viewModel(factory = ScannerViewModel.Factory)
    val mapViewModel: MapViewModel = viewModel(factory = MapViewModel.Factory)
    val mapUiState by mapViewModel.uiState.collectAsStateWithLifecycle()
    var pendingVillain by remember { mutableStateOf<Villain?>(null) }
    var pendingImageUrl by remember { mutableStateOf<String?>(null) }

    val jarvisViewModel: JarvisViewModel = viewModel(factory = JarvisViewModel.Factory)
    val jarvisUiState by jarvisViewModel.uiState.collectAsStateWithLifecycle()

    // campos opcionais preenchidos por comando de voz (ex.: "Report Ultron")
    var voiceReportType by remember { mutableStateOf<String?>(null) }
    var voiceReportDescription by remember { mutableStateOf<String?>(null) }

    fun clearPendingReportData() {
        pendingVillain = null
        pendingImageUrl = null
        voiceReportType = null
        voiceReportDescription = null
    }

    fun navigateToTab(route: String) {
        if (route == navController.currentDestination?.route) return

        if (route == ScreenRoutes.MAP) {
            val popped = navController.popBackStack(ScreenRoutes.MAP, inclusive = false)
            if (!popped) {
                navController.navigate(ScreenRoutes.MAP) { launchSingleTop = true }
            }
        } else {
            navController.navigate(route) {
                popUpTo(ScreenRoutes.MAP) { inclusive = false }
                launchSingleTop = true
            }
        }
    }

    val authViewModel: AuthViewModel = viewModel(
        factory = AuthViewModel.Factory
    )

    val authUiState by authViewModel.uiState.collectAsStateWithLifecycle()

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route

    LaunchedEffect(authUiState.isAuthenticated) {
        if (authUiState.isAuthenticated &&
            (currentRoute == ScreenRoutes.LOGIN || currentRoute == ScreenRoutes.REGISTER)
        ) {
            navController.navigate(ScreenRoutes.MAP) {
                popUpTo(ScreenRoutes.LOGIN) { inclusive = true }
                launchSingleTop = true
            }
        } else if (!authUiState.isAuthenticated &&
            currentRoute != null &&
            currentRoute != ScreenRoutes.LOGIN &&
            currentRoute != ScreenRoutes.REGISTER
        ) {
            navController.navigate(ScreenRoutes.LOGIN) {
                popUpTo(0) { inclusive = true }
                launchSingleTop = true
            }
        }
    }

    LaunchedEffect(Unit) {
        jarvisViewModel.commands.collect { command ->
            when (command.action) {
                JarvisAction.OPEN_SCANNER -> {
                    scannerViewModel.resetScanner()
                    navigateToTab(ScreenRoutes.SCANNER)
                }
                JarvisAction.OPEN_MAP -> {
                    navigateToTab(ScreenRoutes.MAP)
                }
                JarvisAction.OPEN_PROFILE -> {
                    navigateToTab(ScreenRoutes.PROFILE)
                }
                JarvisAction.OPEN_REPORT -> {
                    clearPendingReportData()
                    voiceReportType = command.reportType
                    voiceReportDescription = command.reportDescription
                    navigateToTab(ScreenRoutes.REPORT)
                }
                JarvisAction.EMERGENCY_REPORT -> {
                    mapViewModel.onUserNeedsHelp()
                }
                JarvisAction.MARK_RESOLVED -> {
                    mapViewModel.markNearestIncidentResolved()
                }
                JarvisAction.NEAREST_THREAT,
                JarvisAction.CHAT_ONLY -> Unit
            }
        }
    }

    // Voz proativa pelo ecossistema (Acelerómetro e Proximidade)
    LaunchedEffect(mapUiState.showSafetyCheck) {
        if (mapUiState.showSafetyCheck) {
            jarvisViewModel.announceProactively("Impact detected. Agent, are you okay?")
        }
    }

    LaunchedEffect(mapUiState.incidentToConfirm?.id) {
        mapUiState.incidentToConfirm?.let { incident ->
            jarvisViewModel.announceProactively(
                "Warning. Entering danger zone: ${incident.type}. Is the threat still active?"
            )
        }
    }

    val showBottomBar = currentRoute in listOf(
        ScreenRoutes.MAP,
        ScreenRoutes.SCANNER,
        ScreenRoutes.REPORT,
        ScreenRoutes.PROFILE
    )

    val navItems = listOf(
        BottomNavItem(ScreenRoutes.MAP, "MAP", Icons.Default.Map),
        BottomNavItem(ScreenRoutes.SCANNER, "SCANNER", Icons.Default.CameraAlt),
        BottomNavItem(ScreenRoutes.REPORT, "REPORT", Icons.Default.AddAlert),
        BottomNavItem(ScreenRoutes.PROFILE, "PROFILE", Icons.Default.Person)
    )

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color(0xFF090D16),
        bottomBar = {
            if (showBottomBar) {
                AegisBottomBar(
                    items = navItems,
                    currentRoute = currentRoute,
                    onItemClick = { item ->
                        if (item.route == ScreenRoutes.SCANNER) {
                            scannerViewModel.resetScanner()
                        }
                        if (item.route == ScreenRoutes.REPORT) {
                            clearPendingReportData()
                        }
                        navigateToTab(item.route)
                    }
                )
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = innerPadding.calculateBottomPadding())
        ) {
            NavHost(
                navController = navController,
                startDestination = if (authUiState.isAuthenticated) {
                    ScreenRoutes.MAP
                } else {
                    ScreenRoutes.LOGIN
                },
                modifier = Modifier.fillMaxSize()
            ) {
                // Login
                composable(ScreenRoutes.LOGIN) {
                    LoginScreen(
                        isLoading = authUiState.isLoading,
                        errorMessage = authUiState.errorMessage,
                        onLogin = { email, password ->
                            authViewModel.login(email, password)
                        },
                        onNavigateToRegister = {
                            authViewModel.clearError()
                            navController.navigate(ScreenRoutes.REGISTER)
                        }
                    )
                }

                // Register
                composable(ScreenRoutes.REGISTER) {
                    RegisterScreen(
                        isLoading = authUiState.isLoading,
                        errorMessage = authUiState.errorMessage,
                        onRegister = { email, password ->
                            authViewModel.register(email, password)
                        },
                        onNavigateToLogin = {
                            authViewModel.clearError()
                            navController.popBackStack()
                        }
                    )
                }

                // Map
                composable(ScreenRoutes.MAP) {
                    MapScreen(
                        viewModel = mapViewModel,
                        onOpenScanner = {
                            scannerViewModel.resetScanner()
                            navController.navigate(ScreenRoutes.SCANNER) {
                                launchSingleTop = true
                            }
                        },
                        onReportIncident = { _, _ ->
                            clearPendingReportData()
                            navController.navigate(ScreenRoutes.REPORT) {
                                launchSingleTop = true
                            }
                        }
                    )
                }

                // Camera Scanner
                composable(ScreenRoutes.SCANNER) {
                    val uiState by scannerViewModel.uiState.collectAsStateWithLifecycle()

                    LaunchedEffect(uiState) {
                        if (uiState is ScannerUiState.Success) {
                            navController.navigate(ScreenRoutes.RESULT) {
                                popUpTo(ScreenRoutes.SCANNER) { inclusive = true }
                            }
                        }
                    }

                    CameraScannerScreen(
                        uiState = uiState,
                        onImageCaptured = { bitmap, rotation ->
                            scannerViewModel.onImageCaptured(bitmap, rotation)
                        },
                        onCameraError = { error ->
                            scannerViewModel.onCameraError(error)
                        },
                        onRetry = {
                            scannerViewModel.resetScanner()
                        }
                    )
                }

                // Result screen
                composable(ScreenRoutes.RESULT) {
                    val uiState by scannerViewModel.uiState.collectAsStateWithLifecycle()

                    if (uiState is ScannerUiState.Success) {
                        val successState = uiState as ScannerUiState.Success
                        LaunchedEffect(successState.villain) {
                            jarvisViewModel.announceProactively(
                                "Target identified: ${successState.villain.name}. Threat level ${successState.villain.threatLevel} out of 5."
                            )
                        }
                        DetectionResultScreen(
                            villain = successState.villain,
                            capturedBitmap = successState.capturedBitmap,
                            onReportIncident = { villain ->
                                pendingVillain = villain
                                pendingImageUrl = villain.officialImageUrl?.takeIf { it.isNotBlank() }
                                    ?: ImageUtils.bitmapToBase64DataUrl(
                                        bitmap = successState.capturedBitmap,
                                        maxDimension = 256,
                                        jpegQuality = 65
                                    )
                                scannerViewModel.resetScanner()
                                navController.navigate(ScreenRoutes.REPORT) {
                                    popUpTo(ScreenRoutes.RESULT) { inclusive = true }
                                    launchSingleTop = true
                                }
                            },
                            onRetryScan = {
                                scannerViewModel.resetScanner()
                                navController.navigate(ScreenRoutes.SCANNER) {
                                    popUpTo(ScreenRoutes.RESULT) { inclusive = true }
                                }
                            }
                        )
                    }
                }

                // Incident Report
                composable(ScreenRoutes.REPORT) {
                    val reportViewModel: ReportViewModel = viewModel(
                        factory = ReportViewModel.Factory
                    )
                    val reportUiState by reportViewModel.uiState.collectAsStateWithLifecycle()
                    val mapState by mapViewModel.uiState.collectAsStateWithLifecycle()

                    ReportScreen(
                        latitude = mapState.userLocation?.latitude,
                        longitude = mapState.userLocation?.longitude,
                        initialIncidentType = pendingVillain?.name ?: voiceReportType.orEmpty(),
                        initialDescription = pendingVillain?.let {
                            "AI Scanner detection - Threat Level ${it.threatLevel}/5."
                        } ?: voiceReportDescription.orEmpty(),
                        onBack = {
                            clearPendingReportData()
                            navController.popBackStack()
                        },
                        onSubmit = { incidentType, description ->
                            reportViewModel.submitReport(
                                incidentType = incidentType,
                                description = description,
                                latitude = mapState.userLocation?.latitude,
                                longitude = mapState.userLocation?.longitude,
                                imageUrl = pendingImageUrl
                            )
                        }
                    )

                    LaunchedEffect(reportUiState.isSuccess) {
                        if (reportUiState.isSuccess) {
                            clearPendingReportData()
                            Toast.makeText(
                                context,
                                "Incident report submitted successfully!",
                                Toast.LENGTH_SHORT
                            ).show()

                            navController.popBackStack(
                                ScreenRoutes.MAP,
                                inclusive = false
                            )
                        }
                    }

                    LaunchedEffect(reportUiState.errorMessage) {
                        reportUiState.errorMessage?.let { error ->
                            Toast.makeText(
                                context,
                                error,
                                Toast.LENGTH_LONG
                            ).show()
                        }
                    }
                }
                // Profile & Settings
                composable(ScreenRoutes.PROFILE) {
                    ProfileScreen(
                        email = authUiState.currentUser?.email.orEmpty(),
                        uid = authUiState.currentUser?.uid.orEmpty(),
                        impactAlertsEnabled = mapUiState.impactDetectionEnabled,
                        onToggleImpact = { enabled -> mapViewModel.setImpactDetectionEnabled(enabled) },
                        proximityAlertsEnabled = mapUiState.proximityCheckEnabled,
                        onToggleProximity = { enabled -> mapViewModel.setProximityCheckEnabled(enabled) },
                        isVoiceEnabled = jarvisUiState.isVoiceEnabled,
                        onToggleVoice = { enabled -> jarvisViewModel.setVoiceEnabled(enabled) },
                        onLogout = {
                            clearPendingReportData()
                            jarvisViewModel.dismissHud()
                            authViewModel.logout()
                        }
                    )
                }
            }

            // A.E.G.I.S.
            if (authUiState.isAuthenticated && showBottomBar) {
                JarvisHudOverlay(
                    uiState = jarvisUiState,
                    onActivateVoice = {
                        val summary = buildAppContextSummary(currentRoute, mapUiState)
                        jarvisViewModel.startListening(summary)
                    },
                    onStopListening = { jarvisViewModel.stopListening() },
                    onDismiss = { jarvisViewModel.dismissHud() }
                )
            }
        }
    }

    // Alerta do acelerómetro ("Are you OK?"): aparece por cima de QUALQUER ecrã
    if (mapUiState.showSafetyCheck) {
        SafetyCheckDialog(
            onSafe = { mapViewModel.onUserSafe() },
            onNeedHelp = { mapViewModel.onUserNeedsHelp() }
        )
    }

    // Pergunta "O perigo ainda existe?" quando o utilizador está perto de uma zona
    mapUiState.incidentToConfirm?.let { incident ->
        IncidentStatusDialog(
            incident = incident,
            onAnswer = { status -> mapViewModel.onIncidentStatusAnswered(status) },
            onDismiss = { mapViewModel.onIncidentConfirmDismissed() }
        )
    }
}

@Composable
private fun AegisBottomBar(
    items: List<BottomNavItem>,
    currentRoute: String?,
    onItemClick: (BottomNavItem) -> Unit
) {
    val hudSurface = Color(0xFF0F172A)
    val hudCyan = Color(0xFF00E5FF)
    val hudBorder = Color(0xFF38BDF8)

    Column {
        HorizontalDivider(
            thickness = 1.dp,
            color = hudBorder.copy(alpha = 0.4f)
        )
        NavigationBar(
            containerColor = hudSurface,
            tonalElevation = 0.dp
        ) {
            items.forEach { item ->
                val selected = currentRoute == item.route
                NavigationBarItem(
                    selected = selected,
                    onClick = { onItemClick(item) },
                    icon = {
                        Icon(
                            imageVector = item.icon,
                            contentDescription = item.label
                        )
                    },
                    label = {
                        Text(
                            text = item.label,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp
                        )
                    },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = hudCyan,
                        selectedTextColor = hudCyan,
                        indicatorColor = hudCyan.copy(alpha = 0.15f),
                        unselectedIconColor = Color(0xFF94A3B8),
                        unselectedTextColor = Color(0xFF94A3B8)
                    )
                )
            }
        }
    }
}
private fun buildAppContextSummary(
    currentRoute: String?,
    mapUiState: MapUiState
): String {
    val activeIncidents = mapUiState.incidents.filter { it.status != IncidentStatus.RESOLVED }
    val userLoc = mapUiState.userLocation

    val gpsInfo = if (userLoc != null) {
        "GPS active (lat=${"%.4f".format(userLoc.latitude)}, lng=${"%.4f".format(userLoc.longitude)})"
    } else {
        "GPS unavailable"
    }

    val nearestInfo = if (userLoc != null && activeIncidents.isNotEmpty()) {
        val nearest = activeIncidents.minByOrNull { distanceInMeters(userLoc, it) }!!
        val distMeters = distanceInMeters(userLoc, nearest).toInt()
        "Nearest active threat: ${nearest.type} (${nearest.status}) at ${distMeters}m. Total active threats: ${activeIncidents.size}."
    } else if (activeIncidents.isNotEmpty()) {
        "Total active threats: ${activeIncidents.size} (distance unknown without GPS)."
    } else {
        "No active threats reported nearby."
    }

    return "Current screen: ${currentRoute ?: "unknown"}. $gpsInfo. $nearestInfo"
}