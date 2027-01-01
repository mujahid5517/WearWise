package com.example.presentation.profile

import android.content.Context
import android.graphics.Bitmap
import android.content.Intent
import android.provider.Settings
import android.util.Patterns
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.FlightTakeoff
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.LockReset
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Surface
import androidx.compose.material3.TextButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewModelScope
import coil.compose.AsyncImage
import com.example.data.local.ApiKeyManager
import com.example.data.remote.GeminiClient
import com.example.data.local.AppDatabase
import com.example.data.mapper.toDomain
import com.example.data.notification.OutfitReminderScheduler
import com.example.data.local.AppThemeMode
import com.example.domain.model.UserProfile
import com.example.domain.repository.AuthenticationRepository
import com.example.domain.repository.ProfileSyncException
import com.example.domain.usecase.UserProfileUseCase
import com.example.presentation.common.WearWiseButton
import com.example.presentation.common.WearWiseCard
import com.example.presentation.common.WearWiseDrawables
import com.example.presentation.common.WearWiseTopBar
import com.example.ui.theme.CardBorder
import com.example.ui.theme.CardElevated
import com.example.ui.theme.CoutureAmber
import com.example.ui.theme.CoutureEmerald
import com.example.ui.theme.CoutureRose
import com.example.ui.theme.DangerContainer
import com.example.ui.theme.DangerBorder
import com.example.ui.theme.DarkNavyBg
import com.example.ui.theme.RoyalElectricViolet
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthRecentLoginRequiredException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.io.File

class ProfileViewModel(
    private val userProfileUseCase: UserProfileUseCase,
    private val apiKeyManager: ApiKeyManager,
    private val authenticationRepository: AuthenticationRepository,
    private val database: AppDatabase,
    private val appContext: Context
) : ViewModel() {

    private val _profile = MutableStateFlow<UserProfile?>(null)
    val profile: StateFlow<UserProfile?> = _profile.asStateFlow()
    val authenticationState = authenticationRepository.state

    val customApiKey: StateFlow<String?> = apiKeyManager.customApiKeyFlow
    val geminiTextModel: StateFlow<com.example.data.local.GeminiTextModel> = apiKeyManager.geminiTextModelFlow

    private val _isTestingKey = MutableStateFlow(false)
    val isTestingKey: StateFlow<Boolean> = _isTestingKey.asStateFlow()

    private val _testMessage = MutableStateFlow<String?>(null)
    val testMessage: StateFlow<String?> = _testMessage.asStateFlow()

    private val _isTestSuccess = MutableStateFlow<Boolean?>(null)
    val isTestSuccess: StateFlow<Boolean?> = _isTestSuccess.asStateFlow()

    private val _accountAction = MutableStateFlow(ProfileActionState())
    val accountAction: StateFlow<ProfileActionState> = _accountAction.asStateFlow()

    init {
        authenticationRepository.state.value.user?.let { user ->
            _profile.value = (user.profile ?: UserProfile()).copy(
                firstName = user.displayName.orEmpty(),
                nickname = user.displayName.orEmpty(),
                email = user.email.orEmpty(),
                profileImage = user.photoUrl ?: user.profile?.profileImage
            )
        }
        loadProfile()
    }

    private fun loadProfile() {
        viewModelScope.launch {
            userProfileUseCase.getProfile().collect { p ->
                _profile.value = p
            }
        }
    }

    fun updateProfilePhoto(uriString: String) {
        viewModelScope.launch {
            _accountAction.value = ProfileActionState(isLoading = true)
            try {
                val user = authenticationRepository.state.value.user
                    ?: error("Sign in before updating your profile photo.")
                val localPath = persistProfilePhoto(uriString)
                val updatedProfile = (_profile.value ?: UserProfile()).copy(
                        profileImage = localPath,
                        profileImagePath = localPath,
                        firstName = user.displayName.orEmpty(),
                        email = user.email.orEmpty(),
                        updatedAt = System.currentTimeMillis()
                    )
                userProfileUseCase.saveProfile(updatedProfile)
                _profile.value = updatedProfile
                _accountAction.value = ProfileActionState(message = "Profile photo updated.")
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                _accountAction.value = ProfileActionState(
                    error = error.localizedMessage ?: "Photo upload failed."
                )
            }
        }
    }

    private fun persistProfilePhoto(uriString: String): String {
        val source = android.net.Uri.parse(uriString)
        val directory = File(appContext.filesDir, "profile_images").apply { mkdirs() }
        val destination = File(directory, "avatar_${System.currentTimeMillis()}.jpg")
        appContext.contentResolver.openInputStream(source)?.use { input ->
            destination.outputStream().use { output -> input.copyTo(output) }
        } ?: error("Could not read the selected profile photo.")
        directory.listFiles()
            ?.filter { it != destination && it.isFile }
            ?.forEach { it.delete() }
        return destination.absolutePath
    }

    fun updateProfileBitmap(bitmap: Bitmap, context: Context) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val file = File(context.cacheDir, "user_profile_avatar_${System.currentTimeMillis()}.jpg")
                file.outputStream().use { output ->
                    check(bitmap.compress(Bitmap.CompressFormat.JPEG, 90, output)) {
                        "Could not encode the selected profile photo."
                    }
                }
                updateProfilePhoto(android.net.Uri.fromFile(file).toString())
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                _accountAction.value = ProfileActionState(error = error.localizedMessage ?: "Photo upload failed.")
            }
        }
    }

    fun saveCustomApiKey(key: String) {
        apiKeyManager.saveCustomApiKey(key)
        _testMessage.value = null
        _isTestSuccess.value = null
    }

    fun clearCustomApiKey() {
        apiKeyManager.clearCustomApiKey()
        _testMessage.value = null
        _isTestSuccess.value = null
    }

    fun setGeminiTextModel(model: com.example.data.local.GeminiTextModel) {
        apiKeyManager.setGeminiTextModel(model)
    }

    fun testApiKey(key: String) {
        viewModelScope.launch {
            _isTestingKey.value = true
            _testMessage.value = "Pinging Google Gemini API..."
            _isTestSuccess.value = null

            val result = apiKeyManager.testApiKey(key)
            result.fold(
                onSuccess = { msg ->
                    _testMessage.value = "✓ $msg"
                    _isTestSuccess.value = true
                },
                onFailure = { err ->
                    _testMessage.value = "✕ Error: ${err.localizedMessage ?: "Invalid API Key"}"
                    _isTestSuccess.value = false
                }
            )
            _isTestingKey.value = false
        }
    }

    fun resetTestState() {
        _testMessage.value = null
        _isTestSuccess.value = null
    }

    fun resetPreferences() {
        viewModelScope.launch {
            userProfileUseCase.resetPreferences()
        }
    }

    fun saveProfile(profile: UserProfile, currentPassword: String, onSuccess: () -> Unit) {
        val fullName = profile.firstName.trim()
        val email = profile.email.trim()
        val currentEmail = authenticationRepository.state.value.user?.email.orEmpty()
        val emailChanged = !email.equals(currentEmail, ignoreCase = true)
        if (fullName.isEmpty()) {
            _accountAction.value = ProfileActionState(error = "Full name cannot be empty.")
            return
        }
        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            _accountAction.value = ProfileActionState(error = "Enter a valid email address.")
            return
        }
        if (emailChanged && currentPassword.isBlank()) {
            _accountAction.value = ProfileActionState(error = "Enter your current password to change your email.")
            return
        }

        viewModelScope.launch {
            _accountAction.value = ProfileActionState(isLoading = true)
            try {
                val verificationResult = authenticationRepository.updateProfile(
                    profile.copy(firstName = fullName, nickname = fullName, email = email),
                    currentPassword
                )
                val activeEmail = authenticationRepository.state.value.user?.email ?: email
                val updatedProfile = profile.copy(
                    firstName = fullName,
                    nickname = fullName,
                    email = activeEmail,
                    updatedAt = System.currentTimeMillis()
                )
                userProfileUseCase.saveProfile(updatedProfile)
                _profile.value = updatedProfile
                val message = verificationResult.pendingEmail?.let {
                    "Profile updated. Verify the link sent to $it to change your email."
                } ?: "Profile updated."
                _accountAction.value = ProfileActionState(message = message)
                onSuccess()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                _accountAction.value = ProfileActionState(error = accountErrorMessage(error))
            }
        }
    }

    fun refreshAccount() {
        viewModelScope.launch {
            try {
                val previousEmail = authenticationRepository.state.value.user?.email
                val user = authenticationRepository.refreshCurrentUser() ?: return@launch
                userProfileUseCase.getProfile().first()?.let { _profile.value = it }
                if (!user.email.isNullOrBlank() && !user.email.equals(previousEmail, ignoreCase = true)) {
                    _accountAction.value = ProfileActionState(message = "Email address updated.")
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                _accountAction.value = ProfileActionState(error = accountErrorMessage(error))
            }
        }
    }

    fun changePassword(
        currentPassword: String,
        password: String,
        confirmPassword: String,
        onSuccess: () -> Unit
    ) {
        if (currentPassword.isBlank()) {
            _accountAction.value = ProfileActionState(error = "Enter your current password.")
            return
        }
        if (password != confirmPassword) {
            _accountAction.value = ProfileActionState(error = "Passwords do not match.")
            return
        }
        if (password.length < 8 || password.none(Char::isLetter) || password.none(Char::isDigit)) {
            _accountAction.value = ProfileActionState(error = "Use at least 8 characters with letters and numbers.")
            return
        }
        viewModelScope.launch {
            _accountAction.value = ProfileActionState(isLoading = true)
            try {
                authenticationRepository.updatePassword(currentPassword, password)
                _accountAction.value = ProfileActionState(message = "Password changed.")
                onSuccess()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                _accountAction.value = ProfileActionState(error = accountErrorMessage(error))
            }
        }
    }

    private fun accountErrorMessage(error: Exception): String = when (error) {
        is ProfileSyncException -> error.message ?: "Profile synchronization failed. Retry profile synchronization."
        is FirebaseAuthInvalidCredentialsException -> "The current password is incorrect."
        is FirebaseAuthRecentLoginRequiredException -> "Sign in again before changing your account details."
        is FirebaseAuthUserCollisionException -> "An account already uses that email address."
        is FirebaseAuthWeakPasswordException -> "Choose a stronger password."
        is FirebaseNetworkException -> "Network unavailable. Check your connection and try again."
        is FirebaseFirestoreException -> when (error.code) {
            FirebaseFirestoreException.Code.PERMISSION_DENIED ->
                "Firestore denied profile access. Check the users/{uid} security rule."
            FirebaseFirestoreException.Code.UNAVAILABLE,
            FirebaseFirestoreException.Code.DEADLINE_EXCEEDED ->
                "Firestore is temporarily unavailable. Try again."
            else -> "Profile synchronization failed (${error.code}). Try again."
        }
        else -> error.localizedMessage ?: "Account update failed."
    }

    fun deleteAccount(password: String, onSuccess: () -> Unit) {
        viewModelScope.launch {
            val uid = authenticationRepository.state.value.user?.uid
            if (uid.isNullOrBlank()) {
                _accountAction.value = ProfileActionState(error = "Sign in before deleting your account.")
                return@launch
            }
            _accountAction.value = ProfileActionState(isLoading = true)
            try {
                authenticationRepository.deleteAccount(password)
                database.userProfileDao().deleteProfile(uid)
                _accountAction.value = ProfileActionState()
                onSuccess()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                _accountAction.value = ProfileActionState(error = accountErrorMessage(error))
            }
        }
    }

    fun clearAccountMessage() { _accountAction.value = ProfileActionState() }

    fun setOutfitNotificationsEnabled(enabled: Boolean) {
        appContext.getSharedPreferences(OutfitReminderScheduler.PREFERENCES_NAME, Context.MODE_PRIVATE)
            .edit().putBoolean(OutfitReminderScheduler.KEY_OUTFIT_REMINDERS, enabled).apply()
        viewModelScope.launch(Dispatchers.IO) {
            val uid = authenticationRepository.state.value.user?.uid ?: return@launch
            val scheduler = OutfitReminderScheduler(appContext)
            database.weeklyScheduleDao().getAllForOwner(uid).map { it.toDomain() }.forEach { plan ->
                if (enabled) scheduler.schedule(plan) else scheduler.cancel(plan.dateIso)
            }
        }
    }
}

data class ProfileActionState(val isLoading: Boolean = false, val error: String? = null, val message: String? = null)

@Composable
fun ProfileScreen(
    viewModel: ProfileViewModel,
    themeMode: AppThemeMode,
    emailVerified: Boolean,
    onThemeModeChanged: (AppThemeMode) -> Unit,
    onNavigateBack: () -> Unit,
    onNavigateToSettings: () -> Unit = {},
    onNavigateToColorAnalysis: () -> Unit,
    onNavigateToTrips: () -> Unit = {},
    onNavigateToIkawnConfiguration: () -> Unit = {},
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val profileState by viewModel.profile.collectAsState()
    val authState by viewModel.authenticationState.collectAsState()
    val accountAction by viewModel.accountAction.collectAsState()
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner, viewModel) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) viewModel.refreshAccount()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val authenticatedUser = authState.user
    val profile = profileState ?: (authenticatedUser?.profile ?: UserProfile()).copy(
        firstName = authenticatedUser?.displayName.orEmpty(),
        nickname = authenticatedUser?.displayName.orEmpty(),
        email = authenticatedUser?.email.orEmpty(),
        profileImage = authenticatedUser?.photoUrl ?: authenticatedUser?.profile?.profileImage
    )

    var showEditProfileDialog by remember { mutableStateOf(false) }

    // Avatar pickers
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = { uri ->
            if (uri != null) {
                viewModel.updateProfilePhoto(uri.toString())
            }
        }
    )

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicturePreview(),
        onResult = { bitmap ->
            if (bitmap != null) {
                viewModel.updateProfileBitmap(bitmap, context)
            }
        }
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(DarkNavyBg)
            .testTag("profile_screen")
    ) {
        WearWiseTopBar(
            title = "WEARWISE",
            subtitle = "STYLE PROFILE",
            userAvatarRes = WearWiseDrawables.UserAvatar,
            showNotification = false
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 10.dp)
        ) {
            // Authenticated profile, observed from users/{uid} in Firestore.
            WearWiseCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(72.dp)
                            .clip(CircleShape)
                            .border(2.dp, RoyalElectricViolet, CircleShape)
                            .background(CardElevated)
                    ) {
                        if (!profile.profileImage.isNullOrEmpty()) {
                            AsyncImage(
                                model = profile.profileImage,
                                contentDescription = profile.firstName,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Icon(Icons.Default.Person, contentDescription = "Profile photo not set", tint = TextSecondary, modifier = Modifier.align(Alignment.Center).size(34.dp))
                        }
                    }

                    Spacer(modifier = Modifier.width(16.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = profile.firstName.ifBlank { "WEARWISE MEMBER" }.uppercase(),
                                fontSize = 16.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = TextPrimary,
                                maxLines = 1
                            )
                            if (emailVerified) {
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("VERIFIED", fontSize = 8.sp, fontWeight = FontWeight.Bold, color = CoutureEmerald)
                            }
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(text = profile.email, fontSize = 12.sp, color = TextSecondary)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = profile.stylePreferences.joinToString().ifBlank { "Personal style profile" },
                            fontSize = 10.sp, color = CoutureAmber, maxLines = 1
                        )
                    }
                    TextButton(onClick = {
                        viewModel.clearAccountMessage()
                        showEditProfileDialog = true
                    }) {
                        Icon(Icons.Default.Edit, contentDescription = null, tint = RoyalElectricViolet, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(3.dp))
                        Text("Edit", color = RoyalElectricViolet, fontSize = 11.sp)
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(0.dp))
                    .clickable { onNavigateToColorAnalysis() },
                color = RoyalElectricViolet.copy(alpha = 0.15f),
                shape = RoundedCornerShape(0.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, RoyalElectricViolet.copy(alpha = 0.5f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(CoutureAmber.copy(alpha = 0.2f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("🎨", fontSize = 20.sp)
                        }
                        Column {
                            Text(
                                text = "AI Personal Color Analysis",
                                color = TextPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp
                            )
                            Text(
                                text = if (profile.colorSeason.isNotBlank()) "Palette: ${profile.colorSeason}" else "Discover your seasonal color palette",
                                color = CoutureAmber,
                                fontSize = 12.sp
                            )
                        }
                    }
                    Icon(
                        imageVector = Icons.Default.AutoAwesome,
                        contentDescription = null,
                        tint = CoutureAmber
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(0.dp))
                    .clickable { onNavigateToTrips() },
                color = CoutureAmber.copy(alpha = 0.12f),
                shape = RoundedCornerShape(0.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, CoutureAmber.copy(alpha = 0.4f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(CoutureAmber.copy(alpha = 0.2f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.FlightTakeoff,
                                contentDescription = null,
                                tint = CoutureAmber,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        Column {
                            Text(
                                text = "AI Travel Packing Assistant",
                                color = TextPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp
                            )
                            Text(
                                text = "Personalized packing lists & outfit itineraries",
                                color = CoutureAmber,
                                fontSize = 12.sp
                            )
                        }
                    }
                    Icon(
                        imageVector = Icons.Default.FlightTakeoff,
                        contentDescription = null,
                        tint = CoutureAmber
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Text("SETTINGS", fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp, color = RoyalElectricViolet)
            Spacer(modifier = Modifier.height(8.dp))
            WearWiseCard(modifier = Modifier.fillMaxWidth()) {
                Column {
                    ProfileActionRow(Icons.Default.Tune, "Appearance, AI & account settings", onClick = onNavigateToSettings)
                    ProfileActionRow(Icons.Default.Notifications, "Notification Settings") {
                        context.startActivity(
                            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                                .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                        )
                    }
                    ProfileActionRow(Icons.Default.Key, "iKawn Service Details", onClick = onNavigateToIkawnConfiguration)
                }
            }

            if (accountAction.error != null || accountAction.message != null) {
                Text(
                    accountAction.error ?: accountAction.message.orEmpty(),
                    color = if (accountAction.error != null) MaterialTheme.colorScheme.error else CoutureEmerald,
                    fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp)
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // User Personal Photo for Virtual Try-On
            Text("PERSONAL VIRTUAL TRY-ON AVATAR", fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp, color = CoutureAmber)
            Spacer(modifier = Modifier.height(8.dp))

            WearWiseCard(modifier = Modifier.fillMaxWidth()) {
                Column {
                    Text(
                        text = "Use your actual photo so AI applies outfits directly onto your body and silhouette.",
                        fontSize = 12.sp,
                        color = TextSecondary,
                        lineHeight = 17.sp
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = { cameraLauncher.launch(null) },
                            colors = ButtonDefaults.buttonColors(containerColor = CardElevated),
                            shape = RoundedCornerShape(0.dp),
                            modifier = Modifier
                                .weight(1f)
                                .border(1.dp, CardBorder, RoundedCornerShape(0.dp))
                        ) {
                            Icon(Icons.Default.CameraAlt, contentDescription = null, tint = TextPrimary, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Camera", fontSize = 12.sp, color = TextPrimary)
                        }

                        Button(
                            onClick = {
                                photoPickerLauncher.launch(
                                    androidx.activity.result.PickVisualMediaRequest(
                                        ActivityResultContracts.PickVisualMedia.ImageOnly
                                    )
                                )
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = CardElevated),
                            shape = RoundedCornerShape(0.dp),
                            modifier = Modifier
                                .weight(1f)
                                .border(1.dp, CardBorder, RoundedCornerShape(0.dp))
                        ) {
                            Icon(Icons.Default.PhotoLibrary, contentDescription = null, tint = CoutureAmber, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Gallery", fontSize = 12.sp, color = CoutureAmber)
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Neural Calibration Summary
            Text("CALIBRATION PROFILE", fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp, color = CoutureAmber)
            Spacer(modifier = Modifier.height(8.dp))

            WearWiseCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    CalibrationRow("Dress Environment", profile.dressEnvironment)
                    CalibrationRow("Style DNA", profile.stylePreferences.joinToString(", "))
                    CalibrationRow("Silhouette Matrix", profile.silhouetteArchetype)
                    CalibrationRow("Microclimate", profile.climate)
                    CalibrationRow("Occasions", profile.commonOccasions.joinToString(", "))
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Reset Preferences Button
            Button(
                onClick = {
                    viewModel.resetPreferences()
                    Toast.makeText(context, "Personal style preferences cleared.", Toast.LENGTH_SHORT).show()
                },
                colors = ButtonDefaults.buttonColors(containerColor = CardElevated),
                shape = RoundedCornerShape(0.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .border(1.dp, CardBorder, RoundedCornerShape(0.dp))
                    .testTag("reset_preferences_button")
            ) {
                Icon(Icons.Default.Refresh, contentDescription = null, tint = CoutureAmber, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Reset Learned Preferences", fontSize = 13.sp, color = TextPrimary)
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Sign Out
            Button(
                onClick = onSignOut,
                colors = ButtonDefaults.buttonColors(containerColor = DangerContainer),
                shape = RoundedCornerShape(0.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .border(1.dp, DangerBorder, RoundedCornerShape(0.dp))
                    .testTag("sign_out_button")
            ) {
                Text("Sign Out / Switch Identity", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = CoutureRose)
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }

    if (showEditProfileDialog) {
        var fullName by remember { mutableStateOf(profile.firstName) }
        var email by remember { mutableStateOf(profile.email) }
        var currentPassword by remember { mutableStateOf("") }
        var gender by remember { mutableStateOf(profile.gender) }
        var location by remember { mutableStateOf(profile.region) }
        var styles by remember { mutableStateOf(profile.stylePreferences.joinToString(", ")) }
        val emailChanged = !email.trim().equals(profile.email.trim(), ignoreCase = true)
        AlertDialog(
            onDismissRequest = {
                showEditProfileDialog = false
                viewModel.clearAccountMessage()
            },
            title = { Text("Edit Profile", color = TextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
                    Text("Update only the personal details you choose to share.", color = TextSecondary, fontSize = 12.sp)
                    Spacer(Modifier.height(12.dp))
                    ProfileEditField("Full name", fullName) { fullName = it }
                    ProfileEditField("Email address", email, KeyboardType.Email) { email = it }
                    if (emailChanged) {
                        PasswordEditField("Current password to change email", currentPassword) { currentPassword = it }
                    }
                    ProfileEditField("Gender (optional)", gender) { gender = it }
                    ProfileEditField("Location (optional)", location) { location = it }
                    ProfileEditField("Preferred styles (comma separated)", styles) { styles = it }
                    if (accountAction.error != null) {
                        Text(accountAction.error.orEmpty(), color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
                    }
                }
            },
            confirmButton = {
                TextButton(enabled = !accountAction.isLoading, onClick = {
                    viewModel.saveProfile(profile.copy(
                        firstName = fullName.trim(), nickname = fullName.trim(), email = email.trim(), gender = gender.trim(),
                        region = location.trim(), stylePreferences = styles.split(',').map(String::trim).filter(String::isNotEmpty)
                    ), currentPassword) {
                        showEditProfileDialog = false
                    }
                }) { Text(if (accountAction.isLoading) "Saving…" else "Save", color = RoyalElectricViolet) }
            },
            dismissButton = {
                TextButton(onClick = {
                    showEditProfileDialog = false
                    viewModel.clearAccountMessage()
                }) { Text("Cancel", color = TextSecondary) }
            },
            containerColor = DarkNavyBg
        )
    }

}

@Composable
private fun ProfileActionRow(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, danger: Boolean = false, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(0.dp)).clickable(onClick = onClick).padding(vertical = 12.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = if (danger) MaterialTheme.colorScheme.error else CoutureAmber, modifier = Modifier.size(19.dp))
        Spacer(Modifier.width(10.dp))
        Text(title, color = if (danger) MaterialTheme.colorScheme.error else TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun ProfileEditField(
    label: String,
    value: String,
    keyboardType: KeyboardType = KeyboardType.Text,
    onValueChange: (String) -> Unit
) {
    OutlinedTextField(
        value = value, onValueChange = onValueChange, label = { Text(label) }, singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType, imeAction = ImeAction.Next),
        colors = OutlinedTextFieldDefaults.colors(focusedTextColor = TextPrimary, unfocusedTextColor = TextPrimary, focusedBorderColor = RoyalElectricViolet, unfocusedBorderColor = CardBorder),
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
    )
}

@Composable
private fun PasswordEditField(label: String, value: String, onValueChange: (String) -> Unit) {
    OutlinedTextField(
        value = value, onValueChange = onValueChange, label = { Text(label) }, singleLine = true,
        visualTransformation = PasswordVisualTransformation(),
        colors = OutlinedTextFieldDefaults.colors(focusedTextColor = TextPrimary, unfocusedTextColor = TextPrimary, focusedBorderColor = RoyalElectricViolet, unfocusedBorderColor = CardBorder),
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun CalibrationRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, fontSize = 12.sp, color = TextSecondary)
        Text(value, fontSize = 12.sp, fontWeight = FontWeight.Medium, color = TextPrimary, maxLines = 1)
    }
}
