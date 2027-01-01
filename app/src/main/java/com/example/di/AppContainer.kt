package com.example.di

import android.content.Context
import com.example.data.local.ApiKeyManager
import com.example.data.local.AppDatabase
import com.example.data.local.AssistantButtonPreferences
import com.example.data.local.LanguageManager
import com.example.data.local.ThemePreferences
import com.example.data.local.IkawnConfigurationStore
import com.example.data.local.VirtualTryOnProviderStore
import com.example.data.local.FashnOfflineModelManager
import com.example.data.auth.FirebaseAuthenticationRepository
import com.example.data.repository.DatabaseSeeder
import com.example.data.repository.UserRepositoryImpl
import com.example.data.repository.OutfitRepositoryImpl
import com.example.data.repository.OutfitFeedbackRepositoryImpl
import com.example.data.media.TryOnFileStore
import com.example.data.remote.tryon.IkawnVirtualTryOnProvider
import com.example.data.remote.tryon.FashnVirtualTryOnProvider
import com.example.data.remote.tryon.ManagedVirtualTryOnProvider
import com.example.data.remote.tryon.FashnOfflineVirtualTryOnProvider
import com.example.data.remote.tryon.UnavailableFashnOfflineInferenceRuntime
import com.example.data.remote.tryon.IkawnLiveTryOnProvider
import com.example.data.remote.tryon.LiveTryOnRepository
import com.example.data.remote.community.SupabaseCommunityPhotoStore
import com.example.data.remote.IkawnCredentialClient
import com.example.data.remote.FashnCredentialClient
import com.example.data.remote.tryon.TryOnCloudStore
import com.example.data.remote.WardrobeCloudStore
import com.example.data.remote.ShoppingCloudStore
import com.example.data.repository.TryOnRepositoryImpl
import com.example.data.repository.WardrobeRepositoryImpl
import com.example.data.repository.OpenMeteoWeatherRepository
import com.example.data.repository.ShoppingRepositoryImpl
import com.example.data.sync.ConnectivityMonitor
import com.example.data.sync.SyncManager
import com.example.domain.repository.OutfitRepository
import com.example.domain.repository.TryOnRepository
import com.example.domain.repository.UserRepository
import com.example.domain.repository.AuthenticationRepository
import com.example.domain.repository.WardrobeRepository
import com.example.domain.repository.WeatherRepository
import com.example.domain.repository.ShoppingRepository
import com.example.domain.repository.TripRepository
import com.example.data.repository.TripRepositoryImpl
import com.example.domain.usecase.ExecuteTryOnUseCase
import com.example.domain.usecase.GetDailyRecommendationUseCase
import com.example.domain.usecase.ManageWardrobeUseCase
import com.example.domain.usecase.UserProfileUseCase
import com.example.domain.usecase.WeeklyPlannerUseCase
import com.example.domain.usecase.GetWeatherUseCase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.storage.FirebaseStorage
import com.google.firebase.functions.FirebaseFunctions
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class AppContainer(context: Context) {
    val appContext: Context = context.applicationContext
    val database: AppDatabase = AppDatabase.getInstance(context)

    // Firebase Authentication & Cloud Firestore
    val firebaseApp = checkNotNull(FirebaseApp.getApps(appContext).firstOrNull()) {
        "Firebase must be initialized before AppContainer is created. Check app/google-services.json."
    }
    val auth: FirebaseAuth = FirebaseAuth.getInstance(firebaseApp)
    val firestore: FirebaseFirestore = FirebaseFirestore.getInstance(firebaseApp)
    val storage: FirebaseStorage = FirebaseStorage.getInstance(firebaseApp)
    val communityPhotoStore = SupabaseCommunityPhotoStore(appContext, auth)
    val communityRepository = com.example.data.remote.community.CommunityRepository(auth, firestore, communityPhotoStore)
    val authenticationRepository = FirebaseAuthenticationRepository(auth, firestore, storage)
    val authentication: AuthenticationRepository = authenticationRepository

    // Language & Localization
    val languageManager = LanguageManager(context)
    val themePreferences = ThemePreferences(context)
    val assistantButtonPreferences = AssistantButtonPreferences(context)
    val ikawnConfigurationStore = IkawnConfigurationStore(context)
    val virtualTryOnProviderStore = VirtualTryOnProviderStore(context)
    val fashnOfflineModelManager = FashnOfflineModelManager(appContext)
    val ikawnCredentialClient = IkawnCredentialClient(auth, ikawnConfigurationStore)
    val fashnCredentialClient = FashnCredentialClient(auth)
    val liveTryOnRepository: LiveTryOnRepository = IkawnLiveTryOnProvider(appContext, ikawnCredentialClient)

    // Connectivity + Sync infrastructure
    val connectivityMonitor = ConnectivityMonitor(context)
    val syncManager = SyncManager(database)

    init {
        CoroutineScope(Dispatchers.IO).launch {
            DatabaseSeeder.seedIfNeeded(database)
        }
        // Start observing connectivity and processing the sync queue
        syncManager.start()
    }

    val apiKeyManager = ApiKeyManager(context)

    val userRepository: UserRepository = UserRepositoryImpl(database, authentication)
    val wardrobeRepository: WardrobeRepository = WardrobeRepositoryImpl(
        database,
        syncManager,
        TryOnFileStore(context),
        WardrobeCloudStore(auth, firestore, storage),
        connectivityMonitor.isOnline
    )
    val weatherRepository: WeatherRepository = OpenMeteoWeatherRepository(context)
    val outfitRepository: OutfitRepository = OutfitRepositoryImpl(
        database, syncManager, auth, FirebaseFunctions.getInstance("africa-south1"), weatherRepository
    )
    val outfitFeedbackRepository = OutfitFeedbackRepositoryImpl(database, auth, firestore, connectivityMonitor)
    val shoppingCloudStore = ShoppingCloudStore(auth, firestore)
    val shoppingRepository: ShoppingRepository = ShoppingRepositoryImpl(
        database = database,
        cloudStore = shoppingCloudStore,
        connectivity = connectivityMonitor.isOnline,
        apiKeyManager = apiKeyManager
    )
    val tryOnFileStore = TryOnFileStore(context)
    /** FASHN is the primary photo provider when the secure backend is configured.
     *  Keep iKawn as the existing fallback for installations that have not configured Supabase.
     */
    val ikawnTryOnImageProvider = IkawnVirtualTryOnProvider(ikawnCredentialClient)
    val fashnOnlineTryOnProvider = FashnVirtualTryOnProvider(fashnCredentialClient)
    val fashnOfflineTryOnProvider = FashnOfflineVirtualTryOnProvider(
        modelManager = fashnOfflineModelManager,
        runtime = UnavailableFashnOfflineInferenceRuntime()
    )
    val tryOnImageProvider = ManagedVirtualTryOnProvider(
        providerStore = virtualTryOnProviderStore,
        fashnOnlineConfigured = { fashnCredentialClient.isBackendConfigured },
        fashnOfflineModelManager = fashnOfflineModelManager,
        fashnOnline = fashnOnlineTryOnProvider,
        ikawnOnline = ikawnTryOnImageProvider,
        fashnOffline = fashnOfflineTryOnProvider
    )
    val tryOnCloudStore = TryOnCloudStore(auth, firestore)
    val tryOnRepository: TryOnRepository = TryOnRepositoryImpl(
        context = context,
        database = database,
        syncManager = syncManager,
        imageProvider = tryOnImageProvider,
        fileStore = tryOnFileStore,
        cloudStore = tryOnCloudStore
    )
    val tripRepository: TripRepository = TripRepositoryImpl(database.tripDao(), apiKeyManager, weatherRepository)

    val getDailyRecommendationUseCase = GetDailyRecommendationUseCase(outfitRepository)
    val manageWardrobeUseCase = ManageWardrobeUseCase(wardrobeRepository)
    val executeTryOnUseCase = ExecuteTryOnUseCase(tryOnRepository)
    val weeklyPlannerUseCase = WeeklyPlannerUseCase(outfitRepository)
    val getWeatherUseCase = GetWeatherUseCase(weatherRepository)
    val userProfileUseCase = UserProfileUseCase(userRepository)
}
