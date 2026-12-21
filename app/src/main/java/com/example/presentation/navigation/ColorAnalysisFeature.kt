package com.example.presentation.coloranalysis

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.ApiKeyManager
import com.example.data.remote.GeminiClient
import com.example.data.remote.GeminiContent
import com.example.data.remote.GeminiGenerateContentRequest
import com.example.data.remote.GeminiGenerationConfig
import com.example.data.remote.GeminiInlineData
import com.example.data.remote.GeminiPart
import com.example.data.remote.generateTextContent
import com.example.domain.model.ColorAnalysisResult
import com.example.domain.model.ColorSwatch
import com.example.domain.model.UserProfile
import com.example.domain.usecase.UserProfileUseCase
import com.example.ui.theme.CardBorder
import com.example.ui.theme.CardElevated
import com.example.ui.theme.CoutureAmber
import com.example.ui.theme.DarkNavyBg
import com.example.ui.theme.RoyalElectricViolet
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import retrofit2.HttpException
import java.io.File
import java.io.FileOutputStream
import java.io.IOException

data class LegacyColorAnalysisUiState(
    val selectedPhotoPath: String? = null,
    val selectedPhoto: Bitmap? = null,
    val isPreparingPhoto: Boolean = false,
    val isAnalyzing: Boolean = false,
    val errorMessage: String? = null,
    val result: ColorAnalysisResult? = null,
    val savedProfile: UserProfile? = null
)

class LegacyColorAnalysisViewModel(
    private val userProfileUseCase: UserProfileUseCase,
    private val apiKeyManager: ApiKeyManager,
    context: Context
) : ViewModel() {
    private val appContext = context.applicationContext
    private val _uiState = MutableStateFlow(LegacyColorAnalysisUiState())
    val uiState: StateFlow<LegacyColorAnalysisUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            userProfileUseCase.getProfile().collect { profile ->
                _uiState.update { it.copy(savedProfile = profile) }
            }
        }
    }

    fun selectPhoto(uri: Uri) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(isPreparingPhoto = true, isAnalyzing = false, errorMessage = null, result = null)
            }
            try {
                val prepared = withContext(Dispatchers.IO) { persistAndDecodePhoto(uri) }
                _uiState.update {
                    it.copy(
                        selectedPhotoPath = prepared.first,
                        selectedPhoto = prepared.second,
                        isPreparingPhoto = false
                    )
                }
            } catch (error: Exception) {
                if (error is CancellationException) throw error
                _uiState.update {
                    it.copy(
                        selectedPhotoPath = null,
                        selectedPhoto = null,
                        isPreparingPhoto = false,
                        errorMessage = error.localizedMessage ?: "Could not read that photo."
                    )
                }
            }
        }
    }

    fun removePhoto() {
        _uiState.update {
            it.copy(selectedPhotoPath = null, selectedPhoto = null, result = null, errorMessage = null)
        }
    }

    fun analyzePhoto() {
        val photoPath = _uiState.value.selectedPhotoPath
        if (photoPath == null) {
            _uiState.update { it.copy(errorMessage = "Choose a clear photo before starting the analysis.") }
            return
        }
        val apiKey = apiKeyManager.getEffectiveApiKey()
        if (apiKey.isBlank()) {
            _uiState.update {
                it.copy(errorMessage = "Add a Gemini API key in Profile settings to run color analysis.")
            }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isAnalyzing = true, errorMessage = null) }
            try {
                val encodedPhoto = withContext(Dispatchers.IO) {
                    Base64.encodeToString(File(photoPath).readBytes(), Base64.NO_WRAP)
                }
                val prompt = """
                    Analyze visible personal color characteristics in this photo for fashion styling.
                    Lighting and camera color can distort appearance. Do not infer ethnicity, health,
                    personality, or identity. If the face or lighting is unclear, state that the result
                    is an estimate.
                    Return only JSON with this shape:
                    {
                      "season": "Spring, Summer, Autumn, or Winter; include a subtype when useful",
                      "undertone": "Warm, Cool, Neutral, or Olive",
                      "hairColor": "short visible description",
                      "eyeColor": "short visible description",
                      "recommendedColors": [{"name": "color name", "hex": "#RRGGBB"}],
                      "colorsToAvoid": [{"name": "color name", "hex": "#RRGGBB"}],
                      "rationale": "briefly explain the visible contrast and undertone cues and mention uncertainty"
                    }
                    Give 6 to 8 distinct colors in each palette. Hex values must be valid six-digit RGB colors.
                """.trimIndent()
                val request = GeminiGenerateContentRequest(
                    contents = listOf(
                        GeminiContent(
                            parts = listOf(
                                GeminiPart(text = prompt),
                                GeminiPart(inlineData = GeminiInlineData("image/jpeg", encodedPhoto))
                            )
                        )
                    ),
                    generationConfig = GeminiGenerationConfig(temperature = 0.2f)
                )
                val response = GeminiClient.apiService.generateTextContent(apiKey, request)
                val reply = response.candidates
                    ?.firstOrNull()
                    ?.content
                    ?.parts
                    ?.firstOrNull { !it.text.isNullOrBlank() }
                    ?.text
                    .orEmpty()
                val result = parseAnalysis(reply)
                val current = userProfileUseCase.getProfile().first() ?: UserProfile()
                val updated = current.copy(
                    colorSeason = result.season,
                    skinUndertone = result.undertone,
                    hairColorAnalyzed = result.hairColor,
                    eyeColorAnalyzed = result.eyeColor,
                    recommendedColors = result.recommendedColors.map { it.name },
                    recommendedColorHexes = result.recommendedColors.map { it.hex },
                    colorsToAvoid = result.colorsToAvoid.map { it.name },
                    colorsToAvoidHexes = result.colorsToAvoid.map { it.hex },
                    colorAnalysisRationale = result.rationale,
                    colorAnalysisPhotoPath = photoPath
                )
                userProfileUseCase.saveProfile(updated)
                _uiState.update {
                    it.copy(isAnalyzing = false, result = result, savedProfile = updated, errorMessage = null)
                }
            } catch (error: Exception) {
                if (error is CancellationException) throw error
                _uiState.update { it.copy(isAnalyzing = false, errorMessage = userMessage(error)) }
            }
        }
    }

    fun dismissError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    private fun persistAndDecodePhoto(uri: Uri): Pair<String, Bitmap> {
        val resolver = appContext.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            ?: throw IOException("Could not open the selected photo.")
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
            throw IOException("The selected file is not a readable image.")
        }
        var sampleSize = 1
        while (bounds.outWidth / sampleSize > MAX_IMAGE_DIMENSION ||
            bounds.outHeight / sampleSize > MAX_IMAGE_DIMENSION
        ) {
            sampleSize *= 2
        }
        val bitmap = resolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sampleSize })
        } ?: throw IOException("Could not decode the selected photo.")
        val directory = File(appContext.filesDir, "color-analysis")
        if (!directory.exists() && !directory.mkdirs()) {
            throw IOException("Could not prepare private photo storage.")
        }
        val output = File(directory, "selected-photo.jpg")
        FileOutputStream(output).use {
            if (!bitmap.compress(Bitmap.CompressFormat.JPEG, 88, it)) {
                throw IOException("Could not prepare the selected photo for analysis.")
            }
        }
        return output.absolutePath to bitmap
    }

    private fun parseAnalysis(reply: String): ColorAnalysisResult {
        val json = extractJsonObject(reply)
            ?: throw IllegalStateException("The AI response did not contain a color analysis.")
        val values = GeminiClient.moshi.adapter(Map::class.java).fromJson(json)
            ?: throw IllegalStateException("The AI response could not be read.")
        fun requiredText(key: String): String =
            values[key]?.toString()?.trim()?.takeIf(String::isNotEmpty)
                ?: throw IllegalStateException("The AI response is missing $key.")

        val recommended = parseSwatches(values["recommendedColors"])
        val avoid = parseSwatches(values["colorsToAvoid"])
        if (recommended.size < 3 || avoid.size < 3) {
            throw IllegalStateException("The AI response did not include enough valid color swatches.")
        }
        return ColorAnalysisResult(
            season = requiredText("season"),
            undertone = requiredText("undertone"),
            hairColor = requiredText("hairColor"),
            eyeColor = requiredText("eyeColor"),
            recommendedColors = recommended.take(8),
            colorsToAvoid = avoid.take(8),
            rationale = requiredText("rationale")
        )
    }

    private fun parseSwatches(raw: Any?): List<ColorSwatch> =
        (raw as? List<*>).orEmpty().mapNotNull { entry ->
            val item = entry as? Map<*, *> ?: return@mapNotNull null
            val name = item["name"]?.toString()?.trim()?.takeIf(String::isNotEmpty)
                ?: return@mapNotNull null
            val rawHex = item["hex"]?.toString()?.trim().orEmpty()
            val hex = if (rawHex.startsWith("#")) rawHex.uppercase() else "#${rawHex.uppercase()}"
            if (!HEX_COLOR.matches(hex)) return@mapNotNull null
            ColorSwatch(name, hex)
        }.distinctBy { it.hex }

    private fun extractJsonObject(reply: String): String? {
        val trimmed = reply.trim()
        val fence = Char(96).toString().repeat(3)
        val fenced = Regex(fence + "(?:json)?\\s*([\\s\\S]*?)" + fence, RegexOption.IGNORE_CASE)
            .find(trimmed)
            ?.groupValues
            ?.getOrNull(1)
        val candidate = fenced ?: trimmed
        val start = candidate.indexOf('{')
        val end = candidate.lastIndexOf('}')
        return candidate.takeIf { start >= 0 && end > start }?.substring(start, end + 1)
    }

    private fun userMessage(error: Exception): String = when (error) {
        is HttpException -> when (error.code()) {
            401 -> "The Gemini API key was rejected. Check it in Profile settings."
            403 -> "Gemini denied access to this model. Check API access and billing."
            429 -> "Gemini rate limit reached. Wait a little and try again."
            in 500..599 -> "Gemini is temporarily unavailable. Try again shortly."
            else -> "Color analysis failed (HTTP ${error.code()})."
        }
        is IOException -> error.localizedMessage ?: "Could not read or send the selected photo."
        else -> error.localizedMessage ?: "Color analysis failed. Please try again."
    }

    private companion object {
        const val MAX_IMAGE_DIMENSION = 1024
        val HEX_COLOR = Regex("^#[0-9A-F]{6}$")
    }
}

@Composable
fun LegacyColorAnalysisScreen(
    viewModel: LegacyColorAnalysisViewModel,
    onNavigateBack: () -> Unit
) {
    val state by viewModel.uiState.collectAsState()
    val picker = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent(),
        onResult = { uri -> uri?.let(viewModel::selectPhoto) }
    )

    Column(Modifier.fillMaxSize().background(DarkNavyBg)) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onNavigateBack) { Text("‹", color = TextPrimary, fontSize = 30.sp) }
            Column {
                Text("Personal color analysis", color = TextPrimary, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text("Discover a palette for your natural coloring", color = TextSecondary, fontSize = 13.sp)
            }
        }

        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                "Choose a clear, unfiltered face photo in soft natural daylight. The photo is copied to private app storage and sent to Gemini for analysis.",
                color = TextSecondary,
                fontSize = 13.sp
            )
            state.selectedPhoto?.let { bitmap ->
                Image(
                    bitmap.asImageBitmap(),
                    contentDescription = "Selected photo for color analysis",
                    modifier = Modifier.fillMaxWidth().height(320.dp).clip(RoundedCornerShape(22.dp)).background(CardElevated)
                )
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = { picker.launch("image/*") },
                    enabled = !state.isAnalyzing && !state.isPreparingPhoto,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(if (state.selectedPhoto == null) "Choose photo" else "Change photo")
                }
                if (state.selectedPhoto != null) {
                    OutlinedButton(onClick = viewModel::removePhoto) { Text("Remove") }
                }
            }
            if (state.isPreparingPhoto || state.isAnalyzing) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CircularProgressIndicator(Modifier.size(20.dp), color = RoyalElectricViolet)
                    Spacer(Modifier.width(10.dp))
                    Text(if (state.isAnalyzing) "Analyzing…" else "Preparing photo…", color = TextSecondary)
                }
            }
            state.errorMessage?.let { message ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF351A24)),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Row(
                        Modifier.fillMaxWidth().padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(message, color = Color(0xFFFFB4C0), modifier = Modifier.weight(1f))
                        TextButton(onClick = viewModel::dismissError) { Text("Dismiss") }
                    }
                }
            }
            Button(
                onClick = viewModel::analyzePhoto,
                enabled = state.selectedPhotoPath != null && !state.isPreparingPhoto && !state.isAnalyzing,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(if (state.isAnalyzing) "Analyzing…" else "Analyze my colors")
            }

            state.result?.let { result ->
                AnalysisResultCard(result)
            } ?: state.savedProfile?.takeIf { it.colorSeason.isNotBlank() }?.let { profile ->
                val recommendedSwatches = savedSwatches(profile.recommendedColors, profile.recommendedColorHexes)
                val avoidSwatches = savedSwatches(profile.colorsToAvoid, profile.colorsToAvoidHexes)
                Card(
                    colors = CardDefaults.cardColors(containerColor = CardElevated),
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(1.dp, CardBorder)
                ) {
                    Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Your saved palette", color = CoutureAmber, fontWeight = FontWeight.Bold)
                        Text(profile.colorSeason, color = TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                        Text("Undertone: ${profile.skinUndertone}", color = TextSecondary)
                        if (profile.hairColorAnalyzed.isNotBlank() || profile.eyeColorAnalyzed.isNotBlank()) {
                            Text("Hair: ${profile.hairColorAnalyzed} · Eyes: ${profile.eyeColorAnalyzed}", color = TextSecondary)
                        }
                        if (recommendedSwatches.isNotEmpty()) {
                            SwatchSection("Colors to try", recommendedSwatches)
                        } else if (profile.recommendedColors.isNotEmpty()) {
                            Text("Recommended: ${profile.recommendedColors.joinToString()}", color = TextPrimary)
                        }
                        if (avoidSwatches.isNotEmpty()) {
                            SwatchSection("Colors to use sparingly", avoidSwatches)
                        } else if (profile.colorsToAvoid.isNotEmpty()) {
                            Text("Try less often: ${profile.colorsToAvoid.joinToString()}", color = TextSecondary)
                        }
                        if (profile.colorAnalysisRationale.isNotBlank()) {
                            Text(profile.colorAnalysisRationale, color = TextSecondary, fontSize = 13.sp)
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun AnalysisResultCard(result: ColorAnalysisResult) {
    Card(
        colors = CardDefaults.cardColors(containerColor = CardElevated),
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, CardBorder)
    ) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Your color season", color = CoutureAmber, fontWeight = FontWeight.Bold)
            Text(result.season, color = TextPrimary, fontSize = 25.sp, fontWeight = FontWeight.Bold)
            Text("Undertone: ${result.undertone}", color = TextPrimary)
            Text("Hair: ${result.hairColor} · Eyes: ${result.eyeColor}", color = TextSecondary)
            Text(result.rationale, color = TextSecondary, fontSize = 13.sp)
            SwatchSection("Colors to try", result.recommendedColors)
            SwatchSection("Colors to use sparingly", result.colorsToAvoid)
            Text(
                "This is an estimate; lighting and camera settings can affect the result.",
                color = TextSecondary,
                fontSize = 12.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

private fun savedSwatches(names: List<String>, hexes: List<String>): List<ColorSwatch> =
    names.zip(hexes).mapNotNull { (name, rawHex) ->
        val normalized = if (rawHex.startsWith("#")) rawHex.uppercase() else "#${rawHex.uppercase()}"
        if (name.isBlank() || !Regex("^#[0-9A-F]{6}$").matches(normalized)) null
        else ColorSwatch(name, normalized)
    }

@Composable
private fun SwatchSection(title: String, swatches: List<ColorSwatch>) {
    if (swatches.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, color = TextPrimary, fontWeight = FontWeight.SemiBold)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items(swatches) { swatch ->
                val rgb = swatch.hex.removePrefix("#").toInt(16)
                val swatchColor = Color(
                    red = ((rgb shr 16) and 0xFF) / 255f,
                    green = ((rgb shr 8) and 0xFF) / 255f,
                    blue = (rgb and 0xFF) / 255f
                )
                Column(
                    Modifier.width(78.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Surface(
                        Modifier.size(54.dp).clip(CircleShape),
                        color = swatchColor,
                        shape = CircleShape,
                        border = BorderStroke(1.dp, CardBorder)
                    ) {}
                    Text(swatch.name, color = TextSecondary, fontSize = 10.sp, textAlign = TextAlign.Center, maxLines = 2)
                    Text(swatch.hex, color = TextSecondary, fontSize = 9.sp)
                }
            }
        }
    }
}
