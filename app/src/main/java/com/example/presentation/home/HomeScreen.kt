package com.example.presentation.home

import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import coil.compose.AsyncImage
import com.example.domain.model.ClothingItem
import com.example.domain.model.Outfit
import com.example.domain.model.UserProfile
import com.example.domain.model.previewCacheKey
import com.example.domain.repository.OutfitRepository
import com.example.domain.repository.OutfitFeedbackRepository
import com.example.domain.repository.OutfitFeedback
import com.example.domain.usecase.GetDailyRecommendationUseCase
import com.example.domain.usecase.ManageWardrobeUseCase
import com.example.domain.usecase.UserProfileUseCase
import com.example.domain.usecase.ExecuteTryOnUseCase
import com.example.presentation.planner.PlannerViewModel
import com.example.presentation.common.GarmentSwapDialog
import com.example.presentation.common.WearWiseCard
import com.example.presentation.common.WearWiseButton
import com.example.presentation.common.WearWiseDrawables
import com.example.presentation.common.WearWiseOutfitCard
import com.example.presentation.common.WearWiseTopBar
import com.example.ui.theme.CardBorder
import com.example.ui.theme.CardElevated
import com.example.ui.theme.CoutureAmber
import com.example.ui.theme.DarkNavyBg
import com.example.ui.theme.RoyalElectricViolet
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

data class DecomposedGarmentSlot(
    val id: String,
    val name: String,
    val role: String,
    val spec: String,
    val imageRes: Int? = null,
    val imageUri: String? = null,
    val category: String,
    val imageUrl: String? = null,
    val wardrobeItemId: Long? = null
)

class HomeViewModel(
    private val getDailyRecommendationUseCase: GetDailyRecommendationUseCase,
    private val userProfileUseCase: UserProfileUseCase,
    private val manageWardrobeUseCase: ManageWardrobeUseCase,
    private val outfitRepository: OutfitRepository,
    private val feedbackRepository: OutfitFeedbackRepository,
    private val executeTryOnUseCase: ExecuteTryOnUseCase,
    private val isOnline: StateFlow<Boolean>
) : ViewModel() {

    private val _outfit = MutableStateFlow<Outfit?>(null)
    val outfit: StateFlow<Outfit?> = _outfit.asStateFlow()

    private val _userProfile = MutableStateFlow<UserProfile?>(null)
    val userProfile: StateFlow<UserProfile?> = _userProfile.asStateFlow()
    private val _generatingAiLook = MutableStateFlow(false)
    val generatingAiLook: StateFlow<Boolean> = _generatingAiLook.asStateFlow()
    private val _generatingOutfitPreview = MutableStateFlow(false)
    val generatingOutfitPreview: StateFlow<Boolean> = _generatingOutfitPreview.asStateFlow()
    private val _outfitPreviewError = MutableStateFlow<String?>(null)
    val outfitPreviewError: StateFlow<String?> = _outfitPreviewError.asStateFlow()
    private val previewMutex = Mutex()
    private val quotaBlockedPreviewKeys = mutableSetOf<Long>()
    val feedbackHistory: StateFlow<List<OutfitFeedback>> = feedbackRepository.observeFeedback()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    private val _currentFeedback = MutableStateFlow<OutfitFeedback?>(null)
    val currentFeedback: StateFlow<OutfitFeedback?> = _currentFeedback.asStateFlow()

    val allWardrobeItems: StateFlow<List<ClothingItem>> = manageWardrobeUseCase.getAllItems()
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    private val _decomposedSlots = MutableStateFlow(
        listOf(
            DecomposedGarmentSlot(
                id = "slot_base",
                name = "White Oxford Shirt",
                role = "Primary",
                spec = "100% Breathable Cotton • Tailored",
                imageRes = WearWiseDrawables.ItemOxford,
                category = "Tops"
            ),
            DecomposedGarmentSlot(
                id = "slot_bottom",
                name = "Navy Chinos",
                role = "Bottom",
                spec = "Slim Tapered Cut • 98% Twill",
                imageRes = WearWiseDrawables.ItemChinos,
                category = "Bottoms"
            ),
            DecomposedGarmentSlot(
                id = "slot_outerwear",
                name = "Olive Knit Blazer",
                role = "Outerwear",
                spec = "Unlined Boiled Wool • Academic",
                imageRes = WearWiseDrawables.ItemBlazer,
                category = "Outerwear"
            ),
            DecomposedGarmentSlot(
                id = "slot_footwear",
                name = "Brown Burnished Loafers",
                role = "Footwear",
                spec = "Handcrafted Italian Calfskin",
                imageRes = WearWiseDrawables.ItemLoafers,
                category = "Shoes"
            ),
            DecomposedGarmentSlot(
                id = "slot_accents",
                name = "Minimalist Chrono",
                role = "Accents",
                spec = "Bauhaus Sapphire Dial",
                imageRes = WearWiseDrawables.ItemWatch,
                category = "Accessories"
            )
        )
    )
    val decomposedSlots: StateFlow<List<DecomposedGarmentSlot>> = _decomposedSlots.asStateFlow()

    init {
        loadData()
    }

    private fun loadData() {
        viewModelScope.launch {
            manageWardrobeUseCase.getAllItems().collect {
                val recommendation = getDailyRecommendationUseCase()
                val cleanRecommendation = recommendation.copy(previewImageUri = null, previewImageRes = null)
                _outfit.value = cleanRecommendation
                _currentFeedback.value = feedbackRepository.getFeedback(recommendation)
                _decomposedSlots.value = cleanRecommendation.items.mapIndexed { index, item ->
                    DecomposedGarmentSlot(
                        id = "wardrobe_${item.id}_$index",
                        name = item.name,
                        role = item.category,
                        spec = listOf(item.subcategory, item.color, item.season).filter { it.isNotBlank() }.joinToString(" · "),
                        imageRes = item.imageRes,
                        imageUri = item.imageUri,
                        category = item.category,
                        imageUrl = item.imageUrl,
                        wardrobeItemId = item.id
                    )
                }
                loadCachedOutfitPreview(cleanRecommendation)
            }
        }
        viewModelScope.launch {
            userProfileUseCase.getProfile().collect { profile ->
                _userProfile.value = profile
            }
        }
    }

    fun submitFeedback(rating: Int? = _currentFeedback.value?.rating, reaction: String? = _currentFeedback.value?.reaction, comment: String = _currentFeedback.value?.comment.orEmpty()) {
        val current = _outfit.value ?: return
        viewModelScope.launch {
            feedbackRepository.saveFeedback(current, rating, reaction, comment)
            _currentFeedback.value = feedbackRepository.getFeedback(current)
        }
    }

    /** Routes planner suggestions through the same preview, feedback and garment pipeline. */
    fun selectRecommendation(recommendation: Outfit) {
        if (_outfit.value?.previewCacheKey() == recommendation.previewCacheKey()) return
        val clean = recommendation.copy(previewImageUri = null, previewImageRes = null)
        _outfit.value = clean
        _decomposedSlots.value = clean.items.mapIndexed { index, item ->
            DecomposedGarmentSlot(
                id = "wardrobe_${item.id}_$index", name = item.name, role = item.category,
                spec = listOf(item.subcategory, item.color, item.season).filter { it.isNotBlank() }.joinToString(" · "),
                imageRes = item.imageRes, imageUri = item.imageUri, imageUrl = item.imageUrl,
                category = item.category, wardrobeItemId = item.id
            )
        }
        viewModelScope.launch {
            _currentFeedback.value = feedbackRepository.getFeedback(clean)
            loadCachedOutfitPreview(clean)
        }
    }

    fun wearCurrentRecommendation(onFinished: (String?) -> Unit) {
        val current = _outfit.value ?: return
        if (current.items.isEmpty()) {
            onFinished("Add clothing to your wardrobe before marking a look as worn.")
            return
        }
        viewModelScope.launch {
            runCatching {
                val outfitId = if (current.id > 0L) current.id else outfitRepository.saveOutfit(current)
                outfitRepository.recordOutfitWorn(outfitId)
                _outfit.value = current.copy(id = outfitId)
            }.onSuccess { onFinished(null) }
                .onFailure { onFinished(it.message ?: "Couldn't record this outfit as worn.") }
        }
    }

    fun swapSlotItem(slotId: String, newItem: ClothingItem) {
        val oldItemId = _decomposedSlots.value.firstOrNull { it.id == slotId }?.wardrobeItemId
        val updated = _decomposedSlots.value.map { slot ->
            if (slot.id == slotId) {
                slot.copy(
                    name = newItem.name,
                    spec = "${newItem.fabric} • ${newItem.color}",
                    imageRes = newItem.imageRes,
                    imageUri = newItem.imageUri,
                    imageUrl = newItem.imageUrl,
                    wardrobeItemId = newItem.id
                )
            } else {
                slot
            }
        }
        _decomposedSlots.value = updated
        val updatedOutfit = _outfit.value?.copy(
            score = 99,
            items = _outfit.value?.items.orEmpty().filterNot { it.id == oldItemId } + newItem,
            previewImageUri = null,
            previewImageRes = null
        )
        _outfit.value = updatedOutfit
        updatedOutfit?.let { changed -> viewModelScope.launch { loadCachedOutfitPreview(changed) } }
    }

    fun saveRecommendation(onSaved: () -> Unit) {
        val current = _outfit.value ?: return
        if (current.items.isEmpty()) return
        viewModelScope.launch {
            outfitRepository.saveOutfit(current.copy(id = 0L, title = "Saved: ${current.title}"))
            onSaved()
        }
    }

    fun generateAiRecommendation(onFinished: (Boolean, Boolean) -> Unit) {
        if (_generatingAiLook.value) return
        viewModelScope.launch {
            _generatingAiLook.value = true
            try {
                val suggestion = getDailyRecommendationUseCase.generateAiRecommendation()
                if (suggestion != null) {
                    _outfit.value = suggestion.copy(previewImageUri = null, previewImageRes = null)
                    _currentFeedback.value = feedbackRepository.getFeedback(suggestion)
                    _decomposedSlots.value = suggestion.items.mapIndexed { index, item ->
                        DecomposedGarmentSlot(
                            id = "wardrobe_${item.id}_$index", name = item.name, role = item.category,
                            spec = listOf(item.subcategory, item.color, item.season).filter { it.isNotBlank() }.joinToString(" · "),
                            imageRes = item.imageRes, imageUri = item.imageUri, imageUrl = item.imageUrl,
                            category = item.category, wardrobeItemId = item.id
                        )
                    }
                    loadCachedOutfitPreview(suggestion)
                }
                onFinished(suggestion != null, suggestion?.isAiGenerated == true)
            } catch (_: Exception) {
                onFinished(false, false)
            } finally {
                _generatingAiLook.value = false
            }
        }
    }

    fun retryOutfitPreview() {
        val current = _outfit.value ?: return
        viewModelScope.launch { generateAiOutfitPreview(current) }
    }

    /** Reads a successful preview only. This never starts an AI request. */
    private suspend fun loadCachedOutfitPreview(outfit: Outfit) {
        val cacheKey = outfit.previewCacheKey()
        val cached = executeTryOnUseCase.getCachedOutfitPreview(cacheKey)
        if (cached != null && _outfit.value?.previewCacheKey() == cacheKey) {
            _outfit.value = _outfit.value?.copy(previewImageUri = cached, previewImageRes = null)
            _outfitPreviewError.value = null
        }
    }

    /** Explicit user action only: generates an AI full-body image or reuses its Room cache. */
    private suspend fun generateAiOutfitPreview(outfit: Outfit) {
        val cacheKey = outfit.previewCacheKey()
        previewMutex.withLock {
            val cached = executeTryOnUseCase.getCachedOutfitPreview(cacheKey)
            if (cached != null) {
                if (_outfit.value?.previewCacheKey() == cacheKey) {
                    _outfit.value = _outfit.value?.copy(previewImageUri = cached, previewImageRes = null)
                }
                _outfitPreviewError.value = null
                return
            }
            if (outfit.items.isEmpty()) {
                _outfitPreviewError.value = "Add wardrobe items before requesting an AI full-body try-on."
                return
            }
            if (cacheKey in quotaBlockedPreviewKeys) {
                _outfitPreviewError.value = "AI Try-On is temporarily unavailable because the generation limit has been reached."
                return
            }
            if (!isOnline.value) {
                _outfitPreviewError.value = "You're offline. Your wardrobe preview is still available; connect to request an AI try-on."
                return
            }
            _generatingOutfitPreview.value = true
            _outfitPreviewError.value = null
            try {
                val modelImage = if (_userProfile.value?.gender.equals("female", ignoreCase = true)) {
                    WearWiseDrawables.TryOnCasualSmart
                } else {
                    WearWiseDrawables.TryOnModel
                }
                val imagePath = executeTryOnUseCase.generateOutfitPreview(outfit, modelImage)
                if (_outfit.value?.previewCacheKey() == cacheKey) {
                    _outfit.value = _outfit.value?.copy(previewImageUri = imagePath, previewImageRes = null)
                }
            } catch (error: Exception) {
                if (isQuotaError(error)) quotaBlockedPreviewKeys += cacheKey
                _outfitPreviewError.value = friendlyTryOnError(error)
            } finally {
                _generatingOutfitPreview.value = false
            }
        }
    }

    private fun friendlyTryOnError(error: Throwable): String {
        val detail = tryOnErrorDetail(error)
        return when {
            detail.contains("quota") || detail.contains("resource_exhausted") ->
                "AI Try-On is temporarily unavailable because the generation limit has been reached."
            detail.contains("rate limit") || detail.contains("http 429") ->
                "AI Try-On is receiving too many requests. Please wait a moment before trying again."
            detail.contains("http 401") || detail.contains("http 403") || detail.contains("api key") ->
                "AI Try-On couldn't authenticate. Check your Gemini API key in Profile."
            detail.contains("connect") || detail.contains("network") || detail.contains("timeout") || detail.contains("internet") ->
                "AI Try-On couldn't reach Gemini. Check your connection and try again."
            else -> "AI Try-On couldn't create this image. Check the wardrobe photos and try again."
        }
    }

    private fun isQuotaError(error: Throwable): Boolean =
        tryOnErrorDetail(error).let { it.contains("quota") || it.contains("resource_exhausted") }

    private fun tryOnErrorDetail(error: Throwable): String =
        generateSequence(error) { it.cause }.joinToString(" ") { it.message.orEmpty() }.lowercase()

    fun shuffleRecommendation() {
        generateAiRecommendation { _, _ -> }
    }
}

@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    plannerViewModel: PlannerViewModel,
    onNavigateToCloset: () -> Unit,
    onNavigateToAvatar: () -> Unit,
    onNavigateToPlanner: () -> Unit,
    onNavigateToProfile: () -> Unit,
    onNavigateToFeedback: () -> Unit,
    onNavigateToCommunity: () -> Unit = {}
) {
    val context = LocalContext.current
    val outfitState by viewModel.outfit.collectAsState()
    val plannerSuggestion by plannerViewModel.activeRecommendation.collectAsState()
    val plannerWeather by plannerViewModel.weather.collectAsState()
    val plannerSchedules by plannerViewModel.schedules.collectAsState()
    val plannerFahrenheit by plannerViewModel.fahrenheit.collectAsState()
    val generatingAiLook by viewModel.generatingAiLook.collectAsState()
    val generatingOutfitPreview by viewModel.generatingOutfitPreview.collectAsState()
    val outfitPreviewError by viewModel.outfitPreviewError.collectAsState()
    val userProfileState by viewModel.userProfile.collectAsState()
    val decomposedSlots by viewModel.decomposedSlots.collectAsState()
    val allWardrobeItems by viewModel.allWardrobeItems.collectAsState()

    var activeSwapSlot by remember { mutableStateOf<DecomposedGarmentSlot?>(null) }

    val userName = userProfileState?.firstName?.trim()?.takeIf(String::isNotEmpty) ?: "there"
    val outfit = if (plannerSuggestion != null) {
        val suggestion = plannerSuggestion!!
        val pieceScore = (65 + suggestion.items.size * 8).coerceAtMost(95)
        val candidate = Outfit(
            title = suggestion.title,
            occasion = suggestion.occasion,
            style = "Weather-ready",
            rationale = suggestion.reason,
            weatherTag = suggestion.conditionSummary,
            items = suggestion.items,
            score = pieceScore,
            occasionFitScore = pieceScore,
            thermalSyncScore = (pieceScore + if (suggestion.conditionSummary.isNotBlank()) 3 else -5).coerceIn(0, 100),
            colorHarmonyScore = (pieceScore - (suggestion.items.map { it.color.lowercase() }.distinct().size - 2).coerceAtLeast(0) * 4).coerceIn(0, 100),
            ownerUid = suggestion.items.firstOrNull()?.ownerUid.orEmpty()
        )
        // Preserve the asynchronously generated preview while the planner suggestion remains active.
        candidate.copy(
            previewImageUri = outfitState
                ?.takeIf { it.previewCacheKey() == candidate.previewCacheKey() }
                ?.previewImageUri
        )
    } else {
        outfitState ?: return
    }
    LaunchedEffect(plannerSuggestion?.date, plannerSuggestion?.title, plannerSuggestion?.items?.map { it.id }) {
        if (plannerSuggestion != null) viewModel.selectRecommendation(outfit)
    }
    val currentFeedback by viewModel.currentFeedback.collectAsState()
    var feedbackComment by remember(currentFeedback?.feedbackId, currentFeedback?.comment) { mutableStateOf(currentFeedback?.comment.orEmpty()) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(DarkNavyBg)
            .testTag("home_screen")
    ) {
        WearWiseTopBar(
            title = "WEARWISE",
            subtitle = "AI COUTURE",
            userAvatarRes = WearWiseDrawables.UserAvatar,
            onAvatarClick = onNavigateToProfile
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 10.dp)
        ) {
            WearWiseButton(
                text = "Explore style community",
                onClick = onNavigateToCommunity,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(10.dp))

            // Greeting follows the currently signed-in user's profile.
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(CoutureAmber)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "AI STYLIST ACTIVE",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp,
                            color = CoutureAmber
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Good Morning,\n$userName",
                        fontSize = 26.sp,
                        fontWeight = FontWeight.ExtraBold,
                        lineHeight = 32.sp,
                        color = TextPrimary
                    )
                }

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(CardElevated)
                        .border(1.dp, CardBorder, RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = null,
                            tint = CoutureAmber,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Column {
                            Text(
                                text = if (plannerSuggestion != null) "Today" else "${outfit.score}%",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = TextPrimary
                            )
                            Text(
                                text = if (plannerSuggestion != null) "Weather" else "Match",
                                fontSize = 9.sp,
                                color = TextMuted
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Weather & Schedule Strip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clickable { onNavigateToPlanner() }
                        .clip(RoundedCornerShape(12.dp))
                        .background(CardElevated)
                        .border(1.dp, CardBorder, RoundedCornerShape(12.dp))
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(homeWeatherEmoji(plannerWeather?.weatherCode), fontSize = 14.sp)
                        Spacer(modifier = Modifier.width(6.dp))
                        Column {
                            val temperature = plannerWeather?.temperatureC?.let {
                                val shown = if (plannerFahrenheit) it * 9.0 / 5.0 + 32.0 else it
                                "${shown.toInt()}°${if (plannerFahrenheit) "F" else "C"}"
                            } ?: "Weather"
                            Text(
                                "$temperature · ${plannerWeather?.weatherCode?.let(com.example.domain.model.WeatherDescriptions::describe) ?: "Set location in Planner"}",
                                fontSize = 10.sp, fontWeight = FontWeight.Medium, color = TextSecondary, maxLines = 1
                            )
                            Text(plannerWeather?.location?.displayName ?: "Choose a weather location", fontSize = 8.sp, color = TextMuted, maxLines = 1)
                        }

                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(CardElevated)
                        .border(1.dp, CardBorder, RoundedCornerShape(12.dp))
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.CalendarMonth, contentDescription = null, tint = RoyalElectricViolet, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        val today = java.time.LocalDate.now().toString()
                        val nextPlan = plannerSchedules.filter { it.dateIso >= today }.minByOrNull { it.dateIso }
                        Text(
                            nextPlan?.let {
                                val hour = it.activityTimeMinutes / 60
                                val minute = (it.activityTimeMinutes % 60).toString().padStart(2, '0')
                                "Next: %02d:%s %s".format(hour, minute, it.occasion)
                            } ?: "No planned events",
                            fontSize = 10.sp, fontWeight = FontWeight.Medium, color = TextSecondary, maxLines = 1
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            // An empty planner selection is an explicit empty state. Every real outfit uses
            // the complete shared stylist card below.
            if (plannerSuggestion != null && outfit.items.isEmpty()) {
                WearWiseCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp)) {
                        val today = java.time.LocalDate.now().toString()
                        Text(
                            if (plannerSuggestion!!.date == today) "TODAY'S RECOMMENDED OUTFIT"
                            else "RECOMMENDED OUTFIT · ${plannerSuggestion!!.date}",
                            color = CoutureAmber, fontSize = 10.sp, fontWeight = FontWeight.Bold
                        )
                        Text(plannerSuggestion!!.title, color = TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 5.dp))
                        if (plannerSuggestion!!.items.isNotEmpty()) {
                            androidx.compose.foundation.lazy.LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(vertical = 9.dp)) {
                                items(plannerSuggestion!!.items, key = { it.id }) { item ->
                                    Column(Modifier.width(72.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                        val image: Any? = item.imageUri ?: item.imageUrl ?: item.imageRes ?: item.catalogAssetName?.let {
                                            context.resources.getIdentifier(it, "drawable", context.packageName).takeIf { id -> id != 0 }
                                        }
                                        if (image != null) AsyncImage(image, item.name, Modifier.size(62.dp).clip(RoundedCornerShape(10.dp)), contentScale = ContentScale.Crop)
                                        Text(item.name, color = TextSecondary, fontSize = 9.sp, maxLines = 2)
                                    }
                                }
                            }
                        } else {
                            Text("Add suitable items to your wardrobe to get a complete outfit.", color = TextSecondary, fontSize = 11.sp, modifier = Modifier.padding(vertical = 6.dp))
                        }
                        Text(plannerSuggestion!!.reason, color = TextSecondary, fontSize = 11.sp, lineHeight = 16.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 6.dp)) {
                            androidx.compose.material3.TextButton(
                                onClick = {
                                    plannerViewModel.saveWeatherRecommendation(plannerSuggestion!!) { created ->
                                        Toast.makeText(context, if (created) "Weather recommendation saved" else "This recommendation is already saved", Toast.LENGTH_SHORT).show()
                                    }
                                },
                                enabled = plannerSuggestion!!.items.isNotEmpty()
                            ) { Text("Save outfit") }
                            androidx.compose.material3.TextButton(onClick = onNavigateToPlanner) { Text("Open Planner") }
                        }
                    }
                }
            } else {
                WearWiseOutfitCard(
                    outfit = outfit,
                    onWearThis = {
                        viewModel.wearCurrentRecommendation { error ->
                            Toast.makeText(context, error ?: "Look logged as today's ensemble!", Toast.LENGTH_SHORT).show()
                        }
                    },
                    onTryAnother = {
                        if (plannerSuggestion != null) plannerViewModel.generateAnother()
                        else viewModel.shuffleRecommendation()
                    },
                    isGeneratingPreview = generatingOutfitPreview,
                    previewError = outfitPreviewError,
                    onGeneratePreview = viewModel::retryOutfitPreview
                )
            }

            if (outfit.items.isNotEmpty()) {
                Row(modifier = Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                    Text("Helpful?", color = TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                    Text(if (currentFeedback?.reaction == "LIKE") "♥ Liked" else "♡ Like", color = if (currentFeedback?.reaction == "LIKE") CoutureAmber else TextPrimary, modifier = Modifier.clickable { viewModel.submitFeedback(reaction = if (currentFeedback?.reaction == "LIKE") null else "LIKE") }.padding(8.dp))
                    Text(if (currentFeedback?.reaction == "DISLIKE") "● Disliked" else "○ Dislike", color = if (currentFeedback?.reaction == "DISLIKE") RoyalElectricViolet else TextPrimary, modifier = Modifier.clickable { viewModel.submitFeedback(reaction = if (currentFeedback?.reaction == "DISLIKE") null else "DISLIKE") }.padding(8.dp))
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                    (1..5).forEach { star ->
                        Text(if ((currentFeedback?.rating ?: 0) >= star) "★" else "☆", color = CoutureAmber, fontSize = 26.sp,
                            modifier = Modifier.clickable { viewModel.submitFeedback(rating = star) }.padding(horizontal = 5.dp, vertical = 3.dp))
                    }
                }
                OutlinedTextField(value = feedbackComment, onValueChange = { feedbackComment = it.take(1000) },
                    label = { Text("Add an optional note", color = TextSecondary, fontSize = 12.sp) },
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp), maxLines = 2)
                Text("SAVE FEEDBACK", color = CoutureAmber, fontSize = 11.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.align(Alignment.End).clickable { viewModel.submitFeedback(comment = feedbackComment) }.padding(vertical = 5.dp))
                Text("VIEW FEEDBACK HISTORY & STYLE INSIGHTS", color = CoutureAmber, fontSize = 11.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.align(Alignment.CenterHorizontally).clickable(onClick = onNavigateToFeedback).padding(vertical = 8.dp))
            }

            if (allWardrobeItems.isNotEmpty() && plannerSuggestion == null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(CardElevated)
                        .border(1.dp, CardBorder, RoundedCornerShape(14.dp))
                        .clickable(enabled = !generatingAiLook) {
                            viewModel.generateAiRecommendation { success, aiEnhanced ->
                                val message = when {
                                    !success -> "Add clothing to your wardrobe to get a match."
                                    aiEnhanced -> "Gemini outfit match ready"
                                    else -> "Gemini is unavailable. Showing your offline wardrobe match."
                                }
                                Toast.makeText(context, message, Toast.LENGTH_LONG).show()
                            }
                        }
                        .padding(14.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(if (generatingAiLook) "AI IS STYLING YOUR WARDROBE..." else "ASK AI TO STYLE MY WARDROBE", color = CoutureAmber, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
                Text("When you request an AI look, clothing names and details are sent to Gemini.", color = TextSecondary, fontSize = 10.sp, modifier = Modifier.padding(top = 5.dp))
            }

            if (outfit.items.isNotEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(CardElevated)
                        .border(1.dp, CardBorder, RoundedCornerShape(14.dp))
                        .clickable {
                                    if (plannerSuggestion != null) {
                                        plannerViewModel.saveWeatherRecommendation(plannerSuggestion!!) { created ->
                                            Toast.makeText(context, if (created) "Weather recommendation saved" else "This recommendation is already saved", Toast.LENGTH_SHORT).show()
                                        }
                                    } else {
                                        viewModel.saveRecommendation {
                                            Toast.makeText(context, "Wardrobe look saved", Toast.LENGTH_SHORT).show()
                                        }
                            }
                        }
                        .padding(14.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text("SAVE THIS WARDROBE LOOK", color = CoutureAmber, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Garment Decomposition Section
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "GARMENT DECOMPOSITION",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp,
                    color = CoutureAmber
                )
                Text(
                    text = "${decomposedSlots.size} IN-CLOSET ITEMS",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextMuted
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Dynamic Garment Rows
            decomposedSlots.forEach { slot ->
                DecomposedGarmentItem(
                    slot = slot,
                    onSwap = {
                        activeSwapSlot = slot
                    }
                )
                Spacer(modifier = Modifier.height(8.dp))
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }

    // Garment Swap Dialog
    activeSwapSlot?.let { slot ->
        GarmentSwapDialog(
            currentSlotTitle = slot.role,
            initialCategory = slot.category,
            allGarments = allWardrobeItems,
            onGarmentSelected = { newItem ->
                viewModel.swapSlotItem(slot.id, newItem)
                Toast.makeText(context, "Swapped with ${newItem.name}!", Toast.LENGTH_SHORT).show()
            },
            onDismiss = { activeSwapSlot = null }
        )
    }
}

private fun homeWeatherEmoji(code: Int?): String = when (code) {
    0 -> "\u2600\uFE0F"
    1, 2 -> "\uD83C\uDF24\uFE0F"
    3 -> "\u2601\uFE0F"
    45, 48 -> "\uD83C\uDF2B\uFE0F"
    51, 53, 55, 56, 57, 61, 63, 65, 66, 67, 80, 81, 82 -> "\uD83C\uDF27\uFE0F"
    71, 73, 75, 77, 85, 86 -> "\u2744\uFE0F"
    95, 96, 99 -> "\u26C8\uFE0F"
    else -> "\u2601\uFE0F"
}

@Composable
private fun DecomposedGarmentItem(
    slot: DecomposedGarmentSlot,
    onSwap: () -> Unit
) {
    WearWiseCard(
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(CardElevated)
                ) {
                    if (slot.imageRes != null) {
                        Image(
                            painter = painterResource(id = slot.imageRes),
                            contentDescription = slot.name,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else if (!slot.imageUri.isNullOrEmpty() || !slot.imageUrl.isNullOrEmpty()) {
                        AsyncImage(
                            model = slot.imageUri ?: slot.imageUrl,
                            contentDescription = slot.name,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = slot.name,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(CardBorder)
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = slot.role,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                color = RoyalElectricViolet
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = slot.spec,
                        fontSize = 11.sp,
                        color = TextSecondary
                    )
                }
            }

            IconButton(onClick = onSwap) {
                Icon(
                    imageVector = Icons.Default.SwapHoriz,
                    contentDescription = "Swap garment",
                    tint = CoutureAmber,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}
