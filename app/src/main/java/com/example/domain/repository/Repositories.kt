package com.example.domain.repository

import com.example.domain.model.ClothingItem
import com.example.domain.model.Outfit
import com.example.domain.model.SelectedTryOnGarment
import com.example.domain.model.TryOnPreview
import com.example.domain.model.UserProfile
import com.example.domain.model.WeeklyScheduleItem
import com.example.domain.model.WeatherForecast
import com.example.domain.model.WeatherLocation
import com.example.domain.model.WearHistory
import com.example.domain.model.ShoppingAnalysis
import com.example.domain.model.ShoppingChatMessage
import com.example.domain.model.ShoppingItem
import com.example.domain.model.ShoppingRecommendation
import com.example.domain.model.ShoppingBudget
import com.example.domain.model.Trip
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.Flow

interface UserRepository {
    fun getUserProfile(): Flow<UserProfile?>
    suspend fun saveUserProfile(profile: UserProfile)
    suspend fun resetLearnedPreferences()
}

data class AuthenticatedUser(
    val uid: String,
    val displayName: String?,
    val email: String?,
    val photoUrl: String?,
    val emailVerified: Boolean,
    val profile: UserProfile? = null
)

data class AuthenticationState(
    val isReady: Boolean = false,
    val user: AuthenticatedUser? = null,
    val profileSyncStatus: ProfileSyncStatus = if (user == null) {
        ProfileSyncStatus.NOT_REQUIRED
    } else {
        ProfileSyncStatus.SYNCED
    },
    val profileSyncError: String? = null
)

enum class ProfileSyncStatus {
    NOT_REQUIRED,
    SYNCING,
    SYNCED,
    FAILED
}

class ProfileSyncException(message: String, cause: Throwable) : Exception(message, cause)

data class ProfileUpdateResult(
    val pendingEmail: String? = null
)

interface AuthenticationRepository {
    val state: StateFlow<AuthenticationState>
    suspend fun register(fullName: String, email: String, password: String): AuthenticatedUser
    suspend fun signIn(email: String, password: String): AuthenticatedUser
    suspend fun syncCurrentUserProfile(): AuthenticatedUser?
    suspend fun refreshCurrentUser(): AuthenticatedUser?
    suspend fun sendPasswordReset(email: String)
    suspend fun updatePassword(currentPassword: String, newPassword: String)
    suspend fun updateProfile(profile: UserProfile, currentPassword: String? = null): ProfileUpdateResult
    suspend fun updateProfilePhoto(localUri: String): String
    suspend fun deleteAccount(password: String)
    fun signOut()
}

interface WardrobeRepository {
    val syncMessage: StateFlow<String?>
    val uploadProgress: StateFlow<Float?>
    fun getAllClothingItems(): Flow<List<ClothingItem>>
    fun getClothingItemsByCategory(category: String): Flow<List<ClothingItem>>
    suspend fun addClothingItem(item: ClothingItem): Long
    suspend fun updateClothingItem(item: ClothingItem)
    suspend fun deleteClothingItem(id: Long)
    suspend fun toggleFavorite(id: Long, isFavorite: Boolean)
    suspend fun persistClothingImage(uri: String): String
}

interface OutfitRepository {
    fun getAllOutfits(): Flow<List<Outfit>>
    fun getFavoriteOutfits(): Flow<List<Outfit>>
    suspend fun getDailyRecommendation(): Outfit
    suspend fun generateAiRecommendation(): Outfit?
    suspend fun generateWeatherRecommendation(weather: WeatherForecast, occasion: String): Outfit?
    suspend fun saveOutfit(outfit: Outfit): Long
    suspend fun toggleFavorite(id: Long, isFavorite: Boolean)
    suspend fun deleteOutfit(id: Long)
    fun getWeeklySchedule(): Flow<List<WeeklyScheduleItem>>
    suspend fun saveScheduleItem(item: WeeklyScheduleItem): Long
    suspend fun updateScheduleItem(item: WeeklyScheduleItem)
    suspend fun deleteScheduleItem(id: Long)
    suspend fun regenerateWeeklySchedule()
    suspend fun recordOutfitWorn(outfitId: Long)
    fun getWearHistory(): Flow<List<WearHistory>>
}

data class OutfitFeedback(
    val feedbackId: Long = 0L, val outfitId: Long, val rating: Int? = null,
    val reaction: String? = null, val comment: String = "", val outfitTitle: String,
    val occasion: String, val style: String, val colors: String, val categories: String,
    val itemNames: String, val createdAt: Long, val updatedAt: Long
)

interface OutfitFeedbackRepository {
    fun observeFeedback(): Flow<List<OutfitFeedback>>
    suspend fun getFeedback(outfit: com.example.domain.model.Outfit): OutfitFeedback?
    suspend fun saveFeedback(outfit: com.example.domain.model.Outfit, rating: Int?, reaction: String?, comment: String)
    suspend fun updateFeedback(feedback: OutfitFeedback)
    suspend fun removeFeedback(outfitId: Long)
    suspend fun preferenceSummary(): Map<String, List<Pair<String, Int>>>
}

interface WeatherRepository {
    suspend fun refresh(location: WeatherLocation, force: Boolean = false): WeatherForecast
    suspend fun cachedForecast(): WeatherForecast?
    suspend fun searchLocations(query: String): List<WeatherLocation>
    fun getSavedLocation(): WeatherLocation?
    fun saveLocation(location: WeatherLocation)
}

interface TryOnRepository {
    fun getAllTryOnPreviews(): Flow<List<TryOnPreview>>
    suspend fun getCachedOutfitPreview(outfitKey: Long): String?
    suspend fun generateOutfitPreview(outfit: Outfit, modelImageRes: Int): String
    suspend fun deleteTryOnPreview(id: Long)
    suspend fun setSavedLook(id: Long, saved: Boolean)
    suspend fun persistPersonPhoto(uri: String): String
    suspend fun persistGarmentPhoto(uri: String): String
    suspend fun persistPersonBitmap(bitmap: android.graphics.Bitmap): String
    suspend fun adjustPersonPhoto(path: String, rotationDegrees: Int): String
    suspend fun rotatePersonPhoto(path: String, rotationDegrees: Int): String
    suspend fun cropPersonPhoto(path: String, left: Float, top: Float, right: Float, bottom: Float): String
    suspend fun saveGeneratedToGallery(path: String): android.net.Uri
    fun shareUriForGenerated(path: String): android.net.Uri
    suspend fun generateTryOn(
        outfitId: Long,
        fitType: String,
        pose: String,
        lighting: String,
        userPhotoUri: String,
        garments: List<SelectedTryOnGarment>,
        modelImageRes: Int? = null,
        modelPresentation: String = "Female",
        bodyShape: String = "Balanced",
        background: String = "Studio"
    ): TryOnPreview
}

interface ShoppingRepository {
    val syncMessage: StateFlow<String?>
    fun observeShoppingItems(): Flow<List<ShoppingItem>>
    fun observePurchaseHistory(): Flow<List<ShoppingItem>>
    fun observeBudget(): Flow<ShoppingBudget>
    suspend fun updateBudget(budget: ShoppingBudget)
    suspend fun analyzeWardrobe(
        wardrobe: List<ClothingItem>,
        profile: UserProfile?,
        budget: Double,
        currency: String,
        occasion: String,
        weather: String?,
        focusCategory: String?,
        feedback: Map<String, List<Pair<String, Int>>> = emptyMap()
    ): ShoppingAnalysis
    suspend fun chat(
        question: String,
        history: List<ShoppingChatMessage>,
        wardrobe: List<ClothingItem>,
        profile: UserProfile?,
        budget: Double,
        currency: String,
        occasion: String,
        weather: String?,
        focusCategory: String?
    ): String
    suspend fun addItem(item: ShoppingItem): Long
    suspend fun updateItem(item: ShoppingItem)
    suspend fun deleteItem(id: Long)
    suspend fun setFavorite(id: Long, favorite: Boolean)
}

interface TripRepository {
    fun observeAllTrips(): Flow<List<Trip>>
    suspend fun getTripById(id: Long): Trip?
    suspend fun createTrip(
        destination: String,
        departureDate: String,
        returnDate: String,
        weatherPreference: String,
        occasion: String,
        wardrobe: List<ClothingItem>,
        profile: UserProfile?,
        destinationLat: Double? = null,
        destinationLng: Double? = null,
        originLat: Double? = null,
        originLng: Double? = null,
        transportMode: String = "Car"
    ): Long
    suspend fun updateTrip(trip: Trip)
    suspend fun deleteTrip(id: Long)
    suspend fun checkRepackingAlert(tripId: Long): String?
    suspend fun autoApplyRepackingRecommendations(tripId: Long): Trip?
}
