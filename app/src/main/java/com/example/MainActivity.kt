package com.example

import android.Manifest
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.graphics.Color as AndroidColor
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.SatelliteAlt
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.SatelliteAlt
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.app.configureAppCheck
import com.example.auth.AuthSessionState
import com.example.auth.AuthUserProfile
import com.example.model.AppModule
import com.example.model.ConnectivityMode
import com.example.model.PdfExportState
import com.example.model.SoilUiState
import com.example.model.WeatherUiState
import com.example.notifications.ClimateAlertScheduler
import com.example.notifications.ClimateNotificationHelper
import com.example.pdf.DiagnosisPdfReportGenerator
import com.example.ui.camera.CropCameraScreen
import com.example.ui.components.BrandAvatarBadge
import com.example.ui.components.BrandCustomizationDialog
import com.example.ui.components.ConnectivityModeSwitchPill
import com.example.ui.components.PdfExportDialog
import com.example.ui.components.UserAvatarCircle
import com.example.ui.components.UserProfileSheet
import com.example.ui.screens.ClimateScreen
import com.example.ui.screens.DiagnosisResultScreen
import com.example.ui.screens.DiagnosisScreen
import com.example.ui.screens.LocationSelectionScreen
import com.example.ui.screens.LoginScreen
import com.example.ui.screens.NotebookScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.SoilConservationScreen
import com.example.ui.screens.SplashScreen
import com.example.ui.theme.BlancoPuro
import com.example.ui.theme.DoradoAltiplano
import com.example.ui.theme.JarkaYapuTheme
import com.example.ui.theme.VerdeBosqueAndino
import com.example.ui.theme.VerdeHojaCultivo
import com.example.ui.theme.VerdeMentaSuave
import com.example.viewmodel.AppEntryDestination
import com.example.viewmodel.AuthViewModel
import com.example.viewmodel.JarkaYapuViewModel
import com.example.viewmodel.LocationViewModel
import com.example.viewmodel.SoilViewModel
import com.example.viewmodel.WeatherViewModel

class MainActivity : ComponentActivity() {

    private var pendingModuleFromNotification by mutableStateOf<String?>(null)
    private var pendingProvinceFromNotification by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configurar Firebase App Check antes de setContent o ViewModels
        configureAppCheck(this, intent)

        // Inicializar canal de notificaciones críticas de clima y monitoreo en segundo plano
        ClimateNotificationHelper.ensureNotificationChannel(this)
        ClimateAlertScheduler.syncSchedule(this)
        consumeNotificationIntent(intent)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT)
        )
        setContent {
            JarkaYapuTheme(darkTheme = false) {
                JarkaYapuEntryRoot(
                    pendingRoute = pendingModuleFromNotification,
                    pendingProvinceId = pendingProvinceFromNotification,
                    onConsumeNotificationLaunch = {
                        pendingModuleFromNotification = null
                        pendingProvinceFromNotification = null
                    }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        consumeNotificationIntent(intent)
    }

    private fun consumeNotificationIntent(intent: Intent?) {
        val route = intent?.getStringExtra(ClimateNotificationHelper.EXTRA_OPEN_MODULE)
        val provinceId = intent?.getStringExtra(ClimateNotificationHelper.EXTRA_PROVINCE_ID)
        if (!route.isNullOrBlank()) {
            pendingModuleFromNotification = route
        }
        if (!provinceId.isNullOrBlank()) {
            pendingProvinceFromNotification = provinceId
        }
    }
}

private const val ROUTE_LOCATION_SELECTION = "ubicacion"

@Composable
fun JarkaYapuEntryRoot(
    authViewModel: AuthViewModel = viewModel(),
    pendingRoute: String? = null,
    pendingProvinceId: String? = null,
    onConsumeNotificationLaunch: () -> Unit = {}
) {
    val context = LocalContext.current
    val view = LocalView.current
    val activity = context as? Activity
    val entryDestination by authViewModel.entryDestination.collectAsStateWithLifecycle()
    val sessionState by authViewModel.sessionState.collectAsStateWithLifecycle()
    val authUiState by authViewModel.authUiState.collectAsStateWithLifecycle()
    val showProfileSheet by authViewModel.showProfileSheet.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        authViewModel.initializeEntry(activity)
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    androidx.compose.runtime.DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                authViewModel.refreshConnectivityBanner()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Contraste claro/oscuro de íconos en barra de estado según pantalla activa
    val useDarkStatusIcons = entryDestination == AppEntryDestination.ONBOARDING
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = useDarkStatusIcons
            }
        }
    }

    when (entryDestination) {
        AppEntryDestination.SPLASH -> SplashScreen()
        AppEntryDestination.LOGIN -> LoginScreen(
            authUiState = authUiState,
            onContinueWithGoogle = {
                if (activity != null) {
                    authViewModel.signInWithGoogle(activity)
                }
            }
        )
        AppEntryDestination.ONBOARDING -> OnboardingScreen(
            onFinishOnboarding = { authViewModel.completeOnboarding() }
        )
        AppEntryDestination.MAIN -> {
            val authenticatedUser = (sessionState as? AuthSessionState.Authenticated)?.user
            JarkaYapuApp(
                currentUser = authenticatedUser,
                showProfileSheet = showProfileSheet,
                onOpenProfileSheet = { authViewModel.openProfileSheet() },
                onDismissProfileSheet = { authViewModel.dismissProfileSheet() },
                onReplayOnboarding = { authViewModel.replayOnboarding() },
                onSignOut = { authViewModel.signOut() },
                pendingRoute = pendingRoute,
                pendingProvinceId = pendingProvinceId,
                onConsumeNotificationLaunch = onConsumeNotificationLaunch
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun JarkaYapuApp(
    viewModel: JarkaYapuViewModel = viewModel(),
    locationViewModel: LocationViewModel = viewModel(),
    weatherViewModel: WeatherViewModel = viewModel(),
    soilViewModel: SoilViewModel = viewModel(),
    currentUser: AuthUserProfile? = null,
    showProfileSheet: Boolean = false,
    onOpenProfileSheet: () -> Unit = {},
    onDismissProfileSheet: () -> Unit = {},
    onReplayOnboarding: () -> Unit = {},
    onSignOut: () -> Unit = {},
    pendingRoute: String? = null,
    pendingProvinceId: String? = null,
    onConsumeNotificationLaunch: () -> Unit = {}
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: AppModule.DIAGNOSTICO.route

    val activeLocation by viewModel.activeLocation.collectAsStateWithLifecycle()
    val autoLocationStatus by locationViewModel.autoLocationStatus.collectAsStateWithLifecycle()
    val hasPromptedAutoLocation by locationViewModel.hasPromptedAutoLocation.collectAsStateWithLifecycle()
    val locationFormState by locationViewModel.formState.collectAsStateWithLifecycle()
    val filteredCommunities by locationViewModel.filteredCommunities.collectAsStateWithLifecycle()
    val savedLocations by locationViewModel.savedLocations.collectAsStateWithLifecycle()

    val weatherUiState by weatherViewModel.weatherUiState.collectAsStateWithLifecycle()
    val selectedCropProfile by weatherViewModel.selectedCropProfile.collectAsStateWithLifecycle()
    val crossClimateAlertSummary by weatherViewModel.crossClimateAlertSummary.collectAsStateWithLifecycle()
    val weatherExploreSelection by weatherViewModel.exploreSelection.collectAsStateWithLifecycle()
    val weatherExploredLocation by weatherViewModel.exploredLocation.collectAsStateWithLifecycle()
    val exploredWeatherState by weatherViewModel.exploredWeatherState.collectAsStateWithLifecycle()

    val soilUiState by soilViewModel.soilUiState.collectAsStateWithLifecycle()
    val selectedSoilPeriod by soilViewModel.selectedPeriod.collectAsStateWithLifecycle()
    val soilConsultationContext by soilViewModel.consultationContext.collectAsStateWithLifecycle()
    val soilExploreSelection by soilViewModel.exploreSelection.collectAsStateWithLifecycle()
    val soilExploredLocation by soilViewModel.exploredLocation.collectAsStateWithLifecycle()
    val exploredSoilState by soilViewModel.exploredSoilState.collectAsStateWithLifecycle()

    val connectivityMode by viewModel.connectivityMode.collectAsStateWithLifecycle()
    LaunchedEffect(connectivityMode) {
        weatherViewModel.syncConnectivityMode(connectivityMode)
        soilViewModel.syncConnectivityMode(connectivityMode)
    }

    val selectedMunicipality by viewModel.selectedMunicipality.collectAsStateWithLifecycle()
    val diagnosisInputTab by viewModel.diagnosisInputTab.collectAsStateWithLifecycle()
    val selectedCropFilter by viewModel.selectedCropFilter.collectAsStateWithLifecycle()
    val selectedSymptomTag by viewModel.selectedSymptomTag.collectAsStateWithLifecycle()
    val filteredDiagnoses by viewModel.filteredLocalDiagnoses.collectAsStateWithLifecycle()
    val activeDiagnosis by viewModel.activeDiagnosis.collectAsStateWithLifecycle()
    val selectedPhotoUri by viewModel.selectedPhotoUri.collectAsStateWithLifecycle()
    val isCameraOpen by viewModel.isCameraOpen.collectAsStateWithLifecycle()
    val farmerNote by viewModel.farmerNote.collectAsStateWithLifecycle()
    val scanUiState by viewModel.scanUiState.collectAsStateWithLifecycle()
    val savedDiagnoses by viewModel.savedDiagnoses.collectAsStateWithLifecycle()
    val costEntries by viewModel.costEntries.collectAsStateWithLifecycle()
    val totalCostBs by viewModel.totalCostBs.collectAsStateWithLifecycle()
    val creatorCredit by viewModel.creatorCredit.collectAsStateWithLifecycle()
    val customLogoPath by viewModel.customLogoPath.collectAsStateWithLifecycle()
    val snackbarMessage by viewModel.snackbarMessage.collectAsStateWithLifecycle()
    val pdfExportState by viewModel.pdfExportState.collectAsStateWithLifecycle()
    val selectedDepartment by viewModel.selectedDepartment.collectAsStateWithLifecycle()
    val selectedProvince by viewModel.selectedProvince.collectAsStateWithLifecycle()
    val climateAlertsEnabled by viewModel.climateAlertsEnabled.collectAsStateWithLifecycle()
    val lastClimateAlertStatus by viewModel.lastClimateAlertStatus.collectAsStateWithLifecycle()

    val openLocationSelector: () -> Unit = {
        viewModel.closeDiagnosisResult()
        locationViewModel.syncFormWithLocation(activeLocation)
        navController.navigate(ROUTE_LOCATION_SELECTION) {
            launchSingleTop = true
        }
    }

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val snackbarHostState = remember { SnackbarHostState() }
    var showBrandDialog by remember { mutableStateOf(false) }
    var hasNotificationPermission by remember {
        mutableStateOf(ClimateNotificationHelper.hasNotificationPermission(context))
    }

    val globalLocationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val granted = permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            permissions[Manifest.permission.ACCESS_COARSE_LOCATION] == true ||
            locationViewModel.hasLocationPermission()
        if (granted) {
            locationViewModel.tryAutoDetectGlobalLocation(forceRefresh = true)
        } else {
            locationViewModel.markAutoLocationPermissionDenied()
        }
    }

    val refreshGpsAction: () -> Unit = {
        if (locationViewModel.hasLocationPermission()) {
            locationViewModel.tryAutoDetectGlobalLocation(forceRefresh = true)
        } else {
            locationViewModel.markAutoLocationPrompted()
            globalLocationPermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
        }
    }

    LaunchedEffect(hasPromptedAutoLocation) {
        if (locationViewModel.hasLocationPermission()) {
            locationViewModel.tryAutoDetectGlobalLocation(forceRefresh = false)
        } else if (hasPromptedAutoLocation == false) {
            locationViewModel.markAutoLocationPrompted()
            globalLocationPermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
        } else if (hasPromptedAutoLocation == true) {
            locationViewModel.markAutoLocationPermissionDenied()
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotificationPermission = ClimateNotificationHelper.hasNotificationPermission(context) || granted
        viewModel.onNotificationPermissionResult(hasNotificationPermission)
    }

    val requestNotificationPermissionAction = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            hasNotificationPermission = ClimateNotificationHelper.hasNotificationPermission(context)
            viewModel.onNotificationPermissionResult(hasNotificationPermission)
        }
    }

    androidx.compose.runtime.DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasNotificationPermission = ClimateNotificationHelper.hasNotificationPermission(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(pendingRoute, pendingProvinceId) {
        if (!pendingProvinceId.isNullOrBlank()) {
            viewModel.activateProvinceFromNotification(pendingProvinceId)
        }
        if (!pendingRoute.isNullOrBlank()) {
            viewModel.closeDiagnosisResult()
            navController.navigate(pendingRoute) {
                popUpTo(navController.graph.findStartDestination().id) {
                    saveState = true
                }
                launchSingleTop = true
                restoreState = true
            }
            onConsumeNotificationLaunch()
        }
    }

    val createPdfDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { targetUri ->
        if (targetUri != null) {
            viewModel.exportCurrentPdfToUri(targetUri)
        } else {
            viewModel.notifyMessage("Guardado de PDF cancelado.")
        }
    }

    LaunchedEffect(snackbarMessage) {
        val msg = snackbarMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.consumeSnackbar()
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavigationRail = maxWidth >= 680.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing.only(
                WindowInsetsSides.Horizontal + WindowInsetsSides.Top
            ),
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = VerdeBosqueAndino,
                        titleContentColor = BlancoPuro
                    ),
                    title = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            BrandAvatarBadge(
                                customLogoPath = customLogoPath,
                                onClick = { showBrandDialog = true }
                            )
                            Column(modifier = Modifier.weight(1f, fill = false)) {
                                Text(
                                    text = "Jark'a Yapu",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = BlancoPuro,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.clickable { showBrandDialog = true }
                                )
                                Surface(
                                    onClick = openLocationSelector,
                                    color = VerdeHojaCultivo.copy(alpha = 0.65f),
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier
                                        .heightIn(min = 28.dp)
                                        .testTag("topbar_location_button")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.LocationOn,
                                            contentDescription = "Cambiar ubicación agrícola",
                                            tint = DoradoAltiplano,
                                            modifier = Modifier.size(12.dp)
                                        )
                                        Text(
                                            text = activeLocation.shortLabel(),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = VerdeMentaSuave,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    },
                    actions = {
                        ConnectivityModeSwitchPill(
                            mode = connectivityMode,
                            onToggle = { viewModel.toggleConnectivityMode() },
                            modifier = Modifier.padding(end = if (currentUser != null) 4.dp else 8.dp)
                        )
                        if (currentUser != null) {
                            IconButton(
                                onClick = onOpenProfileSheet,
                                modifier = Modifier
                                    .size(48.dp)
                                    .padding(end = 4.dp)
                                    .testTag("topbar_profile_button")
                            ) {
                                UserAvatarCircle(
                                    photoUrl = currentUser.photoUrl,
                                    displayName = currentUser.displayName,
                                    sizeDp = 34
                                )
                            }
                        }
                    }
                )
            },
            bottomBar = {
                if (!useNavigationRail && activeDiagnosis == null && currentRoute != ROUTE_LOCATION_SELECTION) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        AppModule.entries.forEach { module ->
                            val selected = currentRoute == module.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    navController.navigate(module.route) {
                                        popUpTo(navController.graph.findStartDestination().id) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = {
                                    Icon(
                                        imageVector = moduleIcon(module, selected),
                                        contentDescription = module.title
                                    )
                                },
                                label = {
                                    Text(
                                        text = module.title,
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = VerdeBosqueAndino,
                                    selectedTextColor = VerdeBosqueAndino,
                                    indicatorColor = VerdeMentaSuave,
                                    unselectedIconColor = VerdeHojaCultivo,
                                    unselectedTextColor = VerdeHojaCultivo
                                ),
                                modifier = Modifier.testTag("nav_${module.route}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useNavigationRail && activeDiagnosis == null && currentRoute != ROUTE_LOCATION_SELECTION) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        AppModule.entries.forEach { module ->
                            val selected = currentRoute == module.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = {
                                    navController.navigate(module.route) {
                                        popUpTo(navController.graph.findStartDestination().id) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = {
                                    Icon(
                                        imageVector = moduleIcon(module, selected),
                                        contentDescription = module.title
                                    )
                                },
                                label = { Text(module.title) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = VerdeBosqueAndino,
                                    selectedTextColor = VerdeBosqueAndino,
                                    indicatorColor = VerdeMentaSuave
                                )
                            )
                        }
                    }
                }

                Box(modifier = Modifier.fillMaxSize()) {
                    val diagnosisDetail = activeDiagnosis
                    if (diagnosisDetail != null) {
                        DiagnosisResultScreen(
                            diagnosis = diagnosisDetail,
                            municipality = activeLocation.legacyMunicipalityOrNull() ?: selectedMunicipality,
                            climate = viewModel.getClimateOrNull(activeLocation),
                            activeLocation = activeLocation,
                            realCrossClimateAlert = crossClimateAlertSummary,
                            onBack = { viewModel.closeDiagnosisResult() },
                            onSaveToParcela = { parcelaName ->
                                viewModel.saveDiagnosisToParcela(
                                    result = diagnosisDetail,
                                    parcelaName = parcelaName,
                                    overrideCrossClimateAlert = crossClimateAlertSummary
                                )
                            },
                            onSaveExpense = { parcela, crop, title, inputName, inputCost, days, rate, notes ->
                                viewModel.addCostEntry(
                                    parcelaName = parcela,
                                    cropName = crop,
                                    diagnosisTitle = title,
                                    inputName = inputName,
                                    inputCostBs = inputCost,
                                    laborDays = days,
                                    laborDailyRateBs = rate,
                                    notes = notes
                                )
                            },
                            onGeneratePdf = { diagnosisModel ->
                                viewModel.generatePdfReport(diagnosisModel)
                            }
                        )
                    } else {
                        NavHost(
                            navController = navController,
                            startDestination = AppModule.DIAGNOSTICO.route
                        ) {
                            composable(AppModule.DIAGNOSTICO.route) {
                                DiagnosisScreen(
                                    connectivityMode = connectivityMode,
                                    selectedMunicipality = selectedMunicipality,
                                    selectedInputTab = diagnosisInputTab,
                                    selectedCropFilter = selectedCropFilter,
                                    selectedSymptomTag = selectedSymptomTag,
                                    filteredDiagnoses = filteredDiagnoses,
                                    selectedPhotoUri = selectedPhotoUri,
                                    farmerNote = farmerNote,
                                    scanUiState = scanUiState,
                                    onSelectInputTab = { viewModel.setDiagnosisInputTab(it) },
                                    onSelectCropFilter = { viewModel.selectCropFilter(it) },
                                    onSelectSymptomTag = { viewModel.selectSymptomTag(it) },
                                    onClearFilters = { viewModel.clearLocalFilters() },
                                    onOpenDiagnosis = { viewModel.openDiagnosis(it) },
                                    onEnableOnlineMode = {
                                        viewModel.setConnectivityMode(ConnectivityMode.ONLINE_NUBE)
                                    },
                                    onOpenCamera = { viewModel.openCameraX() },
                                    onPhotoSelected = { viewModel.setSelectedPhoto(it) },
                                    onFarmerNoteChange = { viewModel.updateFarmerNote(it) },
                                    onAnalyzePhoto = { viewModel.analyzeSelectedPhotoWithAi() },
                                    onSaveAiToParcela = { result ->
                                        viewModel.saveDiagnosisToParcela(
                                            result = result,
                                            parcelaName = activeLocation.parcelaName.ifBlank {
                                                "Parcela ${activeLocation.municipalityName}"
                                            },
                                            overrideCrossClimateAlert = crossClimateAlertSummary
                                        )
                                    },
                                    onGenerateAiPdf = { result ->
                                        viewModel.generatePdfFromResult(
                                            result = result,
                                            overrideCrossClimateAlert = crossClimateAlertSummary
                                        )
                                    },
                                    activeLocation = activeLocation,
                                    onChangeLocation = openLocationSelector,
                                    realCrossClimateAlert = crossClimateAlertSummary,
                                    autoLocationStatus = autoLocationStatus,
                                    onRefreshGps = refreshGpsAction
                                )
                            }

                            composable(AppModule.CLIMA.route) {
                                ClimateScreen(
                                    weatherUiState = weatherUiState,
                                    activeLocation = activeLocation,
                                    selectedDepartment = selectedDepartment,
                                    selectedProvince = selectedProvince,
                                    selectedCropProfile = selectedCropProfile,
                                    connectivityMode = connectivityMode,
                                    climateAlertsEnabled = climateAlertsEnabled,
                                    hasNotificationPermission = hasNotificationPermission,
                                    lastAlertStatus = lastClimateAlertStatus,
                                    onSelectDepartment = { viewModel.selectBoliviaDepartment(it) },
                                    onSelectProvince = { viewModel.selectBoliviaProvince(it) },
                                    onSelectCropProfile = { weatherViewModel.selectCropProfile(it) },
                                    onRefreshWeather = { weatherViewModel.refreshWeather() },
                                    onChangeLocation = openLocationSelector,
                                    onToggleClimateAlerts = { enabled ->
                                        viewModel.setClimateAlertsEnabled(enabled)
                                        if (enabled && !hasNotificationPermission) {
                                            requestNotificationPermissionAction()
                                        }
                                    },
                                    onRequestNotificationPermission = requestNotificationPermissionAction,
                                    onTestClimateAlert = {
                                        if (!hasNotificationPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                            requestNotificationPermissionAction()
                                        } else {
                                            val currentForecast = when (val ws = weatherUiState) {
                                                is WeatherUiState.Success -> ws.forecast
                                                is WeatherUiState.Cached -> ws.forecast
                                                else -> null
                                            }
                                            val currentSoil = when (val ss = soilUiState) {
                                                is SoilUiState.Success -> ss.series
                                                is SoilUiState.Cached -> ss.series
                                                else -> null
                                            }
                                            viewModel.evaluateOrTestCriticalAlert(
                                                activeForecast = currentForecast,
                                                activeSoil = currentSoil
                                            )
                                        }
                                    },
                                    autoLocationStatus = autoLocationStatus,
                                    onRefreshGps = refreshGpsAction,
                                    territorialCatalog = weatherViewModel.catalog,
                                    exploreSelection = weatherExploreSelection,
                                    exploredLocation = weatherExploredLocation,
                                    exploredWeatherState = exploredWeatherState,
                                    onSelectExploreDepartment = { weatherViewModel.selectExploreDepartment(it) },
                                    onSelectExploreProvince = { weatherViewModel.selectExploreProvince(it) },
                                    onSelectExploreMunicipality = { weatherViewModel.selectExploreMunicipality(it) },
                                    onConsultExploredWeather = { weatherViewModel.consultExploredWeather() },
                                    onClearExploredWeather = { weatherViewModel.clearExploredWeather() },
                                    onAdoptExploredLocation = {
                                        weatherViewModel.adoptExploredAsActiveLocation { adopted ->
                                            viewModel.notifyMessage(
                                                "Ubicación activa cambiada a ${adopted.municipalityName}, ${adopted.departmentName}"
                                            )
                                        }
                                    }
                                )
                            }

                            composable(AppModule.SUELOS.route) {
                                SoilConservationScreen(
                                    soilUiState = soilUiState,
                                    activeLocation = activeLocation,
                                    selectedDepartment = selectedDepartment,
                                    selectedProvince = selectedProvince,
                                    selectedPeriod = selectedSoilPeriod,
                                    consultationContext = soilConsultationContext,
                                    connectivityMode = connectivityMode,
                                    openMeteoCrossSummary = crossClimateAlertSummary,
                                    onSelectDepartment = { viewModel.selectBoliviaDepartment(it) },
                                    onSelectProvince = { viewModel.selectBoliviaProvince(it) },
                                    onSelectPeriod = { soilViewModel.selectPeriod(it) },
                                    onSelectCrop = { soilViewModel.updateCrop(it) },
                                    onSelectStage = { soilViewModel.updatePhenologicalStage(it) },
                                    onSelectSlope = { soilViewModel.updateSlopeLevel(it) },
                                    onObservationChange = { soilViewModel.updateFarmerObservation(it) },
                                    onRefreshSoil = { soilViewModel.refreshSoilSeries() },
                                    onChangeLocation = openLocationSelector,
                                    autoLocationStatus = autoLocationStatus,
                                    onRefreshGps = refreshGpsAction,
                                    territorialCatalog = soilViewModel.catalog,
                                    exploreSelection = soilExploreSelection,
                                    exploredLocation = soilExploredLocation,
                                    exploredSoilState = exploredSoilState,
                                    onSelectExploreDepartment = { soilViewModel.selectExploreDepartment(it) },
                                    onSelectExploreProvince = { soilViewModel.selectExploreProvince(it) },
                                    onSelectExploreMunicipality = { soilViewModel.selectExploreMunicipality(it) },
                                    onConsultExploredSoil = { soilViewModel.consultExploredSoil() },
                                    onClearExploredSoil = { soilViewModel.clearExploredSoil() },
                                    onAdoptExploredLocation = {
                                        soilViewModel.adoptExploredAsActiveLocation { adopted ->
                                            viewModel.notifyMessage(
                                                "Ubicación activa cambiada a ${adopted.municipalityName}, ${adopted.departmentName}"
                                            )
                                        }
                                    }
                                )
                            }

                            composable(AppModule.CUADERNO.route) {
                                NotebookScreen(
                                    selectedMunicipality = selectedMunicipality,
                                    savedDiagnoses = savedDiagnoses,
                                    costEntries = costEntries,
                                    totalCostBs = totalCostBs,
                                    onOpenSavedDiagnosis = { viewModel.openSavedDiagnosis(it) },
                                    onDeleteSavedDiagnosis = { viewModel.deleteSavedDiagnosis(it) },
                                    onGenerateSavedPdf = { viewModel.generatePdfReport(it) },
                                    onAddCostEntry = { parcela, crop, title, inputName, inputCost, days, rate, notes ->
                                        viewModel.addCostEntry(
                                            parcelaName = parcela,
                                            cropName = crop,
                                            diagnosisTitle = title,
                                            inputName = inputName,
                                            inputCostBs = inputCost,
                                            laborDays = days,
                                            laborDailyRateBs = rate,
                                            notes = notes
                                        )
                                    },
                                    onDeleteCostEntry = { viewModel.deleteCostEntry(it) },
                                    activeLocation = activeLocation,
                                    onChangeLocation = openLocationSelector,
                                    autoLocationStatus = autoLocationStatus,
                                    onRefreshGps = refreshGpsAction
                                )
                            }

                            composable(ROUTE_LOCATION_SELECTION) {
                                LocationSelectionScreen(
                                    catalog = locationViewModel.catalog,
                                    formState = locationFormState,
                                    filteredCommunities = filteredCommunities,
                                    savedLocations = savedLocations,
                                    activeLocation = activeLocation,
                                    hasLocationPermission = { locationViewModel.hasLocationPermission() },
                                    onBack = { navController.popBackStack() },
                                    onSelectDepartment = { locationViewModel.onSelectDepartment(it) },
                                    onSelectProvince = { locationViewModel.onSelectProvince(it) },
                                    onSelectMunicipality = { locationViewModel.onSelectMunicipality(it) },
                                    onCommunitySearchQueryChange = { locationViewModel.onCommunitySearchQueryChange(it) },
                                    onSelectCommunity = { locationViewModel.onSelectCommunity(it) },
                                    onRegisterManualCommunity = { name, lat, lon, useGps ->
                                        locationViewModel.registerManualCommunity(name, lat, lon, useGps)
                                    },
                                    onParcelaNameChange = { locationViewModel.onParcelaNameChange(it) },
                                    onLatitudeChange = { locationViewModel.onLatitudeInputChange(it) },
                                    onLongitudeChange = { locationViewModel.onLongitudeInputChange(it) },
                                    onAltitudeChange = { locationViewModel.onAltitudeInputChange(it) },
                                    onToggleFormFavorite = { locationViewModel.onToggleFormFavorite() },
                                    onRequestGpsLocation = { locationViewModel.captureDeviceGpsLocation() },
                                    onLocationPermissionDenied = { locationViewModel.onLocationPermissionDenied() },
                                    onSaveLocation = {
                                        locationViewModel.saveActiveLocation { saved ->
                                            viewModel.notifyMessage(
                                                "Ubicación activa: ${saved.parcelaName} (${saved.municipalityName}, ${saved.departmentName})"
                                            )
                                            navController.popBackStack()
                                        }
                                    },
                                    onActivateSavedLocation = { loc ->
                                        locationViewModel.activateSavedLocation(loc) { activated ->
                                            viewModel.notifyMessage(
                                                "Ubicación activada: ${activated.parcelaName} (${activated.municipalityName})"
                                            )
                                            navController.popBackStack()
                                        }
                                    },
                                    onToggleSavedFavorite = { locationViewModel.toggleFavorite(it) },
                                    onDeleteSavedLocation = { locationViewModel.deleteSavedLocation(it) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showBrandDialog) {
        BrandCustomizationDialog(
            currentCredit = creatorCredit,
            customLogoPath = customLogoPath,
            onUpdateCredit = { viewModel.updateCreatorCredit(it) },
            onPickCustomLogo = { viewModel.updateCustomLogo(it) },
            onResetLogo = { viewModel.resetCustomLogo() },
            onDismiss = { showBrandDialog = false }
        )
    }

    if (showProfileSheet && currentUser != null) {
        UserProfileSheet(
            user = currentUser,
            activeLocation = activeLocation,
            onReplayOnboarding = onReplayOnboarding,
            onOpenBrandCustomization = {
                onDismissProfileSheet()
                showBrandDialog = true
            },
            onSignOut = onSignOut,
            onDismiss = onDismissProfileSheet
        )
    }

    if (isCameraOpen) {
        CropCameraScreen(
            municipality = selectedMunicipality,
            activeLocation = activeLocation,
            onClose = { viewModel.closeCameraX() },
            onPhotoCaptured = { captured, analyzeImmediately ->
                viewModel.onCameraXPhotoCaptured(
                    uri = captured.uri,
                    bitmap = captured.bitmap,
                    analyzeImmediately = analyzeImmediately
                )
            }
        )
    }

    if (pdfExportState !is PdfExportState.Idle) {
        PdfExportDialog(
            state = pdfExportState,
            onSaveToPhone = {
                viewModel.saveCurrentPdfToDevice { suggestedName ->
                    createPdfDocumentLauncher.launch(suggestedName)
                }
            },
            onSharePdf = {
                val ready = pdfExportState as? PdfExportState.Ready
                if (ready != null) {
                    val shareIntent = DiagnosisPdfReportGenerator.buildSharePdfIntent(
                        context = context,
                        shareUriString = ready.shareUriString,
                        cropTitle = ready.cropTitle,
                        problemTitle = ready.problemTitle
                    )
                    try {
                        context.startActivity(shareIntent)
                    } catch (_: Exception) {
                        viewModel.notifyMessage("No hay aplicaciones disponibles para compartir archivos PDF.")
                    }
                }
            },
            onOpenPdf = {
                val ready = pdfExportState as? PdfExportState.Ready
                if (ready != null) {
                    val openIntent = DiagnosisPdfReportGenerator.buildOpenPdfIntent(
                        context = context,
                        shareUriString = ready.shareUriString
                    )
                    try {
                        context.startActivity(openIntent)
                    } catch (_: ActivityNotFoundException) {
                        viewModel.notifyMessage("No se encontró un lector PDF instalado. Puedes guardarlo o compartirlo.")
                    } catch (_: Exception) {
                        viewModel.notifyMessage("No se pudo abrir el visor PDF en este teléfono.")
                    }
                }
            },
            onDismiss = { viewModel.dismissPdfExportDialog() }
        )
    }
}

private fun moduleIcon(module: AppModule, selected: Boolean) = when (module) {
    AppModule.DIAGNOSTICO -> if (selected) Icons.Filled.BugReport else Icons.Outlined.BugReport
    AppModule.CLIMA -> if (selected) Icons.Filled.WbSunny else Icons.Outlined.WbSunny
    AppModule.SUELOS -> if (selected) Icons.Filled.SatelliteAlt else Icons.Outlined.SatelliteAlt
    AppModule.CUADERNO -> if (selected) Icons.Filled.MenuBook else Icons.Outlined.MenuBook
}
