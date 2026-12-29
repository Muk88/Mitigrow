package com.example.ui.screens

import android.util.Patterns
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Agriculture
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Park
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.R
import com.example.core.LocalAccountSession
import com.example.core.LocalAccountSessionStore
import com.example.core.attemptAutoSignIn
import com.example.core.onGoogleSignInClicked
import com.example.data.PendingSignUpProfile
import com.example.data.local.LocalMitiRepository
import com.example.data.local.MitiLocalDatabase
import com.example.ui.components.BouncingMascot
import com.example.ui.components.DuoButton
import com.example.ui.components.DuoCard
import com.example.ui.components.DuoOutlinedButton
import com.example.ui.components.DuoProgressBar
import com.example.ui.theme.DuoBlue
import com.example.ui.theme.DuoBlueShadow
import com.example.ui.theme.DuoGreen
import com.example.ui.theme.DuoGreenShadow
import com.example.ui.theme.DuoGreenTint
import com.example.ui.theme.DuoOrange
import com.example.ui.theme.DuoOrangeTint
import com.example.ui.theme.DuoRed
import com.example.ui.theme.DuoRedTint
import com.example.ui.theme.FredokaFontFamily
import kotlinx.coroutines.launch

private enum class AuthStep {
    LANDING,
    PICK_ROLE,
    MANUAL_SIGNUP,
    SIGN_IN
}

@Composable
fun AuthScreen(
    onGoogleAuthSuccess: (PendingSignUpProfile?) -> Unit,
    onLocalAuthSuccess: (LocalAccountSession) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val sessionStore = remember(context) { LocalAccountSessionStore(context) }
    val localDao = remember(context) { MitiLocalDatabase.getInstance(context).dao() }

    var step by rememberSaveable { mutableStateOf(AuthStep.LANDING) }
    var selectedRole by rememberSaveable { mutableStateOf("GROWER") }
    var manualName by rememberSaveable { mutableStateOf("") }
    var manualEmail by rememberSaveable { mutableStateOf("") }
    var manualNurseryName by rememberSaveable { mutableStateOf("") }
    var manualLocation by rememberSaveable { mutableStateOf("") }
    var signInEmail by rememberSaveable { mutableStateOf("") }

    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = { onGoogleAuthSuccess(null) },
            onUnauthenticated = { },
            scope = scope
        )
    }

    BackHandler(enabled = step != AuthStep.LANDING) {
        errorMessage = null
        step = when (step) {
            AuthStep.MANUAL_SIGNUP -> AuthStep.PICK_ROLE
            AuthStep.PICK_ROLE, AuthStep.SIGN_IN -> AuthStep.LANDING
            AuthStep.LANDING -> AuthStep.LANDING
        }
    }

    fun launchGoogleSignIn() {
        errorMessage = null
        isLoading = true
        onGoogleSignInClicked(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = {
                isLoading = false
                onGoogleAuthSuccess(null)
            },
            onAuthError = { msg ->
                isLoading = false
                errorMessage = msg
            },
            scope = scope,
            onAuthCancelled = {
                isLoading = false
            }
        )
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding(),
            contentAlignment = Alignment.Center
        ) {
            AnimatedContent(
                targetState = step,
                transitionSpec = {
                    val forward = targetState.ordinal >= initialState.ordinal
                    if (forward) {
                        (slideInHorizontally(tween(250)) { it / 2 } + fadeIn(tween(210))) togetherWith
                            (slideOutHorizontally(tween(210)) { -it / 3 } + fadeOut(tween(170)))
                    } else {
                        (slideInHorizontally(tween(250)) { -it / 2 } + fadeIn(tween(210))) togetherWith
                            (slideOutHorizontally(tween(210)) { it / 3 } + fadeOut(tween(170)))
                    }
                },
                label = "auth_step_transition",
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 520.dp)
            ) { currentStep ->
                when (currentStep) {
                    AuthStep.LANDING -> {
                        LandingStep(
                            onGetStarted = {
                                errorMessage = null
                                step = AuthStep.PICK_ROLE
                            },
                            onHaveAccount = {
                                errorMessage = null
                                step = AuthStep.SIGN_IN
                            }
                        )
                    }

                    AuthStep.PICK_ROLE -> {
                        PickRoleStep(
                            selectedRole = selectedRole,
                            onSelectRole = { selectedRole = it },
                            onBack = { step = AuthStep.LANDING },
                            onContinue = {
                                errorMessage = null
                                step = AuthStep.MANUAL_SIGNUP
                            }
                        )
                    }

                    AuthStep.MANUAL_SIGNUP -> {
                        ManualSignUpStep(
                            selectedRole = selectedRole,
                            name = manualName,
                            email = manualEmail,
                            nurseryName = manualNurseryName,
                            location = manualLocation,
                            isLoading = isLoading,
                            errorMessage = errorMessage,
                            onNameChange = { manualName = it; errorMessage = null },
                            onEmailChange = { manualEmail = it; errorMessage = null },
                            onNurseryNameChange = { manualNurseryName = it },
                            onLocationChange = { manualLocation = it },
                            onBack = { step = AuthStep.PICK_ROLE },
                            onCreateAccount = {
                                val trimmedName = manualName.trim()
                                val trimmedEmail = manualEmail.trim()
                                when {
                                    trimmedName.length < 2 -> errorMessage = "Enter your name"
                                    !Patterns.EMAIL_ADDRESS.matcher(trimmedEmail).matches() -> {
                                        errorMessage = "Enter a valid email"
                                    }
                                    else -> {
                                        errorMessage = null
                                        isLoading = true
                                        scope.launch {
                                            try {
                                                val session = LocalMitiRepository.createOrLoadManualAccount(
                                                    dao = localDao,
                                                    email = trimmedEmail,
                                                    displayName = trimmedName,
                                                    accountType = selectedRole,
                                                    nurseryName = manualNurseryName.trim(),
                                                    location = manualLocation.trim()
                                                )
                                                sessionStore.saveSession(session)
                                                isLoading = false
                                                onLocalAuthSuccess(session)
                                            } catch (e: Exception) {
                                                isLoading = false
                                                errorMessage = e.localizedMessage ?: "Could not create account"
                                            }
                                        }
                                    }
                                }
                            }
                        )
                    }

                    AuthStep.SIGN_IN -> {
                        SignInStep(
                            email = signInEmail,
                            isLoading = isLoading,
                            errorMessage = errorMessage,
                            onEmailChange = { signInEmail = it; errorMessage = null },
                            onBack = { step = AuthStep.LANDING },
                            onSignInEmail = {
                                val trimmedEmail = signInEmail.trim()
                                if (!Patterns.EMAIL_ADDRESS.matcher(trimmedEmail).matches()) {
                                    errorMessage = "Enter a valid email"
                                } else {
                                    errorMessage = null
                                    isLoading = true
                                    scope.launch {
                                        try {
                                            val session = LocalMitiRepository.signInByEmail(localDao, trimmedEmail)
                                            if (session != null) {
                                                sessionStore.saveSession(session)
                                                isLoading = false
                                                onLocalAuthSuccess(session)
                                            } else {
                                                isLoading = false
                                                errorMessage = "No account found for this email"
                                            }
                                        } catch (e: Exception) {
                                            isLoading = false
                                            errorMessage = e.localizedMessage ?: "Could not sign in"
                                        }
                                    }
                                }
                            },
                            onSignInGoogle = { launchGoogleSignIn() }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LandingStep(
    onGetStarted: () -> Unit,
    onHaveAccount: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Spacer(Modifier.height(16.dp))

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            BouncingMascot(size = 196.dp)
            Text(
                text = stringResource(R.string.app_name),
                fontFamily = FredokaFontFamily,
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.displayLarge,
                color = DuoGreen,
                textAlign = TextAlign.Center
            )
        }

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            DuoButton(
                text = "Get Started",
                onClick = onGetStarted,
                containerColor = DuoGreen,
                shadowColor = DuoGreenShadow,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("get_started_button")
            )
            DuoOutlinedButton(
                text = "I Already Have an Account",
                onClick = onHaveAccount,
                accentColor = DuoBlue,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("have_account_button")
            )
        }
    }
}

@Composable
private fun PickRoleStep(
    selectedRole: String,
    onSelectRole: (String) -> Unit,
    onBack: () -> Unit,
    onContinue: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(24.dp)) {
            StepTopBar(progress = 0.5f, onBack = onBack)

            Text(
                text = "Choose account",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground
            )

            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                RoleOptionCard(
                    title = "Grower",
                    icon = Icons.Filled.Park,
                    accent = DuoGreen,
                    tint = DuoGreenTint,
                    selected = selectedRole == "GROWER",
                    onClick = { onSelectRole("GROWER") },
                    modifier = Modifier.testTag("role_grower_card")
                )
                RoleOptionCard(
                    title = "Nursery / Farm",
                    icon = Icons.Filled.Agriculture,
                    accent = DuoOrange,
                    tint = DuoOrangeTint,
                    selected = selectedRole == "NURSERY",
                    onClick = { onSelectRole("NURSERY") },
                    modifier = Modifier.testTag("role_nursery_card")
                )
            }
        }

        DuoButton(
            text = "Continue",
            onClick = onContinue,
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp)
                .testTag("role_continue_button")
        )
    }
}

@Composable
private fun ManualSignUpStep(
    selectedRole: String,
    name: String,
    email: String,
    nurseryName: String,
    location: String,
    isLoading: Boolean,
    errorMessage: String?,
    onNameChange: (String) -> Unit,
    onEmailChange: (String) -> Unit,
    onNurseryNameChange: (String) -> Unit,
    onLocationChange: (String) -> Unit,
    onBack: () -> Unit,
    onCreateAccount: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            StepTopBar(progress = 1f, onBack = onBack)

            Text(
                text = "Create account",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground
            )

            OutlinedTextField(
                value = name,
                onValueChange = onNameChange,
                label = { Text("Name") },
                leadingIcon = { Icon(Icons.Filled.Person, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = DuoGreen,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outline
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("signup_name_input")
            )

            OutlinedTextField(
                value = email,
                onValueChange = onEmailChange,
                label = { Text("Email") },
                leadingIcon = { Icon(Icons.Filled.Email, contentDescription = null) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = DuoGreen,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outline
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("signup_email_input")
            )

            if (selectedRole == "NURSERY") {
                OutlinedTextField(
                    value = nurseryName,
                    onValueChange = onNurseryNameChange,
                    label = { Text("Nursery or farm name") },
                    leadingIcon = { Icon(Icons.Filled.Storefront, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = DuoOrange,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("signup_nursery_input")
                )
            }

            OutlinedTextField(
                value = location,
                onValueChange = onLocationChange,
                label = { Text("City or region") },
                leadingIcon = { Icon(Icons.Filled.LocationOn, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = DuoBlue,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outline
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("signup_location_input")
            )

            if (errorMessage != null) {
                ErrorBanner(errorMessage)
            }
        }

        DuoButton(
            text = "Create Account",
            onClick = onCreateAccount,
            loading = isLoading,
            enabled = !isLoading,
            containerColor = DuoGreen,
            shadowColor = DuoGreenShadow,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 12.dp, bottom = 8.dp)
                .testTag("create_manual_account_button")
        )
    }
}

@Composable
private fun SignInStep(
    email: String,
    isLoading: Boolean,
    errorMessage: String?,
    onEmailChange: (String) -> Unit,
    onBack: () -> Unit,
    onSignInEmail: () -> Unit,
    onSignInGoogle: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("signin_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Text(
                text = "Sign in",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground
            )

            OutlinedTextField(
                value = email,
                onValueChange = onEmailChange,
                label = { Text("Email") },
                leadingIcon = { Icon(Icons.Filled.Email, contentDescription = null) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = DuoBlue,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outline
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("signin_email_input")
            )

            if (errorMessage != null) {
                ErrorBanner(errorMessage)
            }

            DuoButton(
                text = "Sign In",
                onClick = onSignInEmail,
                loading = isLoading,
                enabled = !isLoading,
                containerColor = DuoBlue,
                shadowColor = DuoBlueShadow,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("email_sign_in_button")
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                HorizontalDivider(modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.outline)
                Text(
                    text = "OR",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                HorizontalDivider(modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.outline)
            }

            DuoOutlinedButton(
                text = stringResource(R.string.sign_in_google),
                onClick = onSignInGoogle,
                enabled = !isLoading,
                accentColor = DuoGreen,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("google_sign_in_button")
            )
        }

        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun StepTopBar(
    progress: Float,
    onBack: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        IconButton(
            onClick = onBack,
            modifier = Modifier.testTag("signup_back_button")
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Back",
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        DuoProgressBar(
            progress = progress,
            fillColor = DuoGreen,
            height = 14.dp,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun RoleOptionCard(
    title: String,
    icon: ImageVector,
    accent: Color,
    tint: Color,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    DuoCard(
        modifier = modifier.fillMaxWidth(),
        containerColor = if (selected) tint.copy(alpha = 0.55f) else MaterialTheme.colorScheme.surface,
        borderColor = if (selected) accent else MaterialTheme.colorScheme.outline,
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(CircleShape)
                        .background(accent),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(28.dp)
                    )
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            if (selected) {
                Icon(
                    imageVector = Icons.Filled.CheckCircle,
                    contentDescription = "Selected",
                    tint = accent,
                    modifier = Modifier.size(26.dp)
                )
            }
        }
    }
}

@Composable
private fun ErrorBanner(message: String) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = DuoRedTint,
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.labelMedium,
            color = DuoRed,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
        )
    }
}
