package com.example.presentation.navigation

import android.os.Build
import android.util.Log
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Scaffold
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import coil.ImageLoader
import coil.compose.AsyncImage
import coil.decode.GifDecoder
import coil.decode.ImageDecoderDecoder
import coil.request.ImageRequest
import coil.request.onAnimationStart
import coil.request.onAnimationEnd
import coil.request.repeatCount
import kotlinx.coroutines.delay
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.di.AppContainer
import com.example.domain.repository.AuthenticatedUser
import com.example.domain.repository.AuthenticationState
import com.example.domain.repository.ProfileSyncStatus
import com.example.presentation.authentication.FirebaseAccountScreen
import com.example.presentation.authentication.AuthViewModel
import com.example.presentation.authentication.WelcomeScreen
import com.example.presentation.common.OfflineStatusBar
import com.example.presentation.common.LocalWearWiseProfile
import com.example.presentation.common.WearWiseBottomBar
import com.example.presentation.home.HomeScreen
import com.example.presentation.home.HomeViewModel
import com.example.presentation.feedback.FeedbackScreen
import com.example.presentation.feedback.FeedbackViewModel
import com.example.presentation.onboarding.OnboardingScreen
import com.example.presentation.planner.PlannerScreen
import com.example.presentation.planner.PlannerViewModel
import com.example.presentation.profile.ProfileScreen
import com.example.presentation.profile.ProfileViewModel
import com.example.presentation.settings.AccountSettingsScreen
import com.example.presentation.shopping.AssistantFloatingButton
import com.example.presentation.shopping.EmptyShopScreen
import com.example.presentation.shopping.ShoppingWishlistScreen
import com.example.presentation.shopping.ShoppingScreen
import com.example.presentation.shopping.ShoppingViewModel
import com.example.presentation.tryon.TryOnScreen
import com.example.presentation.tryon.TryOnViewModel
import com.example.presentation.tryon.LiveTryOnViewModel
import com.example.presentation.wardrobe.WardrobeScreen
import com.example.presentation.wardrobe.WardrobeViewModel
import com.example.presentation.coloranalysis.ColorAnalysisScreen
import com.example.presentation.coloranalysis.ColorAnalysisViewModel
import com.example.presentation.trips.CreateTripScreen
import com.example.presentation.trips.CreateTripViewModel
import com.example.presentation.trips.TripDetailScreen
import com.example.presentation.trips.TripDetailViewModel
import com.example.presentation.trips.TripsScreen
import com.example.presentation.trips.TripsViewModel
import com.example.presentation.community.CommunityScreen
import com.example.presentation.community.CommunityViewModel
import com.example.presentation.ikawn.IkawnConfigurationScreen
import com.example.presentation.ikawn.IkawnConfigurationViewModel
import com.example.presentation.ikawn.IkawnCredentialsViewModel
import com.example.data.local.IkawnConfigurationStore
import com.example.ui.theme.DarkNavyBg

sealed class Screen(val route: String) {
    data object Welcome : Screen("welcome")
    data object CreateAccount : Screen("create_account")
    data object SignIn : Screen("sign_in")
    data object Onboarding : Screen("onboarding")
    data object Outfits : Screen("outfits")
    data object Closet : Screen("closet")
    data object Avatar : Screen("avatar")
    data object Planner : Screen("planner")
    data object Profile : Screen("profile")
    data object AccountSettings : Screen("account_settings")
    data object Shopping : Screen("shopping")
    data object AssistantChat : Screen("assistant_chat")
    data object ColorAnalysis : Screen("color_analysis")
    data object Trips : Screen("trips")
    data object CreateTrip : Screen("create_trip")
    data object TripDetail : Screen("trip_detail/{tripId}") {
        fun createRoute(tripId: Long) = "trip_detail/$tripId"
    }
    data object Feedback : Screen("feedback")
    data object Community : Screen("community")
    data object IkawnConfiguration : Screen("ikawn_configuration")
}

internal fun shouldShowAssistantButton(currentRoute: String): Boolean =
    currentRoute !in setOf(
        Screen.Welcome.route,
        Screen.CreateAccount.route,
        Screen.SignIn.route,
        Screen.Onboarding.route,
        Screen.AssistantChat.route,
        Screen.Community.route,
        Screen.IkawnConfiguration.route,
        Screen.AccountSettings.route
    )

@Composable
fun WearWiseApp(container: AppContainer?) {
    val splashState: SplashLaunchState = viewModel(factory = SplashLaunchState.Factory)
    val playAnimation = remember { splashState.beginAnimation() }
    val authenticationState: AuthenticationState? = if (container == null) {
        null
    } else {
        val state by container.authentication.state.collectAsState()
        state
    }
    LaunchedEffect(container, authenticationState?.isReady) {
        if (container != null && authenticationState?.isReady == true) {
            Log.d("Splash", "${System.currentTimeMillis()} loading finished")
        }
    }
    Box(modifier = Modifier.fillMaxSize()) {
        if (container != null && authenticationState != null) {
            key(authenticationState.user?.uid ?: "signed-out") {
                WearWiseNavigationGraph(
                    container = container,
                    authenticatedUser = authenticationState.user,
                    profileSyncStatus = authenticationState.profileSyncStatus
                )
            }
        }
        if (!splashState.completed) {
            WearWiseAnimatedSplashScreen(
                authenticationReady = authenticationState?.isReady == true,
                playAnimation = playAnimation,
                onFinished = {
                    if (!splashState.completed) Log.d("Splash", "${System.currentTimeMillis()} navigation")
                    splashState.complete()
                }
            )
        }
    }
}

public class SplashLaunchState public constructor() : ViewModel() {
    private var started = false
    var completed by mutableStateOf(false)
        private set

    fun beginAnimation(): Boolean {
        if (started) return false
        started = true
        return true
    }

    fun complete() {
        if (!completed) completed = true
    }

    companion object {
        val Factory: ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                if (modelClass.isAssignableFrom(SplashLaunchState::class.java)) {
                    @Suppress("UNCHECKED_CAST")
                    return SplashLaunchState() as T
                }
                throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
            }
        }
    }
}

@Composable
private fun WearWiseAnimatedSplashScreen(
    authenticationReady: Boolean,
    playAnimation: Boolean,
    onFinished: () -> Unit
) {
    val context = LocalContext.current
    var animationFinished by remember { mutableStateOf(!playAnimation) }
    var gifStarted by remember { mutableStateOf(false) }
    var gifFailed by remember { mutableStateOf(false) }
    var showStaticFallback by remember { mutableStateOf(false) }
    val imageLoader = androidx.compose.runtime.remember(context) {
        ImageLoader.Builder(context)
            .components {
                if (Build.VERSION.SDK_INT >= 28) {
                    add(ImageDecoderDecoder.Factory())
                } else {
                    add(GifDecoder.Factory())
                }
            }
            .build()
    }
    val imageRequest = androidx.compose.runtime.remember(context) {
        ImageRequest.Builder(context)
            .data("android.resource://${context.packageName}/${com.example.R.raw.wearwise_splash_plum_bar}")
            .repeatCount(0)
            .onAnimationStart {
                gifStarted = true
                Log.d("Splash", "${System.currentTimeMillis()} GIF started")
            }
            .onAnimationEnd {
                Log.d("Splash", "${System.currentTimeMillis()} GIF finished")
            }
            .crossfade(false)
            .build()
    }

    LaunchedEffect(Unit) {
        Log.d("Splash", "${System.currentTimeMillis()} screen shown")
    }
    LaunchedEffect(imageRequest, imageLoader, playAnimation) {
        if (playAnimation) imageLoader.enqueue(imageRequest)
    }
    LaunchedEffect(gifStarted) {
        if (gifStarted) {
            delay(4_000L)
            animationFinished = true
        }
    }
    LaunchedEffect(gifFailed) {
        if (gifFailed) {
            delay(450L)
            animationFinished = true
        }
    }
    LaunchedEffect(playAnimation) {
        if (playAnimation) {
            delay(1_500L)
            if (!gifStarted && !gifFailed) showStaticFallback = true
        }
    }
    LaunchedEffect(authenticationReady, animationFinished) {
        if (authenticationReady && animationFinished) onFinished()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF141118)),
        contentAlignment = Alignment.Center
    ) {
        AsyncImage(
            model = imageRequest,
            imageLoader = imageLoader,
            onSuccess = {
                showStaticFallback = false
                Log.d("Splash", "${System.currentTimeMillis()} GIF loaded")
            },
            onError = { result ->
                gifFailed = true
                showStaticFallback = true
                Log.e("Splash", "${System.currentTimeMillis()} GIF failed: ${result.result.throwable.message}", result.result.throwable)
            },
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxSize()
        )
        if (showStaticFallback && !gifStarted) {
            Image(
                painter = painterResource(com.example.R.drawable.wearwise_icon_1791931808544),
                contentDescription = null,
                modifier = Modifier.size(160.dp)
            )
        }
    }
}

private class WearWiseViewModelFactory<T : ViewModel>(
    private val viewModelClass: Class<T>,
    private val creator: () -> T
) : ViewModelProvider.Factory {
    override fun <VM : ViewModel> create(modelClass: Class<VM>): VM {
        require(modelClass.isAssignableFrom(viewModelClass))
        return checkNotNull(modelClass.cast(creator()))
    }
}

private inline fun <reified T : ViewModel> ViewModelStore.getOrCreate(
    key: String,
    noinline creator: () -> T
): T = ViewModelProvider(
    this,
    WearWiseViewModelFactory(T::class.java, creator)
).get(key, T::class.java)

@Composable
private fun WearWiseNavigationGraph(
    container: AppContainer,
    authenticatedUser: AuthenticatedUser?,
    profileSyncStatus: ProfileSyncStatus
) {
    val navController = rememberNavController()
    val viewModelStore = remember { ViewModelStore() }
    DisposableEffect(viewModelStore) {
        onDispose { viewModelStore.clear() }
    }
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route ?: Screen.Outfits.route

    // Observe language, connectivity, and sync state
    val currentLanguage by container.languageManager.currentLanguage.collectAsState()
    val isOnline by container.connectivityMonitor.isOnline.collectAsState()
    val syncState by container.syncManager.syncState.collectAsState()
    val themeMode by container.themePreferences.themeMode.collectAsState()
    val activeProfile by container.userProfileUseCase.getProfile().collectAsState(initial = null)
    val authViewModel = remember(viewModelStore) {
        viewModelStore.getOrCreate("auth") { AuthViewModel(container.authentication) }
    }

    val mainDestinations = listOf(
        Screen.Outfits.route,
        Screen.Closet.route,
        Screen.Avatar.route,
        Screen.Planner.route,
        Screen.Profile.route
    )
    val shouldShowBottomBar = currentRoute in mainDestinations
    val showAssistantButton = shouldShowAssistantButton(currentRoute)

    // ViewModels with constructor injection via container
    val homeViewModel = remember(viewModelStore) {
        viewModelStore.getOrCreate("home") {
            HomeViewModel(
                container.getDailyRecommendationUseCase,
                container.userProfileUseCase,
                container.manageWardrobeUseCase,
                container.outfitRepository,
                container.outfitFeedbackRepository,
                container.executeTryOnUseCase,
                container.connectivityMonitor.isOnline
            )
        }
    }
    val wardrobeViewModel = remember(viewModelStore) {
        viewModelStore.getOrCreate("wardrobe") {
            WardrobeViewModel(container.manageWardrobeUseCase, container.tryOnFileStore, container.apiKeyManager)
        }
    }
    val tryOnViewModel = remember(viewModelStore) {
        viewModelStore.getOrCreate("try-on") {
            TryOnViewModel(
                container.executeTryOnUseCase,
                container.manageWardrobeUseCase,
                container.userProfileUseCase,
                container.outfitRepository
            )
        }
    }
    val liveTryOnViewModel = remember(viewModelStore) {
        viewModelStore.getOrCreate("live-try-on") { LiveTryOnViewModel(container.liveTryOnRepository) }
    }
    val plannerViewModel = remember(viewModelStore) {
        viewModelStore.getOrCreate("planner") {
            PlannerViewModel(
                container.weeklyPlannerUseCase,
                container.manageWardrobeUseCase,
                container.outfitRepository,
                container.getWeatherUseCase,
                container.appContext,
                container.connectivityMonitor.isOnline
            )
        }
    }
    val profileViewModel = remember(viewModelStore) {
        viewModelStore.getOrCreate("profile") {
            ProfileViewModel(container.userProfileUseCase, container.apiKeyManager, container.authentication, container.database, container.appContext)
        }
    }
    val shoppingViewModel = remember(viewModelStore) {
        viewModelStore.getOrCreate("shopping") {
            ShoppingViewModel(
                container.shoppingRepository,
                container.manageWardrobeUseCase,
                container.userProfileUseCase,
                container.getWeatherUseCase,
                container.outfitFeedbackRepository,
                container.apiKeyManager
            )
        }
    }
    val colorAnalysisViewModel = remember(viewModelStore) {
        viewModelStore.getOrCreate("color-analysis") {
            ColorAnalysisViewModel(
                container.userProfileUseCase,
                container.apiKeyManager,
                container.tryOnFileStore,
                container.appContext
            )
        }
    }
    val feedbackViewModel = remember(viewModelStore) {
        viewModelStore.getOrCreate("feedback") { FeedbackViewModel(container.outfitFeedbackRepository) }
    }
    val communityViewModel = remember(viewModelStore) {
        viewModelStore.getOrCreate("community") { CommunityViewModel(container.communityRepository) }
    }

    androidx.compose.runtime.CompositionLocalProvider(
        com.example.data.local.LocalAppLanguage provides currentLanguage,
        com.example.data.local.LocalLanguageManager provides container.languageManager,
        LocalWearWiseProfile provides activeProfile
    ) {
        Scaffold(
            containerColor = DarkNavyBg,
        bottomBar = {
            if (shouldShowBottomBar) {
                Box(modifier = Modifier.navigationBarsPadding()) {
                    WearWiseBottomBar(
                        currentRoute = currentRoute,
                        onNavigate = { targetRoute ->
                            if (currentRoute != targetRoute) {
                                navController.navigate(targetRoute) {
                                    popUpTo(Screen.Outfits.route) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            }
                        }
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Connectivity / sync status indicator — shown on all main screens
                if (currentRoute in mainDestinations) {
                    OfflineStatusBar(
                        isOnline = isOnline,
                        syncState = syncState
                    )
                }

                NavHost(
                    navController = navController,
                    startDestination = if (authenticatedUser != null) {
                        Screen.Outfits.route
                    } else {
                        Screen.SignIn.route
                    },
                    modifier = Modifier.fillMaxSize()
                ) {
                composable(Screen.Welcome.route) {
                    WelcomeScreen(
                        onNavigateToCreateAccount = {
                            navController.navigate(Screen.CreateAccount.route)
                        },
                        onNavigateToSignIn = {
                            navController.navigate(Screen.SignIn.route)
                        }
                    )
                }

                composable(Screen.CreateAccount.route) {
                    FirebaseAccountScreen(
                        viewModel = authViewModel,
                        signIn = false,
                        onSuccess = { navController.navigate(Screen.Outfits.route) { popUpTo(0) { inclusive = true } } },
                        onToggleMode = { navController.navigate(Screen.SignIn.route) },
                        onBack = { navController.navigate(Screen.Welcome.route) }
                    )
                }

                composable(Screen.SignIn.route) {
                    FirebaseAccountScreen(
                        viewModel = authViewModel,
                        signIn = true,
                        onSuccess = { navController.navigate(Screen.Outfits.route) { popUpTo(0) { inclusive = true } } },
                        onToggleMode = { navController.navigate(Screen.CreateAccount.route) },
                        onBack = { navController.navigate(Screen.Welcome.route) }
                    )
                }

                composable(Screen.Onboarding.route) {
                    OnboardingScreen(
                        onComplete = {
                            navController.navigate(Screen.Outfits.route) {
                                popUpTo(Screen.Onboarding.route) { inclusive = true }
                            }
                        }
                    )
                }

                composable(Screen.Outfits.route) {
                    HomeScreen(
                        viewModel = homeViewModel,
                        plannerViewModel = plannerViewModel,
                        onNavigateToCloset = { navController.navigate(Screen.Closet.route) },
                        onNavigateToAvatar = { navController.navigate(Screen.Avatar.route) },
                        onNavigateToPlanner = { navController.navigate(Screen.Planner.route) },
                        onNavigateToProfile = { navController.navigate(Screen.Profile.route) },
                        onNavigateToFeedback = { navController.navigate(Screen.Feedback.route) },
                        onNavigateToCommunity = { navController.navigate(Screen.Community.route) },
                        onNavigateToShopping = { navController.navigate(Screen.Shopping.route) },
                        onNavigateToAssistant = {
                            navController.navigate(Screen.AssistantChat.route) { launchSingleTop = true }
                        },
                        onNavigateToTrips = { navController.navigate(Screen.Trips.route) },
                        onTryOnOutfit = { outfit ->
                            tryOnViewModel.applyOutfit(outfit)
                            navController.navigate(Screen.Avatar.route)
                        }
                    )
                }

                composable(Screen.Closet.route) {
                    WardrobeScreen(
                        viewModel = wardrobeViewModel,
                        onNavigateToProfile = { navController.navigate(Screen.Profile.route) },
                        onUseInTryOn = { item ->
                            tryOnViewModel.addGarment(item)
                            navController.navigate(Screen.Avatar.route)
                        }
                    )
                }

                composable(Screen.Avatar.route) {
                    TryOnScreen(
                        viewModel = tryOnViewModel,
                        liveViewModel = liveTryOnViewModel,
                        isOnline = isOnline,
                        onNavigateToProfile = { navController.navigate(Screen.Profile.route) }
                    )
                }

                composable(Screen.Planner.route) {
                    PlannerScreen(
                        viewModel = plannerViewModel,
                        onNavigateToProfile = { navController.navigate(Screen.Profile.route) },
                        onUseInTryOn = { outfit ->
                            tryOnViewModel.applyOutfit(outfit)
                            navController.navigate(Screen.Avatar.route)
                        },
                        onNavigateToTrips = { navController.navigate(Screen.Trips.route) }
                    )
                }

                composable(Screen.Profile.route) {
                    ProfileScreen(
                        viewModel = profileViewModel,
                        themeMode = themeMode,
                        emailVerified = authenticatedUser?.emailVerified == true,
                        onThemeModeChanged = container.themePreferences::setThemeMode,
                        onNavigateBack = { navController.popBackStack() },
                        onNavigateToSettings = { navController.navigate(Screen.AccountSettings.route) },
                        onNavigateToColorAnalysis = { navController.navigate(Screen.ColorAnalysis.route) },
                        onNavigateToTrips = { navController.navigate(Screen.Trips.route) },
                        onNavigateToIkawnConfiguration = {
                            navController.navigate(Screen.IkawnConfiguration.route)
                        },
                        onSignOut = {
                            container.authentication.signOut()
                            navController.navigate(Screen.SignIn.route) {
                                popUpTo(0) { inclusive = true }
                            }
                        }
                    )
                }
                composable(Screen.AccountSettings.route) {
                    AccountSettingsScreen(
                        viewModel = profileViewModel,
                        themePreferences = container.themePreferences,
                        ikawnConfigurationStore = container.ikawnConfigurationStore,
                        virtualTryOnProviderStore = container.virtualTryOnProviderStore,
                        fashnOfflineModelManager = container.fashnOfflineModelManager,
                        fashnOnlineBackendConfigured = container.fashnCredentialClient.isBackendConfigured,
                        ikawnCredentialsViewModel = remember(viewModelStore) {
                            viewModelStore.getOrCreate("ikawn-credentials") {
                                IkawnCredentialsViewModel(container.ikawnCredentialClient)
                            }
                        },
                        themeMode = themeMode,
                        onThemeModeChanged = container.themePreferences::setThemeMode,
                        onNavigateBack = { navController.popBackStack() },
                        onSignOut = {
                            container.authentication.signOut()
                            navController.navigate(Screen.SignIn.route) {
                                popUpTo(0) { inclusive = true }
                            }
                        }
                    )
                }
                composable(Screen.Shopping.route) {
                    ShoppingWishlistScreen(
                        viewModel = shoppingViewModel,
                        onNavigateToProfile = { navController.navigate(Screen.Profile.route) },
                        onOpenAssistant = {
                            navController.navigate(Screen.AssistantChat.route) {
                                launchSingleTop = true
                            }
                        }
                    )
                }
                composable(Screen.AssistantChat.route) {
                    ShoppingScreen(
                        viewModel = shoppingViewModel,
                        onNavigateToProfile = { navController.navigate(Screen.Profile.route) },
                        showCloseButton = true,
                        onNavigateBack = { navController.popBackStack() },
                        onVisualizeOutfit = { navController.navigate(Screen.Avatar.route) }
                    )
                }
                composable(Screen.ColorAnalysis.route) {
                    ColorAnalysisScreen(
                        viewModel = colorAnalysisViewModel,
                        onNavigateBack = { navController.popBackStack() }
                    )
                }
                composable(Screen.Trips.route) {
                    TripsScreen(
                        viewModel = remember(viewModelStore) {
                            viewModelStore.getOrCreate("trips") { TripsViewModel(container.tripRepository) }
                        },
                        onNavigateToCreateTrip = { navController.navigate(Screen.CreateTrip.route) },
                        onNavigateToTripDetail = { tripId -> navController.navigate(Screen.TripDetail.createRoute(tripId)) },
                        onNavigateToProfile = { navController.navigate(Screen.Profile.route) },
                        onNavigateBack = { navController.popBackStack() }
                    )
                }
                composable(Screen.CreateTrip.route) {
                    CreateTripScreen(
                        viewModel = remember(viewModelStore) {
                            viewModelStore.getOrCreate("create-trip") {
                                CreateTripViewModel(
                                    container.tripRepository,
                                    container.wardrobeRepository,
                                    container.userRepository,
                                    container.weatherRepository
                                )
                            }
                        },
                        onNavigateBack = { navController.popBackStack() },
                        onTripCreated = { tripId ->
                            navController.navigate(Screen.TripDetail.createRoute(tripId)) {
                                popUpTo(Screen.Trips.route)
                            }
                        }
                    )
                }
                composable(
                    route = Screen.TripDetail.route,
                    arguments = listOf(navArgument("tripId") { type = NavType.LongType })
                ) { backStackEntry ->
                    val tripId = backStackEntry.arguments?.getLong("tripId") ?: 0L
                    TripDetailScreen(
                        viewModel = remember(viewModelStore, tripId) {
                            viewModelStore.getOrCreate("trip-detail-$tripId") {
                                TripDetailViewModel(container.tripRepository, tripId)
                            }
                        },
                        onNavigateBack = { navController.popBackStack() }
                    )
                }
                composable(Screen.Feedback.route) {
                    FeedbackScreen(viewModel = feedbackViewModel, onNavigateToProfile = { navController.navigate(Screen.Profile.route) })
                }
                composable(Screen.Community.route) {
                    CommunityScreen(
                        viewModel = communityViewModel,
                        onNavigateBack = { navController.popBackStack() }
                    )
                }
                composable(Screen.IkawnConfiguration.route) {
                    IkawnConfigurationScreen(
                        viewModel = remember(viewModelStore) {
                            viewModelStore.getOrCreate("ikawn-configuration") {
                                    IkawnConfigurationViewModel(
                                        container.ikawnCredentialClient,
                                        container.ikawnConfigurationStore
                                    )
                            }
                        },
                        onNavigateBack = { navController.popBackStack() }
                    )
                }
                }
            }
            if (showAssistantButton) {
                AssistantFloatingButton(
                    preferences = container.assistantButtonPreferences,
                    onClick = {
                        navController.navigate(Screen.AssistantChat.route) {
                            launchSingleTop = true
                        }
                    },
                    modifier = Modifier
                        .fillMaxSize()
                        .align(Alignment.TopStart)
                )
            }
        }
    }
}
}
