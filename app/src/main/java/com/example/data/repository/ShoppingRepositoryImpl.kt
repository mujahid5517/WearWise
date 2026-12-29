package com.example.data.repository

import com.example.data.local.ApiKeyManager
import com.example.data.local.AppDatabase
import com.example.data.remote.GroqChatClient
import com.example.data.mapper.toDomain
import com.example.data.mapper.toEntity
import com.example.data.remote.GeminiClient
import com.example.data.remote.GeminiContent
import com.example.data.remote.GeminiGenerateContentRequest
import com.example.data.remote.GeminiPart
import com.example.data.remote.ShoppingCloudStore
import com.example.data.remote.generateTextContent
import com.example.domain.model.ClothingItem
import com.example.domain.model.ShoppingAnalysis
import com.example.domain.model.ShoppingBudget
import com.example.domain.model.ShoppingChatMessage
import com.example.domain.model.ShoppingItem
import com.example.domain.model.UserProfile
import com.example.domain.repository.ShoppingRepository
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeout
import java.util.UUID
import kotlin.math.min

class ShoppingRepositoryImpl(
    private val database: AppDatabase,
    private val cloudStore: ShoppingCloudStore,
    private val connectivity: Flow<Boolean>,
    private val apiKeyManager: ApiKeyManager? = null
) : ShoppingRepository {
    constructor(
        database: AppDatabase,
        apiKeyManager: ApiKeyManager,
        cloudStore: ShoppingCloudStore,
        connectivity: Flow<Boolean>
    ) : this(database, cloudStore, connectivity, apiKeyManager)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _syncMessage = MutableStateFlow<String?>(null)
    override val syncMessage: StateFlow<String?> = _syncMessage.asStateFlow()
    @Volatile private var isOnline = true
    @Volatile private var retryAttempt = 0
    private var retryJob: Job? = null

    init {
        scope.launch {
            connectivity.collect { online ->
                val becameOnline = online && !isOnline
                isOnline = online
                if (becameOnline || online) runSyncSafely { syncPending() }
            }
        }
        scope.launch { runSyncSafely { syncFromCloud() } }
        cloudStore.observeAuthState {
            scope.launch { runSyncSafely { syncFromCloud(); syncPending() } }
        }
    }

    override fun observeShoppingItems(): Flow<List<ShoppingItem>> {
        return combine(
            database.shoppingItemDao().observeAll(),
            cloudStore.signedInUid
        ) { rows, uid ->
            rows.filter { ownedByCurrentAccount(it.ownerUid, uid) }.map { it.toDomain() }
        }
    }

    override fun observePurchaseHistory(): Flow<List<ShoppingItem>> {
        return combine(
            database.shoppingItemDao().observePurchaseHistory(),
            cloudStore.signedInUid
        ) { rows, uid ->
            rows.filter { ownedByCurrentAccount(it.ownerUid, uid) }.map { it.toDomain() }
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun observeBudget(): Flow<ShoppingBudget> {
        return cloudStore.signedInUid
            .flatMapLatest { uid -> database.shoppingBudgetDao().observe(ownerKey(uid)) }
            .map { it?.toDomain() ?: ShoppingBudget() }
    }

    override suspend fun updateBudget(budget: ShoppingBudget) {
        val owner = ownerKey(cloudStore.signedInUid.value)
        val normalizedCurrency = budget.currency.trim().uppercase().ifBlank { "USD" }
        val normalized = budget.copy(
            amount = budget.amount.coerceAtLeast(0.0),
            currency = normalizedCurrency,
            updatedAt = System.currentTimeMillis()
        )
        database.shoppingBudgetDao().upsert(normalized.toEntity(owner))
        runSyncSafely { syncBudget() }
    }

    override suspend fun analyzeWardrobe(
        wardrobe: List<ClothingItem>,
        profile: UserProfile?,
        budget: Double,
        currency: String,
        occasion: String,
        weather: String?,
        focusCategory: String?,
        feedback: Map<String, List<Pair<String, Int>>>
    ): ShoppingAnalysis {
        val localAnalysis = ShoppingRecommendationEngine.analyze(
            wardrobe, profile, budget, currency, occasion, weather, focusCategory, feedback
        )
        if (apiKeyManager?.getEffectiveApiKey().isNullOrBlank()) return localAnalysis

        return try {
            val analysisRequest = buildString {
                append("Analyze the wardrobe gaps for the ").append(occasion).append(" occasion. ")
                append("Give a concise, evidence-based summary using only the supplied wardrobe and profile. ")
                append("Do not invent specific products, brands, store links, or market prices. ")
                append("Budget is a planning limit. Keep recommendations as categories and wardrobe guidance. ")
                if (!focusCategory.isNullOrBlank()) append("Focus on ").append(focusCategory).append(". ")
                if (feedback.isNotEmpty()) append("Available outfit preference feedback categories: ").append(feedback.keys.joinToString()).append(". ")
            }
            val aiSummary = requestAiReply(
                question = analysisRequest,
                history = emptyList(),
                wardrobe = wardrobe,
                profile = profile,
                budget = budget,
                currency = currency,
                occasion = occasion,
                weather = weather,
                focusCategory = focusCategory
            )
            localAnalysis.copy(summary = aiSummary)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            localAnalysis
        }
    }

    override suspend fun chat(
        question: String,
        history: List<ShoppingChatMessage>,
        wardrobe: List<ClothingItem>,
        profile: UserProfile?,
        budget: Double,
        currency: String,
        occasion: String,
        weather: String?,
        focusCategory: String?
    ): String {
        val apiKey = apiKeyManager?.getEffectiveApiKey()?.trim().orEmpty()
        if (apiKey.isBlank()) {
            return localChatResponse(question, history, wardrobe, profile, budget, currency, occasion, weather, focusCategory)
        }
        return try {
            requestAiReply(question, history, wardrobe, profile, budget, currency, occasion, weather, focusCategory)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            throw IllegalStateException(
                GeminiClient.describeConnectionFailure(error, apiKey, "shopping assistant"),
                error
            )
        }
    }

    private suspend fun requestAiReply(
        question: String,
        history: List<ShoppingChatMessage>,
        wardrobe: List<ClothingItem>,
        profile: UserProfile?,
        budget: Double,
        currency: String,
        occasion: String,
        weather: String?,
        focusCategory: String?
    ): String {
        val apiKey = apiKeyManager?.getEffectiveApiKey()?.trim().orEmpty()
        require(apiKey.isNotBlank()) { "Configure a Gemini API key in Profile settings to use AI shopping assistance." }
        val wardrobeContext = wardrobe.take(60).joinToString("\n") { item ->
            "- ${item.name} (${item.category}${item.subcategory.takeIf(String::isNotBlank)?.let { ", $it" }.orEmpty()}, " +
                "color ${item.color}, style ${item.style}, season ${item.season}, formality ${item.formality})"
        }.ifBlank { "No wardrobe items are saved." }
        val profileContext = profile?.let {
            listOf(it.stylePreferences.joinToString(), it.favoriteColors.joinToString(), it.colorSeason)
                .filter(String::isNotBlank).joinToString("; ")
        }.orEmpty().ifBlank { "No additional profile preferences." }
        val systemInstruction = GeminiContent(
            parts = listOf(
                GeminiPart(
                    text = "You are WearWise, a wardrobe and shopping planning assistant. Use only the context below. " +
                        "Never claim a live store catalog, exact product availability, brand, price, or purchase link. " +
                        "Clearly label suggestions and do not invent user data. Respect the user's budget as a planning limit.\n" +
                        "Occasion: $occasion\nWeather: ${weather.orEmpty()}\nFocus category: ${focusCategory.orEmpty()}\n" +
                        "Budget: $currency ${"%.2f".format(java.util.Locale.US, budget.coerceAtLeast(0.0))}\n" +
                        "Profile preferences: $profileContext\nWardrobe:\n$wardrobeContext"
                )
            )
        )
        val contents = history.takeLast(12).map { message ->
            GeminiContent(
                parts = listOf(GeminiPart(text = message.text)),
                role = if (message.isUser) "user" else "model"
            )
        } + GeminiContent(parts = listOf(GeminiPart(text = question)), role = "user")
        val response = withTimeout(30_000L) {
            GeminiClient.apiService.generateTextContent(
                apiKey,
                GeminiGenerateContentRequest(
                    contents = contents,
                    systemInstruction = systemInstruction
                )
            )
        }
        return response.candidates.orEmpty()
            .flatMap { it.content?.parts.orEmpty() }
            .mapNotNull { it.text?.trim()?.takeIf(String::isNotEmpty) }
            .joinToString("\n")
            .ifBlank { throw IllegalStateException("Gemini returned an empty response. Please try again.") }
    }

    private suspend fun localChatResponse(
        question: String,
        history: List<ShoppingChatMessage>,
        wardrobe: List<ClothingItem>,
        profile: UserProfile?,
        budget: Double,
        currency: String,
        occasion: String,
        weather: String?,
        focusCategory: String?
    ): String {
        val categoryCounts = wardrobe.groupingBy { it.category.ifBlank { "Uncategorized" } }.eachCount()
        val wardrobeSummary = categoryCounts.entries
            .sortedByDescending { it.value }
            .joinToString { "${it.value} ${it.key}" }
            .ifBlank { "no saved wardrobe items" }
        val profileStyle = profile?.stylePreferences.orEmpty().filter { it.isNotBlank() }
        val savedShoppingItems = database.shoppingItemDao().snapshot()
            .filter { ownedByCurrentAccount(it.ownerUid, cloudStore.signedInUid.value) && !it.isDeleted }
        val spent = savedShoppingItems
            .filter { it.status.equals("PURCHASED", true) && it.currency.equals(currency, true) }
            .sumOf { (it.actualPrice ?: it.estimatedPrice).coerceAtLeast(0.0) * it.quantity.coerceAtLeast(1) }
        val remainingBudget = (budget - spent).coerceAtLeast(0.0)
        val analysis = ShoppingRecommendationEngine.analyze(
            wardrobe, profile, remainingBudget, currency, occasion, weather, focusCategory, emptyMap()
        )
        val availableRecommendations = analysis.recommendations.filterNot { recommendation ->
            savedShoppingItems.any { saved ->
                (saved.status.equals("NEEDED", true) || saved.status.equals("PURCHASED", true)) &&
                    saved.category.isNotBlank() &&
                    (saved.category.equals(recommendation.category, true) ||
                        saved.category.contains(recommendation.category, true) ||
                        recommendation.category.contains(saved.category, true))
            }
        }
        apiKeyManager?.getGroqApiKey()?.takeIf { it.isNotBlank() }?.let { key ->
            val prompt = buildString {
                appendLine("Question: $question")
                appendLine("Occasion: $occasion; weather: ${weather ?: "not available"}; budget: $currency ${"%.2f".format(java.util.Locale.US, remainingBudget)}.")
                profile?.let { user ->
                    appendLine("Style: ${user.stylePreferences.joinToString().ifBlank { "not set" }}.")
                    appendLine("Favorite colors: ${user.favoriteColors.joinToString().ifBlank { "not set" }}.")
                    appendLine("Avoid: ${user.avoidedColors.joinToString().ifBlank { "not set" }}.")
                    appendLine("Color season: ${user.colorSeason}.")
                }
                appendLine("Closet (${wardrobe.size} items):")
                wardrobe.take(60).forEach { item ->
                    appendLine("- ${item.name}; ${item.category}/${item.subcategory}; ${item.color}; ${item.style}; ${item.occasion}.")
                }
                if (history.isNotEmpty()) {
                    appendLine("Recent chat:")
                    history.takeLast(10).forEach { message ->
                        appendLine("${if (message.isUser) "User" else "Assistant"}: ${message.text.take(1200)}")
                    }
                }
            }
            return GroqChatClient.generate(key, prompt)
        }
        return when {
            question.contains("budget", true) ->
                if (budget > 0) "Your configured shopping budget is $currency ${"%.2f".format(java.util.Locale.US, budget)}. Recommendations use this as a planning limit, not a product price; recorded purchases are tracked separately."
                else "You have not configured a shopping budget yet. Set one to get budget-aware wardrobe gap suggestions; purchases are tracked separately."
            question.contains("weather", true) && !weather.isNullOrBlank() ->
                "Current weather context is $weather. You have ${wardrobe.size} saved items across $wardrobeSummary. For $occasion, prioritize clothing suited to these conditions."
            question.contains("feedback", true) ->
                "Your closet has ${wardrobe.size} saved items across $wardrobeSummary. Outfit feedback is used by the wardrobe recommendations when available."
            question.contains("buy", true) || question.contains("next", true) ||
                question.contains("missing", true) || question.contains("gap", true) ||
                question.contains("recommend", true) -> {
                if (availableRecommendations.isEmpty()) {
                    if (wardrobe.isEmpty()) {
                        "Your closet is empty, and the starter categories are already on your shopping list. Add the pieces you own and I can compare your closet against that list."
                    } else {
                        "Your saved wardrobe and shopping list have no unaddressed category gap for $occasion. I won't invent a product; you can add a category to explore."
                    }
                } else {
                    val occasionLabel = when (occasion.lowercase()) {
                        "everyday" -> "everyday wear"
                        "work" -> "work"
                        "formal" -> "formal occasions"
                        "party" -> "a party"
                        "date night" -> "date night"
                        "travel" -> "travel"
                        else -> occasion
                    }
                    val ideas = availableRecommendations.joinToString(separator = "\n") { recommendation ->
                        val example = when (recommendation.category.lowercase()) {
                            "tops" -> "a versatile shirt, T-shirt or knit top"
                            "bottoms" -> "well-fitting trousers or jeans"
                            "outerwear" -> "a layer such as a cardigan, blazer or light jacket"
                            "shoes" -> "comfortable shoes suited to $occasionLabel"
                            "accessories" -> "a useful everyday accessory, such as a belt or bag"
                            else -> recommendation.name
                        }
                        "• ${recommendation.category}: $example"
                    }
                    val styleNote = profileStyle.firstOrNull()?.let {
                        " Your profile leans toward $it style."
                    }.orEmpty()
                    val color = profile?.favoriteColors?.firstOrNull()?.takeIf { it.isNotBlank() }
                        ?: profile?.recommendedColors?.firstOrNull()?.takeIf { it.isNotBlank() }
                    val colorNote = color?.let { " You could use $it as an accent color." }.orEmpty()

                    if (wardrobe.isEmpty()) {
                        "Your closet is empty, so I can't compare against clothes you already own yet. For $occasionLabel, consider:\n$ideas\n\nAdd your existing clothes to the closet and I'll identify the actual gaps. I can suggest categories, but no live store catalog or purchase links are connected."
                    } else {
                        val budgetNote = availableRecommendations
                            .filter { it.budgetTarget > 0 }
                            .joinToString { "${it.category}: $currency ${"%.2f".format(java.util.Locale.US, it.budgetTarget)} planning target" }
                            .takeIf { it.isNotBlank() }
                            ?.let { " Budget planning targets (not store prices): $it." }
                            .orEmpty()
                        "Based on your $wardrobeSummary, these are the main category gaps for $occasion:\n$ideas$styleNote$colorNote$budgetNote\n\nThese are category suggestions, not specific verified products."
                    }
                }
            }
            question.contains("outfit", true) ->
                "You have ${wardrobe.size} saved items across $wardrobeSummary. I can use your selected $occasion occasion" +
                    (profileStyle.firstOrNull()?.let { " and ${profileStyle.joinToString()} style preferences" } ?: "") +
                    (weather?.let { ", with weather context $it" } ?: "") +
                    " to guide outfit choices. No live product catalog is connected."
            else ->
                "Your saved closet has ${wardrobe.size} items across $wardrobeSummary. ${analysis.summary} I don't invent products or purchase links."
        }
    }

    override suspend fun addItem(item: ShoppingItem): Long {
        val owner = ownerKey(cloudStore.signedInUid.value)
        val activeBudget = database.shoppingBudgetDao().get(owner)
        val activeCurrency = activeBudget?.currency?.trim()?.uppercase()?.ifBlank { "USD" } ?: "USD"
        val itemCurrency = item.currency.trim().uppercase().ifBlank { activeCurrency }
        val now = System.currentTimeMillis()
        val prepared = item.copy(
            ownerUid = owner,
            remoteId = item.remoteId ?: UUID.randomUUID().toString(),
            currency = itemCurrency,
            quantity = item.quantity.coerceAtLeast(1),
            createdAt = now,
            updatedAt = now,
            isDeleted = false
        )
        val id = database.shoppingItemDao().insert(prepared.toEntity())
        syncItem(prepared.copy(id = id))
        return id
    }

    override suspend fun updateItem(item: ShoppingItem) {
        val existing = database.shoppingItemDao().getById(item.id) ?: return
        if (!ownedByCurrentAccount(existing.ownerUid, cloudStore.signedInUid.value)) return
        val activeBudget = database.shoppingBudgetDao().get(existing.ownerUid)
        val activeCurrency = activeBudget?.currency?.trim()?.uppercase()?.ifBlank { "USD" } ?: "USD"
        val itemCurrency = item.currency.trim().uppercase().ifBlank { existing.currency.ifBlank { activeCurrency } }
        val updated = item.copy(
            ownerUid = existing.ownerUid,
            remoteId = existing.remoteId ?: item.remoteId ?: UUID.randomUUID().toString(),
            currency = itemCurrency,
            quantity = item.quantity.coerceAtLeast(1),
            updatedAt = System.currentTimeMillis()
        )
        database.shoppingItemDao().update(updated.toEntity())
        syncItem(updated)
    }

    override suspend fun deleteItem(id: Long) {
        val existing = database.shoppingItemDao().getById(id) ?: return
        if (!ownedByCurrentAccount(existing.ownerUid, cloudStore.signedInUid.value)) return
        val deleted = existing.toDomain().copy(
            isDeleted = true,
            updatedAt = System.currentTimeMillis()
        )
        database.shoppingItemDao().update(deleted.toEntity())
        syncItem(deleted)
    }

    override suspend fun setFavorite(id: Long, favorite: Boolean) {
        val existing = database.shoppingItemDao().getById(id) ?: return
        if (!ownedByCurrentAccount(existing.ownerUid, cloudStore.signedInUid.value)) return
        database.shoppingItemDao().setFavorite(id, favorite, System.currentTimeMillis())
        database.shoppingItemDao().getById(id)?.toDomain()?.let { syncItem(it) }
    }

    private fun ownerKey(uid: String) = uid.ifBlank { "local" }

    private fun ownedByCurrentAccount(ownerUid: String, activeUid: String): Boolean =
        if (activeUid.isBlank()) ownerUid.isBlank() || ownerUid == "local" else ownerUid == activeUid

    private suspend fun syncFromCloud() {
        val uid = cloudStore.signedInUid.value
        if (!isOnline || uid.isBlank()) return
        runSyncSafely {
            var itemsSynced = true
            cloudStore.getItems().forEach { remote ->
                val dao = database.shoppingItemDao()
                val local = dao.getByRemoteId(remote.remoteId.orEmpty(), uid)
                if (local == null) {
                    dao.insert(remote.toEntity())
                } else if (remote.updatedAt >= local.updatedAt) {
                    dao.update(remote.copy(id = local.id).toEntity())
                } else if (!syncItem(local.toDomain())) itemsSynced = false
            }
            syncBudget()
            if (itemsSynced) {
                retryAttempt = 0
                _syncMessage.value = null
            }
        }
    }

    private suspend fun syncPending() {
        val uid = cloudStore.signedInUid.value
        if (!isOnline || uid.isBlank()) return
        runSyncSafely {
            var itemsSynced = true
            database.shoppingItemDao().snapshot()
                .filter { it.ownerUid == uid }
                .forEach { if (!syncItem(it.toDomain())) itemsSynced = false }
            syncBudget()
            if (itemsSynced) {
                retryAttempt = 0
                _syncMessage.value = null
            }
        }
    }

    private suspend fun syncItem(item: ShoppingItem): Boolean {
        val uid = cloudStore.signedInUid.value
        if (uid.isBlank()) {
            if (item.ownerUid.isBlank() || item.ownerUid == "local") {
                _syncMessage.value = "Saved on this device. Sign in to sync shopping across devices."
            }
            return false
        }
        if (!isOnline || item.ownerUid != uid) return false
        return try {
            cloudStore.saveItem(item)
            true
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            reportSyncFailure(error)
            false
        }
    }

    private suspend fun syncBudget() {
        val uid = cloudStore.signedInUid.value
        if (uid.isBlank()) {
            _syncMessage.value = "Saved on this device. Sign in to sync shopping across devices."
            return
        }
        if (!isOnline) return
        val dao = database.shoppingBudgetDao()
        val local = dao.get(uid)?.toDomain()
        val remote = cloudStore.getBudget()
        when {
            remote != null && (local == null || remote.updatedAt > local.updatedAt) ->
                dao.upsert(remote.toEntity(uid))
            local != null && (remote == null || local.updatedAt >= remote.updatedAt) ->
                cloudStore.saveBudget(local)
        }
    }

    private suspend fun runSyncSafely(block: suspend () -> Unit) {
        runShoppingSyncSafely(::reportSyncFailure, block)
    }

    @Synchronized
    private fun reportSyncFailure(error: Throwable) {
        _syncMessage.value = shoppingSyncErrorMessage(error)
        val code = firestoreErrorCode(error)
        if (code == FirebaseFirestoreException.Code.PERMISSION_DENIED ||
            code == FirebaseFirestoreException.Code.UNAUTHENTICATED
        ) return

        if (retryJob?.isActive == true) return
        val attempt = min(retryAttempt, 5)
        if (retryAttempt < 5) retryAttempt++
        retryJob = scope.launch {
            delay(2_000L * (1L shl attempt))
            retryJob = null
            if (isOnline && cloudStore.signedInUid.value.isNotBlank()) {
                runSyncSafely { syncFromCloud(); syncPending() }
            }
        }
    }
}

internal suspend fun runShoppingSyncSafely(
    onError: (Throwable) -> Unit,
    block: suspend () -> Unit
) {
    try {
        block()
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: Exception) {
        onError(error)
    }
}

internal fun shoppingSyncErrorMessage(error: Throwable): String {
    return shoppingSyncErrorMessage(firestoreErrorCode(error))
}

private fun firestoreErrorCode(error: Throwable): FirebaseFirestoreException.Code? =
    generateSequence(error) { it.cause }
        .filterIsInstance<FirebaseFirestoreException>()
        .firstOrNull()?.code

internal fun shoppingSyncErrorMessage(code: FirebaseFirestoreException.Code?): String {
    return when (code) {
        FirebaseFirestoreException.Code.PERMISSION_DENIED ->
            "Cloud sync permission denied. Your local shopping data is safe; deploy the shopping_items/{uid} Firestore rule and verify this account owns the document."
        FirebaseFirestoreException.Code.UNAUTHENTICATED ->
            "Cloud sync needs an authenticated account. Your local shopping data is safe."
        FirebaseFirestoreException.Code.UNAVAILABLE,
        FirebaseFirestoreException.Code.DEADLINE_EXCEEDED ->
            "Cloud sync is temporarily unavailable. Your local shopping data is safe and will retry."
        else ->
            "Shopping cloud sync failed. Your local data is safe; sync will retry when available."
    }
}