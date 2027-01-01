package com.example.presentation.tryon

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.domain.model.ClothingItem
import com.example.domain.model.Outfit
import com.example.domain.model.SelectedTryOnGarment
import com.example.domain.model.TryOnPreview
import com.example.domain.repository.OutfitRepository
import com.example.domain.usecase.ExecuteTryOnUseCase
import com.example.domain.usecase.ManageWardrobeUseCase
import com.example.domain.usecase.UserProfileUseCase
import com.example.presentation.common.WearWiseDrawables
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class TryOnViewModel(
    private val executeTryOnUseCase: ExecuteTryOnUseCase,
    private val manageWardrobeUseCase: ManageWardrobeUseCase,
    private val userProfileUseCase: UserProfileUseCase,
    private val outfitRepository: OutfitRepository,
    private val modelImageRes: Int = WearWiseDrawables.TryOnModel
) : ViewModel() {

    private val _currentPreview = MutableStateFlow<TryOnPreview?>(null)
    val currentPreview: StateFlow<TryOnPreview?> = _currentPreview.asStateFlow()

    private val _isGenerating = MutableStateFlow(false)
    val isGenerating: StateFlow<Boolean> = _isGenerating.asStateFlow()

    private val _userPhotoUri = MutableStateFlow<String?>(null)
    val userPhotoUri: StateFlow<String?> = _userPhotoUri.asStateFlow()

    private val _personSource = MutableStateFlow(PersonSource.MODEL)
    val personSource: StateFlow<PersonSource> = _personSource.asStateFlow()

    private val _modelPresentation = MutableStateFlow("Female")
    val modelPresentation: StateFlow<String> = _modelPresentation.asStateFlow()

    private val _bodyShape = MutableStateFlow("Balanced")
    val bodyShape: StateFlow<String> = _bodyShape.asStateFlow()

    private val _background = MutableStateFlow("Studio")
    val background: StateFlow<String> = _background.asStateFlow()

    private val _fitType = MutableStateFlow("Tailored")
    val fitType: StateFlow<String> = _fitType.asStateFlow()

    private val _pose = MutableStateFlow("Confident Stance")
    val pose: StateFlow<String> = _pose.asStateFlow()

    private val _lighting = MutableStateFlow("Warm Daylight")
    val lighting: StateFlow<String> = _lighting.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _garments = MutableStateFlow<List<SelectedTryOnGarment>>(emptyList())
    val garments: StateFlow<List<SelectedTryOnGarment>> = _garments.asStateFlow()

    val wardrobeItems: StateFlow<List<ClothingItem>> = manageWardrobeUseCase.getAllItems()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val outfits: StateFlow<List<Outfit>> = outfitRepository.getAllOutfits()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val tryOnHistory: StateFlow<List<TryOnPreview>> = executeTryOnUseCase.getHistory()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    private val _photoError = MutableStateFlow<String?>(null)
    val photoError: StateFlow<String?> = _photoError.asStateFlow()

    private var generateJob: Job? = null

    init {
        viewModelScope.launch {
            userProfileUseCase.getProfile().collect { profile ->
                val savedPhoto = profile?.profileImagePath
                    ?.takeIf(String::isNotBlank)
                    ?: profile?.profileImage?.takeIf(String::isNotBlank)
                if (_userPhotoUri.value.isNullOrBlank() && savedPhoto != null) {
                    _userPhotoUri.value = savedPhoto
                }
            }
        }
    }

    fun importPersonPhoto(uri: String) {
        viewModelScope.launch {
            try {
                _userPhotoUri.value = executeTryOnUseCase.persistPersonPhoto(uri)
                _personSource.value = PersonSource.PERSONAL_PHOTO
                _photoError.value = null
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                _photoError.value = error.message ?: "Failed to import the personal photo."
            }
        }
    }

    fun importGarmentPhoto(uri: String, category: String) {
        viewModelScope.launch {
            try {
                val path = executeTryOnUseCase.persistGarmentPhoto(uri)
                addGarmentInternal(
                    SelectedTryOnGarment(
                        slot = garmentSlot(category, ""),
                        name = "Custom $category",
                        category = category,
                        imageUri = path
                    )
                )
                _errorMessage.value = null
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                _errorMessage.value = error.message ?: "Could not import the selected garment photo."
            }
        }
    }

    fun setPhotoError(message: String?) {
        _photoError.value = message
    }

    fun rotatePersonPhoto(degrees: Int) {
        val current = _userPhotoUri.value ?: return
        viewModelScope.launch {
            try {
                _userPhotoUri.value = executeTryOnUseCase.rotatePersonPhoto(current, degrees)
                _photoError.value = null
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                _photoError.value = error.message ?: "Could not rotate the personal photo."
            }
        }
    }

    fun clearUserPhoto() {
        _userPhotoUri.value = null
        _personSource.value = PersonSource.MODEL
        _photoError.value = null
    }

    fun useModel() {
        _personSource.value = PersonSource.MODEL
    }

    fun usePersonalPhoto() {
        if (_userPhotoUri.value.isNullOrBlank()) {
            _photoError.value = "Choose or take a personal photo first."
            return
        }
        _personSource.value = PersonSource.PERSONAL_PHOTO
        _photoError.value = null
    }

    fun setModelPresentation(value: String) {
        _modelPresentation.value = value
    }

    fun setBodyShape(value: String) {
        _bodyShape.value = value
    }

    fun setBackground(value: String) {
        _background.value = value
    }

    fun addGarment(item: ClothingItem) {
        addGarmentInternal(
            SelectedTryOnGarment(
                slot = garmentSlot(item.category, item.subcategory),
                name = item.name,
                category = item.category,
                imageRes = item.imageRes,
                imageUri = item.imageUri,
                clothingItemId = item.id,
                imageUrl = item.imageUrl,
                catalogAssetName = item.catalogAssetName
            )
        )
    }

    private fun addGarmentInternal(garment: SelectedTryOnGarment) {
        val selected = _garments.value.toMutableList()
        selected.removeAll { it.slot == garment.slot }
        if (selected.size >= MAX_GARMENTS) {
            _errorMessage.value = "Select up to $MAX_GARMENTS clothing items for one outfit."
            return
        }
        selected.add(garment)
        _garments.value = selected
    }

    fun applyOutfit(outfit: Outfit) {
        _garments.value = outfit.items.map { item ->
            SelectedTryOnGarment(
                slot = garmentSlot(item.category, item.subcategory),
                name = item.name,
                category = item.category,
                imageRes = item.imageRes,
                imageUri = item.imageUri,
                clothingItemId = item.id,
                imageUrl = item.imageUrl,
                catalogAssetName = item.catalogAssetName
            )
        }
    }

    fun removeGarment(garment: SelectedTryOnGarment) {
        _garments.value = _garments.value.filterNot {
            it.slot == garment.slot && it.name == garment.name
        }
    }

    fun setFitType(value: String) {
        _fitType.value = value
    }

    fun setPose(value: String) {
        _pose.value = value
    }

    fun setLighting(value: String) {
        _lighting.value = value
    }

    fun generateTryOn() {
        if (_isGenerating.value) return
        generateJob = viewModelScope.launch {
            _isGenerating.value = true
            _statusMessage.value = if (_garments.value.size > 1) {
                "Preparing your outfit with FASHN VTON..."
            } else {
                "Preparing your FASHN VTON photo try-on..."
            }
            _errorMessage.value = null
            try {
                val preview = executeTryOnUseCase.execute(
                    outfitId = 0L,
                    fitType = _fitType.value,
                    pose = _pose.value,
                    lighting = _lighting.value,
                    userPhotoUri = if (_personSource.value == PersonSource.PERSONAL_PHOTO) {
                        _userPhotoUri.value.orEmpty()
                    } else {
                        ""
                    },
                    garments = _garments.value,
                    modelImageRes = if (_personSource.value == PersonSource.MODEL) modelImageRes else null,
                    modelPresentation = _modelPresentation.value,
                    bodyShape = _bodyShape.value,
                    background = _background.value
                )
                _currentPreview.value = preview
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                _errorMessage.value = error.message ?: "Try-on generation failed."
            } finally {
                _isGenerating.value = false
                _statusMessage.value = null
                generateJob = null
            }
        }
    }

    fun cancelGeneration() {
        generateJob?.cancel()
        _isGenerating.value = false
        _statusMessage.value = null
    }

    fun clearError() {
        _errorMessage.value = null
        _photoError.value = null
    }

    fun toggleSavedLook() {
        val current = _currentPreview.value ?: return
        val next = !current.isSavedLook
        viewModelScope.launch {
            try {
                executeTryOnUseCase.setSavedLook(current.id, next)
                if (_currentPreview.value?.id == current.id) {
                    _currentPreview.value = current.copy(isSavedLook = next)
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                _errorMessage.value = error.message ?: "Could not update the saved look."
            }
        }
    }

    suspend fun saveToGallery(): Uri? {
        val path = _currentPreview.value?.generatedImagePath ?: return null
        return try {
            executeTryOnUseCase.saveGeneratedToGallery(path)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            _errorMessage.value = error.message ?: "Could not save the image to your gallery."
            null
        }
    }

    suspend fun saveToGalleryResult(): Result<Uri> {
        val path = _currentPreview.value?.generatedImagePath
            ?: return Result.failure(IllegalStateException("No generated image is available."))
        return runCatching { executeTryOnUseCase.saveGeneratedToGallery(path) }
    }

    fun saveToGallery(onSaved: (Uri?) -> Unit) {
        viewModelScope.launch {
            onSaved(saveToGallery())
        }
    }

    fun shareUriOrNull(): Uri? {
        val path = _currentPreview.value?.generatedImagePath ?: return null
        return runCatching { executeTryOnUseCase.shareUriForGenerated(path) }.getOrNull()
    }

    fun selectHistoryPreview(preview: TryOnPreview) {
        _currentPreview.value = preview
    }

    fun clearCurrentPreview() {
        _currentPreview.value = null
    }

    fun deleteHistoryEntry(preview: TryOnPreview) {
        deleteHistoryEntry(preview.id)
    }

    fun deleteHistoryEntry(id: Long) {
        viewModelScope.launch {
            try {
                val deletedPreview = _currentPreview.value?.takeIf { it.id == id }
                executeTryOnUseCase.deleteHistoryEntry(id)
                if (_currentPreview.value?.id == id) _currentPreview.value = null
                if (deletedPreview?.userPhotoPath == _userPhotoUri.value) {
                    _userPhotoUri.value = null
                    _personSource.value = PersonSource.MODEL
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                _errorMessage.value = error.message ?: "Could not delete the try-on history entry."
            }
        }
    }

    fun cropPersonPhoto(left: Float, top: Float, right: Float, bottom: Float) {
        val current = _userPhotoUri.value ?: return
        viewModelScope.launch {
            try {
                _userPhotoUri.value = executeTryOnUseCase.cropPersonPhoto(current, left, top, right, bottom)
                _photoError.value = null
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                _photoError.value = error.message ?: "Could not crop the personal photo."
            }
        }
    }

    private fun garmentSlot(category: String, subcategory: String): String {
        val normalizedCategory = category.trim().lowercase()
        val normalizedSubcategory = subcategory.trim().lowercase()
        val detail = normalizedSubcategory.ifBlank { normalizedCategory }
        val group = when {
            normalizedCategory.contains("dress") ||
                normalizedCategory.contains("one-piece") ||
                normalizedCategory.contains("jumpsuit") -> "one-piece"
            normalizedCategory.contains("top") -> "top"
            normalizedCategory.contains("bottom") -> "bottom"
            normalizedCategory.contains("outerwear") -> "outerwear"
            normalizedCategory.contains("shoe") -> "shoe"
            normalizedCategory.contains("accessor") -> "accessory"
            else -> normalizedCategory.ifBlank { "garment" }
        }
        return if (group == "one-piece") group else "$group:$detail"
    }

    private companion object {
        const val MAX_GARMENTS = 6
    }

    enum class PersonSource {
        MODEL,
        PERSONAL_PHOTO
    }
}
