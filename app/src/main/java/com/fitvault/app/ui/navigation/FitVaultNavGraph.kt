package com.fitvault.app.ui.navigation

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Checkroom
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.fitvault.app.data.local.db.UserProfileEntity
import com.fitvault.app.data.remote.update.AvailableAppUpdate
import com.fitvault.app.di.AppContainer
import com.fitvault.app.ui.components.BrutalAppUpdateDialog
import com.fitvault.app.ui.components.BrutalBottomNavBar
import com.fitvault.app.ui.components.BrutalNavTab
import com.fitvault.app.ui.screens.calendar.CalendarLogScreen
import com.fitvault.app.ui.screens.calendar.CalendarLogViewModel
import com.fitvault.app.ui.screens.closet.CameraCaptureScreen
import com.fitvault.app.ui.screens.closet.ClosetScreen
import com.fitvault.app.ui.screens.closet.ClosetViewModel
import com.fitvault.app.ui.screens.closet.ItemDetailScreen
import com.fitvault.app.ui.screens.fit.FitScreen
import com.fitvault.app.ui.screens.fit.FitViewModel
import com.fitvault.app.ui.screens.onboarding.OnboardingScreen
import com.fitvault.app.ui.screens.onboarding.OnboardingViewModel
import com.fitvault.app.ui.screens.shop.ShopScreen
import com.fitvault.app.ui.screens.shop.ShopViewModel
import com.fitvault.app.ui.screens.studio.AppGuideScreen
import com.fitvault.app.ui.screens.studio.ProfileScreen
import com.fitvault.app.ui.screens.studio.ProfileViewModel
import com.fitvault.app.ui.screens.studio.SettingsScreen
import com.fitvault.app.ui.screens.studio.SettingsViewModel
import com.fitvault.app.ui.screens.studio.StudioScreen
import com.fitvault.app.ui.screens.studio.TripPackingScreen
import com.fitvault.app.ui.screens.studio.TripPackingViewModel
import com.fitvault.app.ui.theme.BrutalColors

private const val CAPTURED_URI_KEY = "captured_uri"
private const val CAPTURED_URIS_KEY = "captured_uris"

@Composable
fun FitVaultRoot(
    container: AppContainer,
    highlightedOutfitId: String?
) {
    val context = LocalContext.current
    val initialProfile by container.profileRepository.observeProfile()
        .collectAsStateWithLifecycle(initialValue = null as UserProfileEntity?)

    val profile = initialProfile
    if (profile == null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(BrutalColors.Cream)
        )
        return
    }

    val navController = rememberNavController()
    val startDestination = if (profile.onboardingCompleted) Routes.FIT else Routes.ONBOARDING

    val tabs = listOf(
        BrutalNavTab(Routes.FIT, "FIT", Icons.Default.AutoAwesome, BrutalColors.Lime),
        BrutalNavTab(Routes.CLOSET, "CLOSET", Icons.Default.Checkroom, BrutalColors.Yellow),
        BrutalNavTab(Routes.LOG, "LOG", Icons.Default.CalendarMonth, BrutalColors.Lilac),
        BrutalNavTab(Routes.STUDIO, "STUDIO", Icons.Default.Tune, BrutalColors.Coral)
    )
    val topLevelRoutes = tabs.map { it.route }.toSet()

    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    var availableUpdate by remember { mutableStateOf<AvailableAppUpdate?>(null) }

    LaunchedEffect(Unit) {
        availableUpdate = container.appUpdateChecker.checkForUpdate(force = false)
    }

    val pendingUpdate = availableUpdate
    if (pendingUpdate != null) {
        BrutalAppUpdateDialog(
            update = pendingUpdate,
            context = context,
            onDismiss = { availableUpdate = null }
        )
    }

    LaunchedEffect(highlightedOutfitId) {
        if (!highlightedOutfitId.isNullOrBlank()) {
            navController.navigate(Routes.FIT) {
                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
        }
    }

    Scaffold(
        containerColor = BrutalColors.Cream,
        bottomBar = {
            if (currentRoute in topLevelRoutes) {
                BrutalBottomNavBar(
                    tabs = tabs,
                    currentRoute = currentRoute,
                    onSelect = { tab ->
                        navController.navigate(tab.route) {
                            popUpTo(navController.graph.findStartDestination().id) {
                                saveState = true
                            }
                            launchSingleTop = true
                            restoreState = true
                        }
                    }
                )
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = startDestination,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            composable(Routes.ONBOARDING) { entry ->
                val vm: OnboardingViewModel = viewModel(
                    factory = OnboardingViewModel.Factory(container.profileRepository, container.analyticsManager)
                )
                val capturedUri by entry.savedStateHandle
                    .getStateFlow<String?>(CAPTURED_URI_KEY, null)
                    .collectAsStateWithLifecycle()
                LaunchedEffect(capturedUri) {
                    capturedUri?.let { uriStr ->
                        entry.savedStateHandle.remove<String>(CAPTURED_URI_KEY)
                        vm.addPhotos(listOf(Uri.parse(uriStr)))
                    }
                }
                val capturedUris by entry.savedStateHandle
                    .getStateFlow<List<String>>(CAPTURED_URIS_KEY, emptyList())
                    .collectAsStateWithLifecycle()
                LaunchedEffect(capturedUris) {
                    if (capturedUris.isNotEmpty()) {
                        entry.savedStateHandle.remove<List<String>>(CAPTURED_URIS_KEY)
                        vm.addPhotos(capturedUris.map { Uri.parse(it) })
                    }
                }
                OnboardingScreen(
                    viewModel = vm,
                    onOpenCamera = { navController.navigate(Routes.camera("profile")) },
                    onFinished = {
                        navController.navigate(Routes.FIT) {
                            popUpTo(Routes.ONBOARDING) { inclusive = true }
                        }
                    }
                )
            }

            composable(Routes.FIT) {
                val vm: FitViewModel = viewModel(
                    factory = FitViewModel.Factory(
                        container.stylistRepository,
                        container.closetRepository,
                        container.profileRepository,
                        container.calendarRepository,
                        container.weatherRepository,
                        container.filterEngine,
                        container.imageStorage,
                        container.analyticsManager
                    )
                )
                FitScreen(
                    viewModel = vm,
                    proManager = container.proManager,
                    highlightedOutfitId = highlightedOutfitId,
                    onGoToCloset = {
                        navController.navigate(Routes.CLOSET) {
                            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                    onGoToLog = {
                        navController.navigate(Routes.LOG) {
                            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                    onGoToGuide = { navController.navigate(Routes.STUDIO_GUIDE) },
                    onGoToSettings = { navController.navigate(Routes.STUDIO_SETTINGS) }
                )
            }

            composable(Routes.CLOSET) { entry ->
                val vm: ClosetViewModel = viewModel(
                    factory = ClosetViewModel.Factory(container.closetRepository, container.profileRepository, container.analyticsManager)
                )
                val capturedUri by entry.savedStateHandle
                    .getStateFlow<String?>(CAPTURED_URI_KEY, null)
                    .collectAsStateWithLifecycle()
                LaunchedEffect(capturedUri) {
                    capturedUri?.let { uriStr ->
                        entry.savedStateHandle.remove<String>(CAPTURED_URI_KEY)
                        vm.importPhotos(listOf(Uri.parse(uriStr)))
                    }
                }
                ClosetScreen(
                    viewModel = vm,
                    onItemClick = { id -> navController.navigate(Routes.closetDetail(id)) },
                    onOpenCamera = { navController.navigate(Routes.camera("closet")) }
                )
            }

            composable(
                route = Routes.CLOSET_DETAIL,
                arguments = listOf(navArgument("itemId") { type = NavType.StringType })
            ) { entry ->
                val itemId = entry.arguments?.getString("itemId").orEmpty()
                val vm: ClosetViewModel = viewModel(
                    factory = ClosetViewModel.Factory(container.closetRepository, container.profileRepository, container.analyticsManager)
                )
                ItemDetailScreen(
                    itemId = itemId,
                    viewModel = vm,
                    onBack = { navController.popBackStack() }
                )
            }

            composable(Routes.LOG) {
                val vm: CalendarLogViewModel = viewModel(
                    factory = CalendarLogViewModel.Factory(
                        container.calendarRepository,
                        container.closetRepository,
                        container.stylistRepository,
                        container.profileRepository,
                        container.filterEngine
                    )
                )
                CalendarLogScreen(
                    viewModel = vm,
                    proManager = container.proManager
                )
            }

            composable(Routes.SHOP) {
                val vm: ShopViewModel = viewModel(
                    factory = ShopViewModel.Factory(
                        container.shoppingRepository,
                        container.profileRepository,
                        container.closetRepository
                    )
                )
                ShopScreen(viewModel = vm)
            }

            composable(Routes.STUDIO_PACKING) {
                val vm: TripPackingViewModel = viewModel(
                    factory = TripPackingViewModel.Factory(
                        container.studioRepository,
                        container.closetRepository
                    )
                )
                TripPackingScreen(
                    viewModel = vm,
                    onBack = { navController.popBackStack() }
                )
            }

            composable(Routes.STUDIO) {
                val profileVm: ProfileViewModel = viewModel(
                    factory = ProfileViewModel.Factory(container.profileRepository, container.analyticsManager)
                )
                StudioScreen(
                    profileViewModel = profileVm,
                    proManager = container.proManager,
                    onOpenProfile = { navController.navigate(Routes.STUDIO_PROFILE) },
                    onOpenSettings = { navController.navigate(Routes.STUDIO_SETTINGS) },
                    onOpenGuide = { navController.navigate(Routes.STUDIO_GUIDE) },
                    onOpenShop = { navController.navigate(Routes.SHOP) },
                    onOpenPacking = { navController.navigate(Routes.STUDIO_PACKING) }
                )
            }

            composable(Routes.STUDIO_GUIDE) {
                AppGuideScreen(
                    onNavigateToRoute = { target ->
                        if (target in topLevelRoutes) {
                            navController.navigate(target) {
                                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        } else {
                            navController.navigate(target)
                        }
                    },
                    onBack = { navController.popBackStack() }
                )
            }

            composable(Routes.STUDIO_PROFILE) { entry ->
                val vm: ProfileViewModel = viewModel(
                    factory = ProfileViewModel.Factory(container.profileRepository, container.analyticsManager)
                )
                val capturedUri by entry.savedStateHandle
                    .getStateFlow<String?>(CAPTURED_URI_KEY, null)
                    .collectAsStateWithLifecycle()
                LaunchedEffect(capturedUri) {
                    capturedUri?.let { uriStr ->
                        entry.savedStateHandle.remove<String>(CAPTURED_URI_KEY)
                        vm.addPhotos(listOf(Uri.parse(uriStr)))
                    }
                }
                val capturedUris by entry.savedStateHandle
                    .getStateFlow<List<String>>(CAPTURED_URIS_KEY, emptyList())
                    .collectAsStateWithLifecycle()
                LaunchedEffect(capturedUris) {
                    if (capturedUris.isNotEmpty()) {
                        entry.savedStateHandle.remove<List<String>>(CAPTURED_URIS_KEY)
                        vm.addPhotos(capturedUris.map { Uri.parse(it) })
                    }
                }
                ProfileScreen(
                    viewModel = vm,
                    onOpenCamera = { navController.navigate(Routes.camera("profile")) },
                    onBack = { navController.popBackStack() }
                )
            }

            composable(Routes.STUDIO_SETTINGS) {
                val vm: SettingsViewModel = viewModel(
                    factory = SettingsViewModel.Factory(
                        context.applicationContext,
                        container.profileRepository,
                        container.apiKeyStore,
                        container.weatherRepository,
                        container.imageStorage,
                        container.appUpdateChecker
                    )
                )
                SettingsScreen(
                    viewModel = vm,
                    proManager = container.proManager,
                    closetRepository = container.closetRepository,
                    imageStorage = container.imageStorage,
                    database = container.database,
                    onOpenGuide = { navController.navigate(Routes.STUDIO_GUIDE) },
                    onBack = { navController.popBackStack() }
                )
            }

            composable(
                route = Routes.CAMERA,
                arguments = listOf(navArgument("mode") { type = NavType.StringType })
            ) { entry ->
                val mode = entry.arguments?.getString("mode") ?: "closet"
                CameraCaptureScreen(
                    mode = mode,
                    imageStorage = container.imageStorage,
                    onCaptured = { uri ->
                        navController.previousBackStackEntry
                            ?.savedStateHandle
                            ?.set(CAPTURED_URI_KEY, uri.toString())
                        navController.popBackStack()
                    },
                    onMultiCaptured = { uris ->
                        navController.previousBackStackEntry
                            ?.savedStateHandle
                            ?.set(CAPTURED_URIS_KEY, uris.map { it.toString() })
                        navController.popBackStack()
                    },
                    onBack = { navController.popBackStack() }
                )
            }
        }
    }
}
