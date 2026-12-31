package com.example.presentation.wardrobe

import android.Manifest
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import coil.compose.AsyncImage
import com.example.data.local.ApiKeyManager
import com.example.data.media.TryOnFileStore
import com.example.data.remote.GeminiClient
import com.example.domain.model.ClothingItem
import com.example.domain.model.WardrobeTaxonomy
import com.example.domain.usecase.ManageWardrobeUseCase
import com.example.presentation.common.WearWiseDrawables
import com.example.presentation.common.WearWiseTopBar
import com.example.ui.theme.CardBorder
import com.example.ui.theme.CardElevated
import com.example.ui.theme.CoutureAmber
import com.example.ui.theme.DarkNavyBg
import com.example.ui.theme.RoyalElectricViolet
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.isGranted
import com.google.accompanist.permissions.rememberPermissionState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import retrofit2.HttpException
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import org.json.JSONObject

data class WardrobeSuggestion(
    val name: String = "",
    val collection: String = "Unisex",
    val category: String,
    val subcategory: String,
    val color: String,
    val pattern: String,
    val secondaryColors: String = "",
    val brand: String = "",
    val season: String = "All Season",
    val occasion: String = "Everyday",
    val description: String,
    val fabric: String = "",
    val requiresReview: Boolean = false
)

enum class BatchRecognitionStatus { QUEUED, RECOGNIZING, RECOGNIZED, FAILED, SAVED }

data class BatchRecognitionItem(
    val id: String,
    val imagePath: String,
    val status: BatchRecognitionStatus = BatchRecognitionStatus.QUEUED,
    val suggestion: WardrobeSuggestion? = null,
    val error: String? = null
)

class WardrobeViewModel(
    private val manageWardrobeUseCase: ManageWardrobeUseCase,
    private val fileStore: TryOnFileStore? = null,
    private val apiKeyManager: ApiKeyManager? = null
) : ViewModel() {
    val items: StateFlow<List<ClothingItem>> = manageWardrobeUseCase.getAllItems()
        .stateIn(viewModelScope, kotlinx.coroutines.flow.SharingStarted.WhileSubscribed(5_000), emptyList())
    val syncMessage: StateFlow<String?> = manageWardrobeUseCase.syncMessage
    val uploadProgress: StateFlow<Float?> = manageWardrobeUseCase.uploadProgress
    private val _saving = MutableStateFlow(false)
    val saving = _saving.asStateFlow()
    private val _suggesting = MutableStateFlow(false)
    val suggesting = _suggesting.asStateFlow()
    private val _recognitionStatus = MutableStateFlow<String?>(null)
    val recognitionStatus = _recognitionStatus.asStateFlow()
    private val _error = MutableStateFlow<String?>(null)
    val error = _error.asStateFlow()
    private var recognitionJob: Job? = null
    private var recognitionToken = 0L
    private val _batchItems = MutableStateFlow<List<BatchRecognitionItem>>(emptyList())
    val batchItems: StateFlow<List<BatchRecognitionItem>> = _batchItems.asStateFlow()
    private var batchJob: Job? = null

    fun clearError() { _error.value = null; _recognitionStatus.value = null }
    fun setError(message: String) { _error.value = message }
    suspend fun persistPhoto(uri: String): String = manageWardrobeUseCase.persistClothingImage(uri)

    fun save(item: ClothingItem, existingId: Long? = null, onDone: (Boolean) -> Unit) {
        if (_saving.value) return
        viewModelScope.launch {
            _saving.value = true
            _error.value = null
            try {
                if (existingId == null) manageWardrobeUseCase.addItem(item)
                else manageWardrobeUseCase.updateItem(item.copy(id = existingId))
                onDone(true)
            } catch (e: Exception) {
                _error.value = e.message ?: "Could not save the clothing item."
                onDone(false)
            } finally { _saving.value = false }
        }
    }

    fun saveClothingBatch(items: List<ClothingItem>, onDone: (Int, String?) -> Unit) {
        if (_saving.value) return
        viewModelScope.launch {
            _saving.value = true
            _error.value = null
            var saved = 0
            try {
                items.forEach { item ->
                    manageWardrobeUseCase.addItem(item)
                    saved++
                }
                onDone(saved, null)
            } catch (e: Exception) {
                val message = e.message ?: "Could not save all clothing items."
                _error.value = if (saved > 0) "$saved item(s) saved; the next item failed: $message" else message
                onDone(saved, message)
            } finally { _saving.value = false }
        }
    }

    fun toggleFavorite(item: ClothingItem) {
        viewModelScope.launch { manageWardrobeUseCase.toggleFavorite(item.id, !item.isFavorite) }
    }
    fun delete(item: ClothingItem) { viewModelScope.launch { manageWardrobeUseCase.deleteItem(item.id) } }

    fun suggestFromPhoto(path: String, onSuggestion: (WardrobeSuggestion) -> Unit) {
        analyzePhoto(path) { result -> result.getOrNull()?.let(onSuggestion) }
    }

    fun analyzePhoto(path: String, onResult: (Result<WardrobeSuggestion>) -> Unit) {
        val token = ++recognitionToken
        recognitionJob?.cancel()
        recognitionJob = viewModelScope.launch {
            _suggesting.value = true
            _error.value = null
            _recognitionStatus.value = null
            val result = runCatching {
                val key = apiKeyManager?.getEffectiveApiKey().orEmpty()
                require(key.isNotBlank()) {
                    "AI recognition is unavailable because no Gemini API key is configured. You can continue adding clothing manually."
                }
                val image = withContext(Dispatchers.IO) {
                    fileStore?.encodeForApi(path)
                } ?: error("Image analysis is unavailable.")
                val response = GeminiClient.analyzeClothing(
                    key,
                    batchRecognitionPrompt(),
                    image.mimeType,
                    image.base64Data
                )
                parseWardrobeSuggestion(response)
            }
            if (token != recognitionToken) return@launch
            result.onSuccess {
                _recognitionStatus.value = "Clothing information generated successfully."
            }.onFailure {
                _error.value = it.message ?: "Image analysis failed. Enter the details manually."
            }
            _suggesting.value = false
            onResult(result)
        }
    }

    fun startBatch(paths: List<String>) {
        batchJob?.cancel()
        val unique = paths.distinct()
        _batchItems.value = unique.mapIndexed { index, path -> BatchRecognitionItem("$index:$path", path, status = BatchRecognitionStatus.QUEUED) }
        batchJob = viewModelScope.launch {
            val key = apiKeyManager?.getEffectiveApiKey().orEmpty()
            if (key.isBlank()) {
                _batchItems.update { list -> list.map { it.copy(status = BatchRecognitionStatus.FAILED, error = "No Gemini API key is configured.") } }
                return@launch
            }
            val limiter = Semaphore(2)
            _batchItems.value.map { item ->
                async(Dispatchers.IO) {
                    limiter.withPermit { recognizeBatchItem(item, key) }
                }
            }.awaitAll()
        }
    }

    fun startAutoBatch(paths: List<String>) {
        val unique = paths.distinct()
        viewModelScope.launch {
            _batchItems.value = unique.mapIndexed { index, path -> BatchRecognitionItem("$index:$path", path, status = BatchRecognitionStatus.QUEUED) }
            val key = apiKeyManager?.getEffectiveApiKey().orEmpty()
            if (key.isBlank()) {
                _batchItems.update { list -> list.map { it.copy(status = BatchRecognitionStatus.FAILED, error = "No Gemini API key is configured.") } }
                return@launch
            }
            val limiter = Semaphore(2)
            _batchItems.value.map { item ->
                async(Dispatchers.IO) {
                    limiter.withPermit { recognizeBatchItem(item, key) }
                }
            }.awaitAll()
            _batchItems.value.forEach { item ->
                if (item.status != BatchRecognitionStatus.RECOGNIZED && item.status != BatchRecognitionStatus.SAVED && item.status != BatchRecognitionStatus.FAILED) {
                    _batchItems.update { list -> list.map { if (it.id == item.id) it.copy(status = BatchRecognitionStatus.FAILED, error = "Timeout or no result") else it } }
                }
            }
        }
    }

    fun addBatchPaths(paths: List<String>) {
        val newPaths = paths.filterNot { path -> _batchItems.value.any { it.imagePath == path } }.distinct()
        if (newPaths.isEmpty()) return
        val added = newPaths.mapIndexed { index, path -> BatchRecognitionItem("${System.nanoTime()}:$index:$path", path, status = BatchRecognitionStatus.QUEUED) }
        _batchItems.update { it + added }
        val key = apiKeyManager?.getEffectiveApiKey().orEmpty()
        if (key.isNotBlank()) {
            viewModelScope.launch {
                val limiter = Semaphore(2)
                added.map { item -> async(Dispatchers.IO) { limiter.withPermit { recognizeBatchItem(item, key) } } }.awaitAll()
            }
        }
    }

    private suspend fun recognizeBatchItem(item: BatchRecognitionItem, key: String) {
        _batchItems.update { list -> list.map { if (it.id == item.id) it.copy(status = BatchRecognitionStatus.RECOGNIZING, error = null) else it } }
        try {
            val image = fileStore?.encodeForApi(item.imagePath) ?: error("The image could not be read.")
            val prompt = batchRecognitionPrompt()
            val result = GeminiClient.analyzeClothing(key, prompt, image.mimeType, image.base64Data)
            val suggestion = parseWardrobeSuggestion(result)
            _batchItems.update { list -> list.map { if (it.id == item.id) it.copy(status = BatchRecognitionStatus.RECOGNIZED, suggestion = suggestion) else it } }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val message = GeminiClient.describeConnectionFailure(e, key, "clothing recognition")
            _batchItems.update { list -> list.map { if (it.id == item.id) it.copy(status = BatchRecognitionStatus.FAILED, error = message) else it } }
        }
    }

    fun retryBatch(id: String) {
        val item = _batchItems.value.firstOrNull { it.id == id } ?: return
        val key = apiKeyManager?.getEffectiveApiKey().orEmpty()
        if (key.isBlank()) {
            _batchItems.update { list -> list.map { if (it.id == id) it.copy(error = "No Gemini API key is configured.") else it } }
            return
        }
        viewModelScope.launch { recognizeBatchItem(item, key) }
    }

    fun retryItem(id: String) {
        val item = _batchItems.value.firstOrNull { it.id == id } ?: return
        val key = apiKeyManager?.getEffectiveApiKey().orEmpty()
        if (key.isBlank()) {
            _batchItems.update { list -> list.map { if (it.id == id) it.copy(error = "No Gemini API key is configured.") else it } }
            return
        }
        viewModelScope.launch { recognizeBatchItem(item, key) }
    }



    fun removeBatch(id: String) { _batchItems.update { it.filterNot { item -> item.id == id } } }
    fun updateBatchSuggestion(id: String, suggestion: WardrobeSuggestion) {
        _batchItems.update { list -> list.map { if (it.id == id) it.copy(status = BatchRecognitionStatus.RECOGNIZED, suggestion = suggestion, error = null) else it } }
    }
    fun clearBatch() { batchJob?.cancel(); batchJob = null; _batchItems.value = emptyList() }

    fun saveBatch(items: List<BatchRecognitionItem>, onDone: (Int, List<String>) -> Unit) {
        viewModelScope.launch {
            val failures = mutableListOf<String>()
            var saved = 0
            items.forEach { batch ->
                val suggestion = batch.suggestion
                if (suggestion == null || suggestion.requiresReview || suggestion.category.isBlank() || suggestion.subcategory.isBlank()) {
                    failures += "${suggestion?.name ?: "Image"}: review required"
                } else {
                    try {
                        manageWardrobeUseCase.addItem(suggestion.toClothingItem(batch.imagePath))
                        _batchItems.update { list -> list.map { if (it.id == batch.id) it.copy(status = BatchRecognitionStatus.SAVED) else it } }
                        saved++
                    } catch (e: Exception) { failures += "${suggestion.name}: ${e.message ?: "save failed"}" }
                }
            }
            onDone(saved, failures)
        }
    }

    private fun keyIsMissing(error: Exception): Boolean =
        error.message.orEmpty().contains("no Gemini API key", ignoreCase = true)

    private fun parseWardrobeSuggestion(raw: String): WardrobeSuggestion {
        val jsonText = raw.substringAfter('{', "").substringBeforeLast('}', "")
        require(jsonText.isNotBlank()) { "AI returned an invalid clothing response." }
        val json = JSONObject("{$jsonText}")
        fun value(key: String): String = json.optString(key, "").trim().takeUnless { it.equals("null", true) }.orEmpty()
        val categoryText = value("category")
        val category = WardrobeTaxonomy.categories.keys.firstOrNull { it.equals(categoryText, true) }
            ?: WardrobeTaxonomy.categories.keys.firstOrNull { categoryText.contains(it, true) }
            ?: ""
        val typeText = value("subcategory")
        val subcategory = WardrobeTaxonomy.categories[category].orEmpty().firstOrNull {
            it.equals(typeText, true) || typeText.contains(it, true) || it.contains(typeText, true)
        }.orEmpty()
        val collection = listOf("Men", "Women", "Unisex").firstOrNull { it.equals(value("collection"), true) } ?: "Unisex"
        val season = WardrobeTaxonomy.seasons.firstOrNull { it.equals(value("season"), true) } ?: "All Season"
        val occasion = WardrobeTaxonomy.occasions.firstOrNull { it.equals(value("occasion"), true) } ?: "Everyday"
        val name = value("name")
        val color = value("color")
        val secondaryColors = value("secondaryColors").takeIf { it.isNotBlank() }?.split(",")?.map { it.trim() }?.filter { it.isNotBlank() }?.joinToString(",").orEmpty()
        val pattern = value("pattern").ifBlank { "Solid" }
        val patternEnum = when (pattern.lowercase()) {
            "striped" -> "Striped"
            "checked" -> "Checked"
            "floral" -> "Floral"
            "printed" -> "Printed"
            "graphic" -> "Graphic"
            "camouflage" -> "Camouflage"
            "denim texture" -> "Denim texture"
            "other" -> "Other"
            else -> pattern
        }
        require(name.isNotBlank() && color.isNotBlank()) { "AI did not return a usable clothing name and color." }
        val rawCategory = categoryText.lowercase()
        val uncertain = rawCategory.isBlank() || categoryText.equals("unknown", true) || subcategory.isBlank()
        return WardrobeSuggestion(
            name = name,
            collection = collection,
            category = category,
            subcategory = subcategory,
            color = color,
            pattern = patternEnum,
            secondaryColors = if (secondaryColors.isNotBlank()) secondaryColors else "",
            brand = value("brand"),
            season = season,
            occasion = occasion,
            description = value("description"),
            fabric = value("fabric"),
            requiresReview = uncertain
        )
    }

    private fun batchRecognitionPrompt() = """
        Analyze the single visible clothing item in this image. Return ONLY one valid JSON object with exactly these keys:
        name, collection, category, subcategory, color, secondaryColors, pattern, brand, fabric, season, occasion, description.
        Use only these existing WearWise categories: ${WardrobeTaxonomy.categories.keys.joinToString(", ")}.
        Use a subcategory from the matching WearWise taxonomy: ${WardrobeTaxonomy.categories.entries.joinToString("; ") { "${it.key}: ${it.value.joinToString(", ")}" }}.
        Use collection Men, Women, or Unisex; season one of ${WardrobeTaxonomy.seasons.joinToString()}; occasion one of ${WardrobeTaxonomy.occasions.joinToString()}.
        secondaryColors should be a comma-separated list of visually identifiable secondary colors, or empty string if none.
        pattern should be one of: Plain, Striped, Checked, Floral, Printed, Graphic, Camouflage, Denim texture, or Other.
        Do not guess brand, size, price, exact fabric composition, or any detail not visually identifiable. Use empty strings for unknown optional values. If category or subcategory is uncertain, use empty strings so the user can review it. Keep description concise and do not use markdown.
    """.trimIndent()
}

private fun WardrobeSuggestion.toClothingItem(imagePath: String) = ClothingItem(
    name = name, collection = collection, category = category, subcategory = subcategory,
    color = color, pattern = pattern, brand = brand, fabric = fabric,
    season = season, occasion = occasion, style = occasion, description = description,
    imageUri = imagePath, createdAt = System.currentTimeMillis()
)

@OptIn(ExperimentalPermissionsApi::class)
@Composable
fun WardrobeScreen(
    viewModel: WardrobeViewModel,
    onNavigateToProfile: () -> Unit,
    onUseInTryOn: (ClothingItem) -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val items by viewModel.items.collectAsState()
    val syncMessage by viewModel.syncMessage.collectAsState()
    val uploadProgress by viewModel.uploadProgress.collectAsState()
    val saving by viewModel.saving.collectAsState()
    val suggesting by viewModel.suggesting.collectAsState()
    val recognitionStatus by viewModel.recognitionStatus.collectAsState()
    val error by viewModel.error.collectAsState()
    var search by remember { mutableStateOf("") }
    var collection by remember { mutableStateOf("All") }
    var category by remember { mutableStateOf("All") }
    var subcategory by remember { mutableStateOf("All types") }
    var color by remember { mutableStateOf("All colors") }
    var season by remember { mutableStateOf("All seasons") }
    var occasion by remember { mutableStateOf("All occasions") }
    var brand by remember { mutableStateOf("All brands") }
    var favoritesOnly by remember { mutableStateOf(false) }
    var sort by remember { mutableStateOf("Recently added") }
    var showAdvancedFilters by remember { mutableStateOf(false) }
    var selectedItem by remember { mutableStateOf<ClothingItem?>(null) }
    var editingItem by remember { mutableStateOf<ClothingItem?>(null) }
    var showAdd by remember { mutableStateOf(false) }
    var showCatalog by remember { mutableStateOf(false) }
    var selectedPhotoPath by remember { mutableStateOf<String?>(null) }
    var batchPhotoPaths by remember { mutableStateOf<List<String>>(emptyList()) }
    var showBatchReview by remember { mutableStateOf(false) }
    var autoRecognitionEnabled by remember { mutableStateOf(false) }
    var pendingCamera by remember { mutableStateOf<Uri?>(null) }
    var batchPaths by remember { mutableStateOf<List<String>>(emptyList()) }
    var showBatch by remember { mutableStateOf(false) }
    val fileStore = remember { TryOnFileStore(context) }
    val batchReviewImagePicker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(12)) { uris ->
        if (uris.isNotEmpty()) scope.launch {
            val savedPaths = mutableListOf<String>()
            uris.forEach { uri ->
                runCatching { viewModel.persistPhoto(uri.toString()) }
                    .onSuccess(savedPaths::add)
                    .onFailure { viewModel.setError(it.message ?: "Could not load one of the selected photos.") }
            }
            if (savedPaths.isNotEmpty()) {
                if (editingItem != null) {
                    selectedPhotoPath = savedPaths.first()
                    showAdd = true
                } else {
                    batchPhotoPaths = savedPaths
                    showAdd = false
                    showBatchReview = true
                    viewModel.addBatchPaths(savedPaths)
                }
            }
        }
    }
    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(20)) { uris ->
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        scope.launch {
            val persisted = uris.distinctBy { it.toString() }.mapNotNull { uri ->
                runCatching { viewModel.persistPhoto(uri.toString()) }.getOrElse {
                    viewModel.setError(it.message ?: "Could not load that photo.")
                    null
                }
            }
            if (persisted.size == 1 && !showBatch) selectedPhotoPath = persisted.first()
            else if (persisted.isNotEmpty()) {
                batchPaths = (batchPaths + persisted).distinct()
                showAdd = false
                showBatchReview = true
                viewModel.addBatchPaths(persisted)
            }
        }
    }
    val cameraPicker = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { success ->
        val uri = pendingCamera
        if (success && uri != null) scope.launch { runCatching { viewModel.persistPhoto(uri.toString()) }
            .onSuccess { selectedPhotoPath = it }
            .onFailure { viewModel.setError(it.message ?: "Could not save the camera photo.") } }
    }
    val cameraPermission = rememberPermissionState(Manifest.permission.CAMERA) { granted ->
        if (granted) {
            val (uri, _) = fileStore.createCameraOutputUri()
            pendingCamera = uri
            cameraPicker.launch(uri)
        } else viewModel.setError("Camera permission was denied. You can still choose a clothing photo from the gallery.")
    }
    val categories = listOf("All") + (WardrobeTaxonomy.categories.keys + items.map { it.category }).distinct()
    val filtered = remember(items, search, collection, category, subcategory, color, season, occasion, brand, favoritesOnly, sort) {
        val matches = items.filter { item ->
            val queryMatch = search.isBlank() || listOf(item.name, item.brand, item.category, item.subcategory, item.color)
                .any { it.contains(search, true) }
            queryMatch && (collection == "All" || item.collection.equals(collection, true)) &&
                (category == "All" || item.category.equals(category, true)) &&
                (subcategory == "All types" || item.subcategory.equals(subcategory, true)) &&
                (color == "All colors" || item.color.equals(color, true)) &&
                (season == "All seasons" || item.season.equals(season, true)) &&
                (occasion == "All occasions" || item.occasion.equals(occasion, true)) &&
                (brand == "All brands" || item.brand.equals(brand, true)) && (!favoritesOnly || item.isFavorite)
        }
        when (sort) {
            "Alphabetical" -> matches.sortedBy { it.name.lowercase() }
            "Oldest first" -> matches.sortedBy { it.createdAt }
            "Most worn" -> matches.sortedByDescending { it.wearCount }
            else -> matches.sortedByDescending { it.createdAt }
        }
    }

    Column(Modifier.fillMaxSize().background(DarkNavyBg).testTag("wardrobe_screen")) {
        WearWiseTopBar(title = "WEARWISE", subtitle = "MY WARDROBE", userAvatarRes = WearWiseDrawables.UserAvatar, onAvatarClick = onNavigateToProfile)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 18.dp)) {
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column {
                    Text(
                        "My Closet",
                        fontSize = 26.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = com.example.ui.theme.PlayfairDisplay,
                        color = TextPrimary
                    )
                    Text(
                        "${items.size} pieces",
                        color = TextSecondary,
                        fontSize = 12.sp,
                        fontFamily = com.example.ui.theme.WearWiseMono
                    )
                }
                Button(
                    onClick = {
                        editingItem = null
                        selectedPhotoPath = null
                        autoRecognitionEnabled = false
                        viewModel.clearError()
                        showAdd = true
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = RoyalElectricViolet)
                ) {
                    Icon(Icons.Default.Add, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Add piece")
                }
            }
            Spacer(Modifier.height(14.dp))
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                modifier = Modifier.fillMaxWidth().height(54.dp).testTag("wardrobe_search_input"),
                placeholder = { Text("Search piece, fabric, or color...", color = TextMuted) },
                leadingIcon = { Icon(Icons.Default.Search, null, tint = TextMuted) },
                shape = RoundedCornerShape(0.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = CardElevated,
                    unfocusedContainerColor = CardElevated,
                    focusedBorderColor = RoyalElectricViolet,
                    unfocusedBorderColor = CardBorder,
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary
                ),
                singleLine = true
            )
            Spacer(Modifier.height(14.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Row(
                    Modifier.weight(1f).horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    categories.forEach { value ->
                        FilterChip(if (value == "All") "All Items" else value, category == value) {
                            category = value
                        }
                    }
                }
                IconButton(
                    onClick = { showAdvancedFilters = !showAdvancedFilters },
                    modifier = Modifier.size(48.dp).testTag("wardrobe_advanced_filters")
                ) {
                    Icon(
                        Icons.Default.Tune,
                        contentDescription = if (showAdvancedFilters) "Hide filters" else "More filters",
                        tint = if (showAdvancedFilters) RoyalElectricViolet else TextSecondary
                    )
                }
            }
            if (showAdvancedFilters) {
                Spacer(Modifier.height(8.dp))
                Text("Collection", color = TextSecondary, fontSize = 12.sp)
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("All", "Men", "Women", "Unisex").forEach { value ->
                        FilterChip(value, collection == value) {
                            collection = value
                            category = "All"
                            subcategory = "All types"
                        }
                    }
                }
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ChoiceMenu(
                        "Type",
                        listOf("All types") + items.filter {
                            (collection == "All" || it.collection.equals(collection, true)) &&
                                (category == "All" || it.category.equals(category, true))
                        }.map { it.subcategory }.filter { it.isNotBlank() }.distinct(),
                        subcategory
                    ) { subcategory = it }
                    ChoiceMenu("Color", listOf("All colors") + items.map { it.color }.filter { it.isNotBlank() }.distinct(), color) { color = it }
                    ChoiceMenu("Season", listOf("All seasons") + WardrobeTaxonomy.seasons, season) { season = it }
                    ChoiceMenu("Occasion", listOf("All occasions") + WardrobeTaxonomy.occasions, occasion) { occasion = it }
                    ChoiceMenu("Brand", listOf("All brands") + items.map { it.brand }.filter { it.isNotBlank() }.distinct(), brand) { brand = it }
                    ChoiceMenu("Sort", listOf("Recently added", "Alphabetical", "Oldest first", "Most worn"), sort) { sort = it }
                }
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilterChip(if (favoritesOnly) "♥ Favorites" else "♡ Favorites", favoritesOnly) {
                        favoritesOnly = !favoritesOnly
                    }
                    TextButton(
                        onClick = { showCatalog = true },
                        colors = ButtonDefaults.textButtonColors(contentColor = CoutureAmber)
                    ) {
                        Text("Open catalog")
                    }
                }
            }
            val activeFilters = collection != "All" || category != "All" || subcategory != "All types" || color != "All colors" || season != "All seasons" || occasion != "All occasions" || brand != "All brands" || favoritesOnly || search.isNotBlank()
            if (activeFilters) TextButton(onClick = { search = ""; collection = "All"; category = "All"; subcategory = "All types"; color = "All colors"; season = "All seasons"; occasion = "All occasions"; brand = "All brands"; favoritesOnly = false }) { Text("Clear filters", color = CoutureAmber) }
            if (!syncMessage.isNullOrBlank()) Text(syncMessage!!, color = TextSecondary, fontSize = 11.sp, modifier = Modifier.padding(vertical = 6.dp))
            Spacer(Modifier.height(8.dp))
            if (filtered.isEmpty()) {
                Column(Modifier.fillMaxWidth().padding(vertical = 48.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Default.FilterList, null, tint = CoutureAmber, modifier = Modifier.size(36.dp))
                    Spacer(Modifier.height(10.dp))
                    Text(if (items.isEmpty()) "Your wardrobe is waiting!" else "No clothing matches these filters", color = TextPrimary, fontWeight = FontWeight.Bold)
                    Text(if (items.isEmpty()) "Add your first clothing item to get started." else "Clear filters or try another search.", color = TextSecondary, fontSize = 12.sp)
                    if (items.isEmpty()) TextButton(onClick = { editingItem = null; showAdd = true }) { Text("Add clothing", color = CoutureAmber) }
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(155.dp), contentPadding = PaddingValues(bottom = 24.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth().height(((filtered.size + 1) / 2 * 245).coerceAtLeast(250).dp)
                ) {
                    items(filtered, key = { it.id }) { item -> WardrobeClothingCard(item, onClick = { selectedItem = item }, onFavorite = { viewModel.toggleFavorite(item) }) }
                }
            }
        }
    }
    if (showCatalog) {
        BuiltInCatalogDialog(
            wardrobe = items,
            onDismiss = { showCatalog = false },
            onAdd = { asset, name, selectedCategory, favorite ->
                val item = ClothingItem(
                    name = name,
                    category = selectedCategory,
                    subcategory = asset.subcategory,
                    color = asset.color,
                    style = asset.occasion,
                    season = asset.season,
                    formality = asset.occasion,
                    formalityScore = if (asset.occasion == "Work") 7 else 5,
                    fabric = "",
                    isFavorite = favorite,
                    imageRes = asset.imageRes,
                    imageUri = null,
                    pattern = asset.pattern,
                    occasion = asset.occasion,
                    description = "Bundled WearWise catalog style",
                    catalogAssetName = asset.assetName
                )
                viewModel.save(item) { }
            }
        )
    }
    if (showAdd || editingItem != null) {
        WardrobeItemDialog(
            item = editingItem,
            photoPath = selectedPhotoPath,
            onPhotoPath = { selectedPhotoPath = it },
            autoRecognitionEnabled = autoRecognitionEnabled,
            onToggleAutoRecognition = { autoRecognitionEnabled = it },
            recognitionStatus = recognitionStatus,
            saving = saving,
            suggesting = suggesting,
            uploadProgress = uploadProgress,
            error = error,
            onDismiss = { showAdd = false; editingItem = null; selectedPhotoPath = null; autoRecognitionEnabled = false; viewModel.clearError() },
            onPickGallery = {
                if (editingItem == null) {
                    showAdd = false
                    batchReviewImagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                } else {
                    imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                }
            },
            onTakePhoto = {
                if (cameraPermission.status.isGranted) {
                    val (uri, _) = fileStore.createCameraOutputUri(); pendingCamera = uri; cameraPicker.launch(uri)
                } else cameraPermission.launchPermissionRequest()
            },
            onSuggest = { path, apply -> viewModel.suggestFromPhoto(path, apply) },
            onSave = { value -> viewModel.save(value, editingItem?.id) { if (it) { showAdd = false; editingItem = null; selectedPhotoPath = null; autoRecognitionEnabled = false } } }
        )
    }
    if (showBatch) {
        val batchItems by viewModel.batchItems.collectAsState()
        BatchRecognitionDialog(
            items = batchItems.ifEmpty { batchPaths.mapIndexed { index, path -> BatchRecognitionItem("$index:$path", path) } },
            onDismiss = { showBatch = false; batchPaths = emptyList(); viewModel.clearBatch() },
            onAddImages = { imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
            onStart = { if (batchItems.isEmpty()) viewModel.startBatch(batchPaths) },
            onRemove = { item -> batchPaths = batchPaths.filterNot { it == item.imagePath }; viewModel.removeBatch(item.id) },
            onRetry = viewModel::retryBatch,
            onEdit = viewModel::updateBatchSuggestion,
            onSaveAll = { approved -> viewModel.saveBatch(approved) { count, failures ->
                if (failures.isEmpty()) { showBatch = false; batchPaths = emptyList(); viewModel.clearBatch() }
                else viewModel.setError("Saved $count item(s). ${failures.size} still need review or failed to save.")
            } }
        )
    }
    if (showBatchReview) {
        val batchItems by viewModel.batchItems.collectAsState()
        WardrobeBatchReviewDialog(
            batchItems = batchItems,
            saving = saving,
            error = error,
            onDismiss = { showBatchReview = false; batchPhotoPaths = emptyList(); viewModel.clearError() },
            onSave = { items ->
                viewModel.saveBatch(items) { saved, failure ->
                    if (failure == null) { showBatchReview = false; batchPhotoPaths = emptyList() }
                    else if (saved > 0) {
                        batchPhotoPaths = batchPhotoPaths.drop(saved)
                    }
                }
            },
            onUpdateSuggestion = viewModel::updateBatchSuggestion,
            onRetry = viewModel::retryItem
        )
    }
    selectedItem?.let { item ->
        WardrobeDetailsDialog(
            item = item,
            onDismiss = { selectedItem = null },
            onFavorite = { viewModel.toggleFavorite(item) },
            onEdit = { selectedItem = null; editingItem = item; selectedPhotoPath = item.imageUri; autoRecognitionEnabled = false; viewModel.clearError() },
            onDelete = { viewModel.delete(item); selectedItem = null },
            onTryOn = { selectedItem = null; onUseInTryOn(item) }
        )
    }
}

@Composable
private fun WardrobeClothingCard(item: ClothingItem, onClick: () -> Unit, onFavorite: () -> Unit) {
    val context = LocalContext.current
    Column(Modifier.clip(RoundedCornerShape(0.dp)).background(CardElevated).border(1.dp, CardBorder, RoundedCornerShape(0.dp)).clickable(onClick = onClick)) {
        Box(Modifier.fillMaxWidth().height(175.dp).background(CardElevated)) {
            val image = item.imageUri ?: item.imageUrl ?: item.imageRes ?: item.catalogAssetName?.let {
                context.resources.getIdentifier(it, "drawable", context.packageName).takeIf { id -> id != 0 }
            }
            if (image != null) AsyncImage(image, item.name, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            IconButton(onClick = onFavorite, modifier = Modifier.align(Alignment.TopEnd).padding(6.dp).size(34.dp).clip(CircleShape).background(Color(0xCC101421))) {
                Icon(if (item.isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder, "Toggle favorite", tint = if (item.isFavorite) Color(0xFFF16C85) else Color.White, modifier = Modifier.size(18.dp))
            }
        }
        Column(Modifier.padding(10.dp)) {
            Text(item.name, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("${item.category} · ${item.color}", color = TextSecondary, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun BatchRecognitionDialog(
    items: List<BatchRecognitionItem>,
    onDismiss: () -> Unit,
    onAddImages: () -> Unit,
    onStart: () -> Unit,
    onRemove: (BatchRecognitionItem) -> Unit,
    onRetry: (String) -> Unit,
    onEdit: (String, WardrobeSuggestion) -> Unit,
    onSaveAll: (List<BatchRecognitionItem>) -> Unit
) {
    var editing by remember { mutableStateOf<BatchRecognitionItem?>(null) }
    val recognized = items.count { it.status == BatchRecognitionStatus.RECOGNIZED && it.suggestion?.requiresReview != true }
    val needsReview = items.count { it.status == BatchRecognitionStatus.RECOGNIZED && it.suggestion?.requiresReview == true }
    val finished = items.count { it.status == BatchRecognitionStatus.RECOGNIZED || it.status == BatchRecognitionStatus.FAILED || it.status == BatchRecognitionStatus.SAVED }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Recognize clothing (${items.size})", color = TextPrimary, fontWeight = FontWeight.Bold) },
        text = {
            Column(Modifier.fillMaxWidth().heightIn(max = 600.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Review every image before saving. AI requests run two at a time.", color = TextSecondary, fontSize = 12.sp)
                if (items.isNotEmpty()) {
                    androidx.compose.material3.LinearProgressIndicator(
                        progress = { if (items.isEmpty()) 0f else finished.toFloat() / items.size },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text("$finished/${items.size} processed · $recognized ready · $needsReview need review · ${items.count { it.status == BatchRecognitionStatus.FAILED }} failed", color = TextSecondary, fontSize = 11.sp)
                }
                items.forEachIndexed { index, item ->
                    Row(Modifier.fillMaxWidth().background(CardElevated, RoundedCornerShape(0.dp)).padding(8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AsyncImage(item.imagePath, "Selected image ${index + 1}", Modifier.size(58.dp).clip(RoundedCornerShape(0.dp)), contentScale = ContentScale.Crop)
                        Column(Modifier.weight(1f)) {
                            val title = item.suggestion?.name?.ifBlank { "Image ${index + 1}" } ?: "Image ${index + 1}"
                            Text(title, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                when (item.status) {
                                    BatchRecognitionStatus.QUEUED -> "Queued"
                                    BatchRecognitionStatus.RECOGNIZING -> "Recognizing…"
                                    BatchRecognitionStatus.RECOGNIZED -> "${item.suggestion?.category ?: "Review category"} · ${if (item.suggestion?.requiresReview == true) "Review needed" else "Ready"}"
                                    BatchRecognitionStatus.FAILED -> "Failed: ${item.error.orEmpty()}"
                                    BatchRecognitionStatus.SAVED -> "Saved to wardrobe"
                                }, color = if (item.status == BatchRecognitionStatus.FAILED) Color(0xFFFF8794) else TextSecondary, fontSize = 10.sp, maxLines = 2, overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (item.status == BatchRecognitionStatus.FAILED) TextButton(onClick = { onRetry(item.id) }) { Text("Retry", color = CoutureAmber, fontSize = 11.sp) }
                        if (item.suggestion != null || item.status == BatchRecognitionStatus.FAILED) TextButton(onClick = { editing = item }) { Text("Edit", color = CoutureAmber, fontSize = 11.sp) }
                        TextButton(onClick = { onRemove(item) }) { Text("Remove", color = Color(0xFFFF8794), fontSize = 10.sp) }
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = onAddImages, modifier = Modifier.weight(1f), colors = ButtonDefaults.buttonColors(containerColor = CardElevated)) { Icon(Icons.Default.Image, null); Text("Add images") }
                    if (items.any { it.status == BatchRecognitionStatus.QUEUED }) Button(onClick = onStart, modifier = Modifier.weight(1f), colors = ButtonDefaults.buttonColors(containerColor = RoyalElectricViolet)) { Text("Start recognition") }
                }
            }
        },
        confirmButton = {
            TextButton(enabled = recognized > 0, onClick = { onSaveAll(items.filter { it.status == BatchRecognitionStatus.RECOGNIZED && it.suggestion?.requiresReview != true }) }) { Text("Save all approved ($recognized)", color = CoutureAmber) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = TextSecondary) } },
        containerColor = DarkNavyBg
    )
    editing?.let { item ->
        BatchEditDialog(item, onDismiss = { editing = null }, onSave = { onEdit(item.id, it); editing = null })
    }
}

@Composable
private fun BatchEditDialog(item: BatchRecognitionItem, onDismiss: () -> Unit, onSave: (WardrobeSuggestion) -> Unit) {
    val original = item.suggestion ?: WardrobeSuggestion(category = "", subcategory = "", color = "", pattern = "", description = "")
    var name by remember(item.id) { mutableStateOf(original.name) }
    var collection by remember(item.id) { mutableStateOf(original.collection) }
    var category by remember(item.id) { mutableStateOf(original.category) }
    var subcategory by remember(item.id) { mutableStateOf(original.subcategory) }
    var color by remember(item.id) { mutableStateOf(original.color) }
    var pattern by remember(item.id) { mutableStateOf(original.pattern) }
    var description by remember(item.id) { mutableStateOf(original.description) }
    AlertDialog(onDismissRequest = onDismiss, title = { Text("Review clothing", color = TextPrimary) }, text = {
        Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            WardrobeField("Name *", name) { name = it }
            ChoiceMenu("Category: ${category.ifBlank { "Select" }}", WardrobeTaxonomy.categories.keys.toList(), category) { category = it; subcategory = "" }
            ChoiceMenu("Type: ${subcategory.ifBlank { "Select" }}", WardrobeTaxonomy.categories[category].orEmpty(), subcategory) { subcategory = it }
            WardrobeField("Color *", color) { color = it }
            WardrobeField("Pattern", pattern) { pattern = it }
            WardrobeField("Description", description, singleLine = false) { description = it }
        }
    }, confirmButton = { TextButton(onClick = {
        onSave(original.copy(name = name.trim(), collection = collection, category = category, subcategory = subcategory, color = color.trim(), pattern = pattern.trim(), description = description.trim(), requiresReview = name.isBlank() || category.isBlank() || subcategory.isBlank() || color.isBlank()))
    }) { Text("Apply", color = CoutureAmber) } }, dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }, containerColor = DarkNavyBg)
}

@Composable
private fun WardrobeItemDialog(
    item: ClothingItem?, photoPath: String?, onPhotoPath: (String?) -> Unit,
    autoRecognitionEnabled: Boolean, onToggleAutoRecognition: (Boolean) -> Unit,
    recognitionStatus: String?,
    saving: Boolean, suggesting: Boolean, uploadProgress: Float?, error: String?, onDismiss: () -> Unit,
    onPickGallery: () -> Unit, onTakePhoto: () -> Unit,
    onSuggest: (String, (WardrobeSuggestion) -> Unit) -> Unit,
    onSave: (ClothingItem) -> Unit
) {
    var name by remember(item) { mutableStateOf(item?.name.orEmpty()) }
    var collection by remember(item) { mutableStateOf(item?.collection ?: "Men") }
    var category by remember(item) { mutableStateOf(item?.category ?: "Tops") }
    var subcategory by remember(item) { mutableStateOf(item?.subcategory.orEmpty()) }
    var color by remember(item) { mutableStateOf(item?.color.orEmpty()) }
    var pattern by remember(item) { mutableStateOf(item?.pattern.orEmpty()) }
    var brand by remember(item) { mutableStateOf(item?.brand.orEmpty()) }
    var size by remember(item) { mutableStateOf(item?.size.orEmpty()) }
    var season by remember(item) { mutableStateOf(item?.season ?: "All Season") }
    var occasion by remember(item) { mutableStateOf(item?.occasion ?: "Everyday") }
    var description by remember(item) { mutableStateOf(item?.description.orEmpty()) }
    var validationError by remember(item) { mutableStateOf<String?>(null) }
    var lastAutoAnalyzedPath by remember(item) { mutableStateOf<String?>(null) }
    val context = LocalContext.current
    val imageUri = if (photoPath == "__REMOVE__") null else photoPath ?: item?.imageUri
    val previewUri: Any? = imageUri ?: item?.imageUrl ?: item?.imageRes ?: item?.catalogAssetName?.let {
        context.resources.getIdentifier(it, "drawable", context.packageName).takeIf { id -> id != 0 }
    }
    LaunchedEffect(photoPath, autoRecognitionEnabled) {
        if (autoRecognitionEnabled && photoPath != null && photoPath != "__REMOVE__" && photoPath != lastAutoAnalyzedPath) {
            lastAutoAnalyzedPath = photoPath
            onSuggest(photoPath) { s ->
                name = s.name; collection = s.collection; category = s.category; subcategory = s.subcategory
                color = s.color; pattern = s.pattern; brand = s.brand; season = s.season
                occasion = s.occasion; description = s.description
            }
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (item == null) "Add clothing" else "Edit clothing", color = TextPrimary, fontWeight = FontWeight.Bold) },
        text = {
            Column(Modifier.fillMaxWidth().heightIn(max = 560.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val isDark = isSystemInDarkTheme()
                val buttonBg = if (isDark) Color(0xFF382C40) else Color(0xFFEDE9FE)
                val buttonContentColor = if (isDark) Color(0xFFC4B5FD) else Color(0xFF6D28D9)

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = onTakePhoto,
                        modifier = Modifier.weight(1f).height(48.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = buttonBg,
                            contentColor = buttonContentColor
                        ),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, Color(0xFFC4B5FD).copy(alpha = 0.4f))
                    ) {
                        Icon(Icons.Default.CameraAlt, null, tint = buttonContentColor, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Camera", color = buttonContentColor, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    }
                    Button(
                        onClick = onPickGallery,
                        modifier = Modifier.weight(1f).height(48.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = buttonBg,
                            contentColor = buttonContentColor
                        ),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, Color(0xFFC4B5FD).copy(alpha = 0.4f))
                    ) {
                        Icon(Icons.Default.Image, null, tint = buttonContentColor, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Gallery", color = buttonContentColor, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip("AI auto recognition", autoRecognitionEnabled) { onToggleAutoRecognition(!autoRecognitionEnabled) }
                    Text("Optional", color = TextSecondary, fontSize = 11.sp)
                }
                if (previewUri != null) {
                    AsyncImage(previewUri, "Selected clothing photo", Modifier.fillMaxWidth().height(175.dp).clip(RoundedCornerShape(0.dp)), contentScale = ContentScale.Crop)
                    TextButton(onClick = { onPhotoPath("__REMOVE__") }) { Text("Remove photo", color = Color(0xFFF16C85)) }
                }
                if (imageUri != null) {
                TextButton(onClick = { onSuggest(imageUri!!) { s -> name = s.name; collection = s.collection; category = s.category; subcategory = s.subcategory; color = s.color; pattern = s.pattern; brand = s.brand; season = s.season; occasion = s.occasion; description = s.description } }, enabled = !suggesting) {
                        if (suggesting) CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp) else Icon(Icons.Default.Tune, null)
                        Text(if (suggesting) "AI is analyzing your clothing..." else "Analyze with AI")
                    }
                }
                if (!recognitionStatus.isNullOrBlank()) Text(recognitionStatus, color = Color(0xFF8DE1B2), fontSize = 11.sp)
                WardrobeField("Name *", name) { name = it }
                Text("Clothing Collection", color = TextSecondary, fontWeight = FontWeight.Medium, fontSize = 12.sp)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Men", "Women", "Unisex").forEach { option ->
                        FilterChip(option, collection == option) {
                            collection = option
                            category = WardrobeTaxonomy.categoriesFor(option).keys.first()
                            subcategory = ""
                        }
                    }
                }
                val collectionCategories = WardrobeTaxonomy.categoriesFor(collection)
                ChoiceMenu("Category: $category", collectionCategories.keys.toList(), category) { category = it; subcategory = "" }
                ChoiceMenu("Type: ${subcategory.ifBlank { "Select" }}", collectionCategories[category].orEmpty(), subcategory) { subcategory = it }
                WardrobeField("Color *", color) { color = it }
                WardrobeField("Pattern", pattern) { pattern = it }
                WardrobeField("Brand (optional)", brand) { brand = it }
                WardrobeField("Size (optional)", size) { size = it }
                ChoiceMenu("Season: $season", WardrobeTaxonomy.seasons, season) { season = it }
                ChoiceMenu("Occasion: $occasion", WardrobeTaxonomy.occasions, occasion) { occasion = it }
                WardrobeField("Description (optional)", description, singleLine = false) { description = it }
                if (!validationError.isNullOrBlank()) Text(validationError.orEmpty(), color = Color(0xFFFF8794), fontSize = 11.sp)
                if (!error.isNullOrBlank()) Text(error, color = Color(0xFFFF8794), fontSize = 11.sp)
                if (uploadProgress != null) {
                    Text("Uploading clothing photo ${(uploadProgress * 100).toInt()}%", color = CoutureAmber, fontSize = 11.sp)
                    androidx.compose.material3.LinearProgressIndicator(progress = { uploadProgress }, modifier = Modifier.fillMaxWidth())
                }
            }
        },
        confirmButton = {
            TextButton(enabled = !saving, onClick = {
                if (name.isBlank() || category.isBlank() || subcategory.isBlank() || color.isBlank()) {
                    validationError = "Name, category, clothing type, and color are required."
                    return@TextButton
                }
                validationError = null
                onSave((item ?: ClothingItem(name = name.trim(), category = category, color = color.trim(), style = occasion)).copy(
                    name = name.trim(), category = category, subcategory = subcategory, color = color.trim(), pattern = pattern.trim(), brand = brand.trim(), size = size.trim(),
                    season = season, occasion = occasion, description = description.trim(), style = occasion,
                    imageUri = imageUri, imageRes = if (photoPath == "__REMOVE__") null else if (imageUri == null) item?.imageRes else null,
                    imageUrl = if (photoPath == "__REMOVE__") null else item?.imageUrl,
                    imageStoragePath = if (photoPath == "__REMOVE__") null else item?.imageStoragePath,
                    remoteId = item?.remoteId, createdAt = item?.createdAt ?: System.currentTimeMillis(), collection = collection
                ))
            }) { Text(if (saving) "Saving…" else "Save clothing", color = CoutureAmber) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = TextSecondary) } },
        containerColor = DarkNavyBg
    )
}

private data class WardrobeBatchDraft(
    val photoPath: String,
    val name: String = "",
    val category: String = "",
    val subcategory: String = "",
    val color: String = "",
    val pattern: String = "",
    val description: String = "",
    val analyzed: Boolean = false
) {
    fun toClothingItem() = ClothingItem(
        name = name.trim(), category = category, subcategory = subcategory,
        color = color.trim(), style = "Everyday", pattern = pattern.trim(),
        description = description.trim(), imageUri = photoPath
    )
}

@Composable
private fun WardrobeBatchReviewDialog(
    batchItems: List<BatchRecognitionItem>,
    saving: Boolean,
    error: String?,
    onDismiss: () -> Unit,
    onSave: (List<BatchRecognitionItem>) -> Unit,
    onUpdateSuggestion: (String, WardrobeSuggestion) -> Unit,
    onRetry: (String) -> Unit
) {
    var editingItemId by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = { if (!saving) onDismiss(); editingItemId = null },
        title = { Text("Review ${batchItems.size} clothing photos", color = TextPrimary, fontWeight = FontWeight.Bold) },
        text = {
            Column(Modifier.fillMaxWidth().heightIn(max = 600.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (batchItems.isNotEmpty()) {
                    val recognizedCount = batchItems.count { it.status == BatchRecognitionStatus.RECOGNIZED }
                    androidx.compose.material3.LinearProgressIndicator(
                        progress = { if (batchItems.isEmpty()) 0f else recognizedCount.toFloat() / batchItems.size },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text("$recognizedCount/${batchItems.size} recognized", color = TextSecondary, fontSize = 11.sp)
                }
                batchItems.forEachIndexed { index, item ->
                    val suggestion = item.suggestion
                    val isRecognized = suggestion != null && item.status == BatchRecognitionStatus.RECOGNIZED
                    val needsReview = isRecognized && suggestion.requiresReview
                    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(0.dp)).background(CardElevated).border(1.dp, if (item.status == BatchRecognitionStatus.FAILED) Color(0xFFFF8794) else CardBorder, RoundedCornerShape(0.dp)).padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        AsyncImage(item.imagePath, "Selected image ${index + 1}", Modifier.fillMaxWidth().height(140.dp).clip(RoundedCornerShape(0.dp)), contentScale = ContentScale.Crop)
                        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Image ${index + 1}", color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                            Row(horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                when (item.status) {
                                    BatchRecognitionStatus.QUEUED -> Text("Queued", color = TextSecondary, fontSize = 10.sp)
                                    BatchRecognitionStatus.RECOGNIZING -> {
                                        CircularProgressIndicator(Modifier.size(12.dp), strokeWidth = 1.dp)
                                        Text("Recognizing…", color = TextSecondary, fontSize = 10.sp)
                                    }
                                    BatchRecognitionStatus.RECOGNIZED -> {
                                        if (needsReview) Text("Needs Review", color = Color(0xFFFFC107), fontSize = 10.sp)
                                        else Text("High Confidence", color = Color(0xFF8DE1B2), fontSize = 10.sp)
                                    }
                                    BatchRecognitionStatus.FAILED -> Text("Failed: ${item.error.orEmpty()}", color = Color(0xFFFF8794), fontSize = 10.sp)
                                    BatchRecognitionStatus.SAVED -> Text("Saved to wardrobe", color = Color(0xFF8DE1B2), fontSize = 10.sp)
                                }
                            }
                            if (isRecognized) {
                                Text("Name: ${suggestion.name}", color = TextPrimary, fontSize = 12.sp)
                                Text("Category: ${suggestion.category} · ${suggestion.subcategory}", color = TextSecondary, fontSize = 11.sp)
                                Text("Color: ${suggestion.color}", color = TextSecondary, fontSize = 11.sp)
                            } else {
                                Text("No recognition result", color = TextSecondary, fontSize = 11.sp)
                            }
                            if (item.status == BatchRecognitionStatus.FAILED) {
                                TextButton(onClick = { onRetry(item.id) }) { Text("Retry", color = CoutureAmber, fontSize = 10.sp) }
                            }
                            if (isRecognized && editingItemId != item.id) {
                                TextButton(onClick = { editingItemId = item.id }) { Text("Edit", color = CoutureAmber, fontSize = 10.sp) }
                            }
                            if (editingItemId == item.id) {
                                BatchEditDialog(
                                    item = item,
                                    onDismiss = { editingItemId = null },
                                    onSave = { updatedSuggestion ->
                                        onUpdateSuggestion(item.id, updatedSuggestion)
                                        editingItemId = null
                                    }
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = batchItems.any { it.status == BatchRecognitionStatus.RECOGNIZED && it.suggestion?.requiresReview != true },
                onClick = { onSave(batchItems.filter { it.status == BatchRecognitionStatus.RECOGNIZED && it.suggestion?.requiresReview != true }) }
            ) { Text("Save approved", color = CoutureAmber) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = TextSecondary) } },
        containerColor = DarkNavyBg
    )
}

@Composable
private fun WardrobeDetailsDialog(item: ClothingItem, onDismiss: () -> Unit, onFavorite: () -> Unit, onEdit: () -> Unit, onDelete: () -> Unit, onTryOn: () -> Unit) {
    val context = LocalContext.current
    var confirmDelete by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(item.name, color = TextPrimary, fontWeight = FontWeight.Bold) },
        text = {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                val image = item.imageUri ?: item.imageUrl ?: item.imageRes ?: item.catalogAssetName?.let {
                    context.resources.getIdentifier(it, "drawable", context.packageName).takeIf { id -> id != 0 }
                }
                if (image != null) AsyncImage(image, item.name, Modifier.fillMaxWidth().height(280.dp).clip(RoundedCornerShape(0.dp)), contentScale = ContentScale.Crop)
                DetailRow("Category", listOf(item.category, item.subcategory).filter { it.isNotBlank() }.joinToString(" · "))
                DetailRow("Pattern", item.pattern.ifBlank { "—" })
                DetailRow("Color", item.color); DetailRow("Brand", item.brand.ifBlank { "—" }); DetailRow("Size", item.size.ifBlank { "—" })
                DetailRow("Season", item.season); DetailRow("Occasion", item.occasion); DetailRow("Description", item.description.ifBlank { "—" })
                DetailRow("Added", java.text.DateFormat.getDateInstance().format(java.util.Date(item.createdAt)))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TextButton(onClick = onFavorite) { Text(if (item.isFavorite) "Remove favorite" else "Add favorite") }
                    TextButton(onClick = onEdit) { Text("Edit") }
                    TextButton(onClick = { confirmDelete = true }) { Text("Delete", color = Color(0xFFF16C85)) }
                }
                Button(onClick = onTryOn, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = RoyalElectricViolet)) { Text("Use in Virtual Try-On") }
                if (confirmDelete) AlertDialog(
                    onDismissRequest = { confirmDelete = false },
                    title = { Text("Delete this item?") },
                    text = { Text("This removes it from your wardrobe and deletes its stored photo.") },
                    confirmButton = { TextButton(onClick = onDelete) { Text("Delete", color = Color(0xFFF16C85)) } },
                    dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } }
                )
            }
        }, confirmButton = { TextButton(onClick = onDismiss) { Text("Done", color = CoutureAmber) } }, containerColor = DarkNavyBg
    )
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = TextSecondary, fontSize = 12.sp); Text(value, color = TextPrimary, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun WardrobeField(label: String, value: String, singleLine: Boolean = true, onValueChange: (String) -> Unit) {
    OutlinedTextField(value, onValueChange, label = { Text(label) }, modifier = Modifier.fillMaxWidth(), singleLine = singleLine, minLines = if (singleLine) 1 else 3,
        colors = OutlinedTextFieldDefaults.colors(focusedTextColor = TextPrimary, unfocusedTextColor = TextPrimary, focusedBorderColor = RoyalElectricViolet, unfocusedBorderColor = CardBorder, focusedContainerColor = CardElevated, unfocusedContainerColor = CardElevated))
}

@Composable
private fun StatPill(label: String, count: Int, modifier: Modifier = Modifier) {
    Column(modifier.clip(RoundedCornerShape(0.dp)).background(CardElevated).padding(9.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(count.toString(), color = CoutureAmber, fontWeight = FontWeight.Bold, fontSize = 15.sp); Text(label, color = TextSecondary, fontSize = 9.sp)
    }
}

@Composable
private fun FilterChip(text: String, selected: Boolean, onClick: () -> Unit) {
    Box(Modifier.clip(RoundedCornerShape(0.dp)).background(if (selected) RoyalElectricViolet else CardElevated).border(1.dp, if (selected) RoyalElectricViolet else CardBorder, RoundedCornerShape(0.dp)).clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 8.dp)) {
        Text(text, color = if (selected) Color.White else TextSecondary, fontSize = 11.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium)
    }
}

@Composable
private fun ChoiceMenu(label: String, choices: List<String>, selected: String, onSelect: (String) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        Box(Modifier.clip(RoundedCornerShape(0.dp)).background(CardElevated).border(1.dp, CardBorder, RoundedCornerShape(0.dp)).clickable { expanded = true }.padding(horizontal = 10.dp, vertical = 8.dp)) {
            Text(label, color = TextSecondary, fontSize = 10.sp, maxLines = 1)
        }
        DropdownMenu(expanded, onDismissRequest = { expanded = false }) {
            choices.forEach { option -> DropdownMenuItem(text = { Text(option) }, onClick = { onSelect(option); expanded = false }) }
        }
    }
}

data class CatalogAsset(
    val assetName: String = "",
    val name: String = "",
    val category: String = "",
    val subcategory: String = "",
    val color: String = "",
    val occasion: String = "Everyday",
    val season: String = "All-Season",
    val pattern: String = "Solid",
    val imageRes: Int? = null
)

@Composable
fun BuiltInCatalogDialog(
    wardrobe: List<ClothingItem>,
    onDismiss: () -> Unit,
    onAdd: (CatalogAsset, String, String, Boolean) -> Unit
) {
    var favorite by remember { mutableStateOf(false) }

    val sampleAssets = remember {
        listOf(
            CatalogAsset("oversized_tee", "Oversized Heavyweight Tee", "Tops", "T-shirts", "Matte Noir", "Everyday", "All Season", "Solid", com.example.presentation.common.WearWiseDrawables.ItemStreetTee),
            CatalogAsset("cargo_trousers", "Wide-Leg Cargo Trousers", "Bottoms", "Trousers", "Olive Drab", "Everyday", "All Season", "Solid", com.example.presentation.common.WearWiseDrawables.ItemCargoPants),
            CatalogAsset("tech_bomber", "Technical Bomber Jacket", "Outerwear", "Jackets", "Matte Charcoal", "Work", "Autumn", "Solid", com.example.presentation.common.WearWiseDrawables.ItemTechBomber),
            CatalogAsset("court_sneakers", "Leather Court Low-Tops", "Shoes", "Sneakers", "Triple White", "Everyday", "All Season", "Solid", com.example.presentation.common.WearWiseDrawables.ItemCourtSneakers)
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Built-In Garment Catalog", color = TextPrimary, fontWeight = FontWeight.Bold) },
        text = {
            Column {
                Text("Select a garment style to add to your closet:", color = TextSecondary, fontSize = 13.sp)
                Spacer(modifier = Modifier.height(12.dp))
                sampleAssets.forEach { asset ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(0.dp))
                            .background(CardElevated)
                            .clickable {
                                onAdd(asset, asset.name, asset.category, favorite)
                                onDismiss()
                            }
                            .padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(asset.name, color = TextPrimary, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
                        Text(asset.category, color = CoutureAmber, fontSize = 12.sp)
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            androidx.compose.material3.TextButton(onClick = onDismiss) {
                Text("Cancel", color = TextMuted)
            }
        },
        containerColor = DarkNavyBg
    )
}
