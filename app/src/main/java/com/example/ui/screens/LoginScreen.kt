package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.BusinessCenter
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.R
import com.example.data.firebase.AuthRepository
import com.example.data.firebase.EmailAuthOutcome
import com.example.data.firebase.GoogleSignInOutcome
import com.example.data.firebase.toFrenchFirebaseMessage
import com.example.model.UserProfile
import com.example.ui.components.PasswordField
import com.example.ui.theme.StatusSuccess
import kotlinx.coroutines.launch

data class PendingRegistration(
  val country: String,
  val firstName: String,
  val lastName: String,
  val businessSystem: String = "",
  val verificationEmailSent: Boolean = false,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FirebaseAuthScreen(
  authRepository: AuthRepository,
  onPrepareRegistration: (PendingRegistration) -> Unit,
  onAuthSuccess: () -> Unit,
  onOpenDeveloperDiagnostic: (() -> Unit)? = null,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()

  var selectedMode by rememberSaveable { mutableIntStateOf(0) } // 0 = Connexion, 1 = Création
  var isSubmitting by rememberSaveable { mutableStateOf(false) }
  var errorMessage by rememberSaveable { mutableStateOf<String?>(null) }
  var errorIsSecurityFailure by rememberSaveable { mutableStateOf(false) }
  var infoMessage by rememberSaveable { mutableStateOf<String?>(null) }

  // Login state
  var loginEmail by rememberSaveable { mutableStateOf("") }
  var loginPassword by rememberSaveable { mutableStateOf("") }

  // Sign-up state (Country entered FIRST before creating account)
  var signupCountry by rememberSaveable { mutableStateOf("") }
  var signupBusinessSystem by rememberSaveable { mutableStateOf("") }
  var signupFirstName by rememberSaveable { mutableStateOf("") }
  var signupLastName by rememberSaveable { mutableStateOf("") }
  var signupEmail by rememberSaveable { mutableStateOf("") }
  var signupPassword by rememberSaveable { mutableStateOf("") }
  var signupConfirmPassword by rememberSaveable { mutableStateOf("") }

  // Forgot password dialog state
  var showForgotPasswordDialog by rememberSaveable { mutableStateOf(false) }
  var resetEmail by rememberSaveable { mutableStateOf("") }
  var resetError by rememberSaveable { mutableStateOf<String?>(null) }
  var isSendingReset by rememberSaveable { mutableStateOf(false) }

  fun submitEmailSignIn() {
    if (isSubmitting) return
    errorMessage = null
    errorIsSecurityFailure = false
    infoMessage = null
    isSubmitting = true
    scope.launch {
      when (val outcome = authRepository.signInWithEmail(loginEmail, loginPassword, context)) {
        is EmailAuthOutcome.Success -> {
          isSubmitting = false
          onAuthSuccess()
        }
        is EmailAuthOutcome.Error -> {
          isSubmitting = false
          errorMessage = outcome.message
          errorIsSecurityFailure = outcome.isSecurityCheckFailure
        }
      }
    }
  }

  fun submitEmailSignUp() {
    if (isSubmitting) return
    errorMessage = null
    errorIsSecurityFailure = false
    infoMessage = null

    val cleanCountry = signupCountry.trim()
    val cleanSystem = signupBusinessSystem.trim().take(80)
    val cleanFirst = signupFirstName.trim()
    val cleanLast = signupLastName.trim()
    val cleanEmail = signupEmail.trim()

    when {
      cleanCountry.isBlank() -> {
        errorMessage = "Avant de créer votre compte, veuillez écrire le nom de votre pays."
        return
      }
      cleanFirst.isBlank() -> {
        errorMessage = "Veuillez saisir votre prénom."
        return
      }
      cleanEmail.isBlank() || !cleanEmail.contains("@") -> {
        errorMessage = "Veuillez saisir une adresse e-mail valide."
        return
      }
      signupPassword.length < 6 -> {
        errorMessage = "Le mot de passe doit contenir au moins 6 caractères."
        return
      }
      signupPassword != signupConfirmPassword -> {
        errorMessage = "Les deux mots de passe ne correspondent pas."
        return
      }
    }

    isSubmitting = true
    onPrepareRegistration(
      PendingRegistration(
        country = cleanCountry,
        firstName = cleanFirst,
        lastName = cleanLast,
        businessSystem = cleanSystem,
      )
    )
    scope.launch {
      when (
        val outcome =
          authRepository.createAccountWithEmail(
            email = cleanEmail,
            password = signupPassword,
            firstName = cleanFirst,
            lastName = cleanLast,
            context = context,
          )
      ) {
        is EmailAuthOutcome.Success -> {
          onPrepareRegistration(
            PendingRegistration(
              country = cleanCountry,
              firstName = cleanFirst,
              lastName = cleanLast,
              businessSystem = cleanSystem,
              verificationEmailSent = outcome.verificationEmailSent,
            )
          )
          isSubmitting = false
          onAuthSuccess()
        }
        is EmailAuthOutcome.Error -> {
          isSubmitting = false
          errorMessage = outcome.message
          errorIsSecurityFailure = outcome.isSecurityCheckFailure
        }
      }
    }
  }

  AuthBackdrop(
    icon = {
      Image(
        painter = painterResource(id = R.drawable.img_prospect_manager_logo),
        contentDescription = "Logo Prospect Manager",
        contentScale = ContentScale.Crop,
        modifier = Modifier.size(84.dp).clip(RoundedCornerShape(24.dp)),
      )
    },
    subtitle = "Votre assistant multi-secteurs de gestion des prospects et ventes",
  ) {
    Card(
      modifier = Modifier.fillMaxWidth(),
      colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
      elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
    ) {
      Column(
        modifier = Modifier.fillMaxWidth().padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        SecondaryTabRow(selectedTabIndex = selectedMode) {
          Tab(
            selected = selectedMode == 0,
            onClick = {
              selectedMode = 0
              errorMessage = null
            },
            text = { Text("Se connecter") },
            modifier = Modifier.testTag("auth_tab_login"),
          )
          Tab(
            selected = selectedMode == 1,
            onClick = {
              selectedMode = 1
              errorMessage = null
            },
            text = { Text("Créer un compte") },
            modifier = Modifier.testTag("auth_tab_signup"),
          )
        }

        if (infoMessage != null) {
          Surface(
            shape = RoundedCornerShape(12.dp),
            color = StatusSuccess.copy(alpha = 0.14f),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(12.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Icon(
                imageVector = Icons.Filled.CheckCircle,
                contentDescription = null,
                tint = StatusSuccess,
                modifier = Modifier.size(18.dp),
              )
              Text(
                text = infoMessage!!,
                color = MaterialTheme.colorScheme.onSurface,
                style = MaterialTheme.typography.bodySmall,
              )
            }
          }
        }

        if (errorMessage != null) {
          Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.errorContainer,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(
              modifier = Modifier.fillMaxWidth().padding(12.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Text(
                text = errorMessage!!,
                color = MaterialTheme.colorScheme.onErrorContainer,
                style = MaterialTheme.typography.bodySmall,
              )
              if (errorIsSecurityFailure && onOpenDeveloperDiagnostic != null) {
                OutlinedButton(
                  onClick = onOpenDeveloperDiagnostic,
                  modifier =
                    Modifier.fillMaxWidth()
                      .minimumInteractiveComponentSize()
                      .testTag("auth_error_diagnostic_btn"),
                ) {
                  Icon(
                    imageVector = Icons.Filled.BugReport,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                  )
                  Spacer(modifier = Modifier.width(6.dp))
                  Text("Ouvrir le diagnostic développeur")
                }
              }
            }
          }
        }

        if (selectedMode == 0) {
          OutlinedTextField(
            value = loginEmail,
            onValueChange = {
              loginEmail = it
              errorMessage = null
            },
            label = { Text("Adresse e-mail") },
            leadingIcon = { Icon(Icons.Filled.Email, contentDescription = null) },
            keyboardOptions =
              KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next),
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("login_email_input"),
          )

          PasswordField(
            value = loginPassword,
            onValueChange = {
              loginPassword = it
              errorMessage = null
            },
            label = "Mot de passe",
            fieldTestTag = "login_password_input",
            toggleTestTag = "login_password_toggle",
            imeAction = ImeAction.Done,
            onDone = { submitEmailSignIn() },
          )

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
          ) {
            TextButton(
              onClick = {
                resetEmail = loginEmail.trim()
                resetError = null
                showForgotPasswordDialog = true
              },
              modifier = Modifier.testTag("forgot_password_button"),
            ) {
              Text("Mot de passe oublié ?")
            }
          }

          Button(
            onClick = { submitEmailSignIn() },
            enabled = !isSubmitting,
            modifier =
              Modifier.fillMaxWidth()
                .height(50.dp)
                .minimumInteractiveComponentSize()
                .testTag("email_sign_in_button"),
            shape = RoundedCornerShape(14.dp),
          ) {
            if (isSubmitting) {
              CircularProgressIndicator(
                modifier = Modifier.size(20.dp),
                color = MaterialTheme.colorScheme.onPrimary,
                strokeWidth = 2.dp,
              )
              Spacer(modifier = Modifier.width(10.dp))
              Text("Connexion...")
            } else {
              Icon(
                imageVector = Icons.AutoMirrored.Filled.Login,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
              )
              Spacer(modifier = Modifier.width(8.dp))
              Text("Se connecter", style = MaterialTheme.typography.labelLarge)
            }
          }
        } else {
          // Sign-up mode: Country MUST be written first before creating account
          Text(
            text = "Écrivez votre pays avant de créer votre compte.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.primary,
          )

          OutlinedTextField(
            value = signupCountry,
            onValueChange = {
              signupCountry = it
              errorMessage = null
            },
            label = { Text("Votre pays *") },
            placeholder = { Text("Ex : Côte d'Ivoire, Bénin, Sénégal...") },
            leadingIcon = { Icon(Icons.Filled.Public, contentDescription = null) },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("signup_country_input"),
          )

          OutlinedTextField(
            value = signupBusinessSystem,
            onValueChange = {
              signupBusinessSystem = it
              errorMessage = null
            },
            label = { Text("Entreprise ou secteur d'activité (optionnel)") },
            placeholder = { Text("Ex : Longrich, Tasly, Immobilier, Assurance...") },
            leadingIcon = { Icon(Icons.Filled.BusinessCenter, contentDescription = null) },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("signup_business_system_input"),
          )

          SectorQuickChips(
            selectedSector = signupBusinessSystem,
            onSelectSector = {
              signupBusinessSystem = it
              errorMessage = null
            },
          )

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            OutlinedTextField(
              value = signupFirstName,
              onValueChange = {
                signupFirstName = it
                errorMessage = null
              },
              label = { Text("Prénom *") },
              keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
              singleLine = true,
              modifier = Modifier.weight(1f).testTag("signup_firstname_input"),
            )
            OutlinedTextField(
              value = signupLastName,
              onValueChange = {
                signupLastName = it
                errorMessage = null
              },
              label = { Text("Nom") },
              keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
              singleLine = true,
              modifier = Modifier.weight(1f).testTag("signup_lastname_input"),
            )
          }

          OutlinedTextField(
            value = signupEmail,
            onValueChange = {
              signupEmail = it
              errorMessage = null
            },
            label = { Text("Adresse e-mail *") },
            leadingIcon = { Icon(Icons.Filled.Email, contentDescription = null) },
            keyboardOptions =
              KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next),
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("signup_email_input"),
          )

          PasswordField(
            value = signupPassword,
            onValueChange = {
              signupPassword = it
              errorMessage = null
            },
            label = "Mot de passe (6 caractères min.) *",
            fieldTestTag = "signup_password_input",
            toggleTestTag = "signup_password_toggle",
            imeAction = ImeAction.Next,
          )

          PasswordField(
            value = signupConfirmPassword,
            onValueChange = {
              signupConfirmPassword = it
              errorMessage = null
            },
            label = "Confirmer le mot de passe *",
            fieldTestTag = "signup_confirm_password_input",
            toggleTestTag = "signup_confirm_password_toggle",
            imeAction = ImeAction.Done,
            onDone = { submitEmailSignUp() },
          )

          Button(
            onClick = { submitEmailSignUp() },
            enabled = !isSubmitting,
            modifier =
              Modifier.fillMaxWidth()
                .height(50.dp)
                .minimumInteractiveComponentSize()
                .testTag("create_account_button"),
            shape = RoundedCornerShape(14.dp),
          ) {
            if (isSubmitting) {
              CircularProgressIndicator(
                modifier = Modifier.size(20.dp),
                color = MaterialTheme.colorScheme.onPrimary,
                strokeWidth = 2.dp,
              )
              Spacer(modifier = Modifier.width(10.dp))
              Text("Création en cours...")
            } else {
              Icon(
                imageVector = Icons.Filled.PersonAdd,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
              )
              Spacer(modifier = Modifier.width(8.dp))
              Text("Créer mon compte", style = MaterialTheme.typography.labelLarge)
            }
          }
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          HorizontalDivider(modifier = Modifier.weight(1f))
          Text(
            text = "ou",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          HorizontalDivider(modifier = Modifier.weight(1f))
        }

        OutlinedButton(
          onClick = {
            if (isSubmitting) return@OutlinedButton
            isSubmitting = true
            errorMessage = null
            infoMessage = null
            scope.launch {
              when (val outcome = authRepository.signInWithGoogle(context)) {
                is GoogleSignInOutcome.Success -> {
                  isSubmitting = false
                  onAuthSuccess()
                }
                is GoogleSignInOutcome.Cancelled -> {
                  isSubmitting = false
                }
                is GoogleSignInOutcome.Error -> {
                  isSubmitting = false
                  errorMessage = outcome.message
                  errorIsSecurityFailure = outcome.isSecurityCheckFailure
                }
              }
            }
          },
          enabled = !isSubmitting,
          modifier =
            Modifier.fillMaxWidth()
              .height(48.dp)
              .minimumInteractiveComponentSize()
              .testTag("google_sign_in_button"),
          shape = RoundedCornerShape(14.dp),
        ) {
          Icon(
            imageVector = Icons.Filled.CloudDone,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(8.dp))
          Text("Continuer avec Google", style = MaterialTheme.typography.labelLarge)
        }

        if (BuildConfig.DEBUG && onOpenDeveloperDiagnostic != null) {
          TextButton(
            onClick = onOpenDeveloperDiagnostic,
            modifier = Modifier.fillMaxWidth().testTag("auth_debug_diagnostic_btn"),
          ) {
            Icon(
              imageVector = Icons.Filled.BugReport,
              contentDescription = null,
              modifier = Modifier.size(16.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text("Diagnostic App Check (Debug)")
          }
        }
      }
    }
  }

  if (showForgotPasswordDialog) {
    AlertDialog(
      onDismissRequest = { if (!isSendingReset) showForgotPasswordDialog = false },
      title = { Text("Réinitialiser le mot de passe") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text(
            text =
              "Saisissez votre adresse e-mail. Vous recevrez un lien sécurisé pour choisir un nouveau mot de passe.",
            style = MaterialTheme.typography.bodySmall,
          )
          OutlinedTextField(
            value = resetEmail,
            onValueChange = {
              resetEmail = it
              resetError = null
            },
            label = { Text("Adresse e-mail") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("forgot_password_email_input"),
          )
          if (resetError != null) {
            Text(
              text = resetError!!,
              color = MaterialTheme.colorScheme.error,
              style = MaterialTheme.typography.bodySmall,
            )
          }
        }
      },
      confirmButton = {
        Button(
          onClick = {
            if (isSendingReset) return@Button
            isSendingReset = true
            resetError = null
            scope.launch {
              val res = authRepository.sendPasswordResetEmail(resetEmail)
              isSendingReset = false
              res.fold(
                onSuccess = {
                  showForgotPasswordDialog = false
                  infoMessage =
                    "E-mail de réinitialisation envoyé à ${resetEmail.trim()} (vérifiez aussi vos spams)."
                },
                onFailure = { err ->
                  resetError = toFrenchFirebaseMessage(err)
                },
              )
            }
          },
          enabled = !isSendingReset,
          modifier = Modifier.testTag("forgot_password_submit_btn"),
        ) {
          Text(if (isSendingReset) "Envoi..." else "Envoyer le lien")
        }
      },
      dismissButton = {
        TextButton(
          onClick = { showForgotPasswordDialog = false },
          enabled = !isSendingReset,
        ) {
          Text("Annuler")
        }
      },
    )
  }
}

@Composable
fun CountryOnboardingScreen(
  defaultFirstName: String,
  defaultLastName: String,
  email: String,
  initialCountry: String,
  initialBusinessSystem: String = "",
  isSaving: Boolean,
  errorText: String?,
  onClearError: () -> Unit,
  onSubmit: (country: String, firstName: String, lastName: String, businessSystem: String) -> Unit,
  onSignOut: () -> Unit,
) {
  var country by rememberSaveable { mutableStateOf(initialCountry) }
  var businessSystem by rememberSaveable { mutableStateOf(initialBusinessSystem) }
  var firstName by rememberSaveable { mutableStateOf(defaultFirstName) }
  var lastName by rememberSaveable { mutableStateOf(defaultLastName) }

  AuthBackdrop(
    icon = {
      Image(
        painter = painterResource(id = R.drawable.img_prospect_manager_logo),
        contentDescription = "Logo Prospect Manager",
        contentScale = ContentScale.Crop,
        modifier = Modifier.size(84.dp).clip(RoundedCornerShape(24.dp)),
      )
    },
    subtitle = "Complétez votre profil avant d'accéder à votre espace",
  ) {
    Card(
      modifier = Modifier.fillMaxWidth(),
      colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
      elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
    ) {
      Column(
        modifier = Modifier.fillMaxWidth().padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Text(text = "Votre pays & activité", style = MaterialTheme.typography.titleLarge)
        if (email.isNotBlank()) {
          Text(
            text = "Compte : $email",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.primary,
          )
        }
        Text(
          text = "Indiquez votre pays d'activité, votre secteur ou entreprise (libre) et votre nom pour finaliser votre profil.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        OutlinedTextField(
          value = country,
          onValueChange = {
            country = it
            if (errorText != null) onClearError()
          },
          label = { Text("Votre pays *") },
          placeholder = { Text("Ex : Côte d'Ivoire, Bénin, Sénégal...") },
          leadingIcon = { Icon(Icons.Filled.Public, contentDescription = null) },
          singleLine = true,
          keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
          modifier = Modifier.fillMaxWidth().testTag("onboarding_country_input"),
        )

        OutlinedTextField(
          value = businessSystem,
          onValueChange = {
            businessSystem = it
            if (errorText != null) onClearError()
          },
          label = { Text("Entreprise ou secteur d'activité (optionnel)") },
          placeholder = { Text("Ex : Longrich, Tasly, Immobilier, Assurance...") },
          leadingIcon = { Icon(Icons.Filled.BusinessCenter, contentDescription = null) },
          singleLine = true,
          keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
          modifier = Modifier.fillMaxWidth().testTag("onboarding_business_system_input"),
        )

        SectorQuickChips(
          selectedSector = businessSystem,
          onSelectSector = {
            businessSystem = it
            if (errorText != null) onClearError()
          },
        )

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          OutlinedTextField(
            value = firstName,
            onValueChange = {
              firstName = it
              if (errorText != null) onClearError()
            },
            label = { Text("Prénom *") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
            modifier = Modifier.weight(1f).testTag("onboarding_firstname_input"),
          )
          OutlinedTextField(
            value = lastName,
            onValueChange = {
              lastName = it
              if (errorText != null) onClearError()
            },
            label = { Text("Nom") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            modifier = Modifier.weight(1f).testTag("onboarding_lastname_input"),
          )
        }

        if (errorText != null) {
          Text(
            text = errorText,
            color = MaterialTheme.colorScheme.error,
            style = MaterialTheme.typography.bodySmall,
          )
        }

        Button(
          onClick = { onSubmit(country, firstName, lastName, businessSystem) },
          enabled = !isSaving,
          modifier =
            Modifier.fillMaxWidth()
              .height(50.dp)
              .minimumInteractiveComponentSize()
              .testTag("onboarding_submit_button"),
          shape = RoundedCornerShape(14.dp),
        ) {
          if (isSaving) {
            CircularProgressIndicator(
              modifier = Modifier.size(20.dp),
              color = MaterialTheme.colorScheme.onPrimary,
              strokeWidth = 2.dp,
            )
            Spacer(modifier = Modifier.width(8.dp))
          }
          Text("Enregistrer et continuer")
        }

        OutlinedButton(
          onClick = onSignOut,
          modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize(),
          shape = RoundedCornerShape(14.dp),
        ) {
          Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(8.dp))
          Text("Changer de compte")
        }
      }
    }
  }
}

@Composable
fun PinLockScreen(
  userProfile: UserProfile?,
  pinError: String?,
  lockoutSeconds: Long = 0L,
  onUnlockWithPin: (String) -> Unit,
  onClearPinError: () -> Unit,
  onSignOut: () -> Unit,
) {
  var pin by rememberSaveable { mutableStateOf("") }
  var pinVisible by rememberSaveable { mutableStateOf(false) }

  AuthBackdrop(
    icon = {
      Icon(
        imageVector = Icons.Filled.Lock,
        contentDescription = "Verrouillage PIN",
        tint = MaterialTheme.colorScheme.onPrimary,
        modifier = Modifier.padding(16.dp).size(36.dp),
      )
    },
    subtitle = "Session protégée • Déverrouillez avec votre code PIN (4 à 6 chiffres)",
  ) {
    Card(
      modifier = Modifier.fillMaxWidth(),
      colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
      elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
    ) {
      Column(
        modifier = Modifier.fillMaxWidth().padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        userProfile?.let { profile ->
          Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Icon(
                imageVector = Icons.Filled.Person,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
              )
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = profile.displayName,
                  style = MaterialTheme.typography.titleSmall,
                  fontWeight = FontWeight.SemiBold,
                  color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
                Text(
                  text =
                    listOf(profile.email, profile.country)
                      .filter { it.isNotBlank() }
                      .joinToString(" • "),
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                )
              }
            }
          }
        }

        PinKeypadSection(
          pin = pin,
          pinVisible = pinVisible,
          authError = pinError,
          lockoutSeconds = lockoutSeconds,
          onTogglePinVisibility = { pinVisible = !pinVisible },
          onPinChange = { updated ->
            pin = updated
            if (pinError != null) onClearPinError()
          },
          onSubmitPin = { submitted ->
            onUnlockWithPin(submitted)
            pin = ""
          },
        )

        HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))

        OutlinedButton(
          onClick = {
            pin = ""
            onClearPinError()
            onSignOut()
          },
          modifier =
            Modifier.fillMaxWidth()
              .minimumInteractiveComponentSize()
              .testTag("disconnect_session_btn"),
          shape = RoundedCornerShape(14.dp),
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Filled.Logout,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(8.dp))
          Text("Se déconnecter / Changer de compte")
        }
      }
    }
  }
}

@Composable
fun AccountDisabledScreen(
  email: String,
  onSignOut: () -> Unit,
) {
  AuthBackdrop(
    icon = {
      Icon(
        imageVector = Icons.Filled.Block,
        contentDescription = "Compte désactivé",
        tint = MaterialTheme.colorScheme.onPrimary,
        modifier = Modifier.padding(16.dp).size(36.dp),
      )
    },
    subtitle = "Accès restreint par l'administrateur",
  ) {
    Card(
      modifier = Modifier.fillMaxWidth(),
      colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
      Column(
        modifier = Modifier.fillMaxWidth().padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
      ) {
        Icon(
          imageVector = Icons.Filled.Security,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.error,
          modifier = Modifier.size(40.dp),
        )
        Text(
          text = "Compte temporairement désactivé",
          style = MaterialTheme.typography.titleLarge,
          textAlign = TextAlign.Center,
        )
        Text(
          text =
            "Votre compte ($email) a été désactivé par un administrateur dans l'espace de gestion des utilisateurs.",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          textAlign = TextAlign.Center,
        )
        Button(
          onClick = onSignOut,
          modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize(),
        ) {
          Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null)
          Spacer(modifier = Modifier.width(8.dp))
          Text("Se déconnecter")
        }
      }
    }
  }
}

@Composable
fun ProfileLoadErrorScreen(
  errorMessage: String,
  onRetry: () -> Unit,
  onSignOut: () -> Unit,
) {
  AuthBackdrop(
    icon = {
      Icon(
        imageVector = Icons.Filled.ErrorOutline,
        contentDescription = "Erreur de chargement",
        tint = MaterialTheme.colorScheme.onPrimary,
        modifier = Modifier.padding(16.dp).size(36.dp),
      )
    },
    subtitle = "Impossible de charger votre profil",
  ) {
    Card(
      modifier = Modifier.fillMaxWidth(),
      colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
      Column(
        modifier = Modifier.fillMaxWidth().padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
      ) {
        Text(
          text = errorMessage,
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.error,
          textAlign = TextAlign.Center,
        )
        Button(
          onClick = onRetry,
          modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize(),
        ) {
          Icon(Icons.Filled.Refresh, contentDescription = null)
          Spacer(modifier = Modifier.width(8.dp))
          Text("Réessayer")
        }
        OutlinedButton(
          onClick = onSignOut,
          modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize(),
        ) {
          Text("Se déconnecter")
        }
      }
    }
  }
}

@Composable
private fun AuthBackdrop(
  icon: @Composable () -> Unit,
  subtitle: String,
  content: @Composable () -> Unit,
) {
  Box(
    modifier =
      Modifier.fillMaxSize()
        .background(
          Brush.verticalGradient(
            colors =
              listOf(
                MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                MaterialTheme.colorScheme.background,
                MaterialTheme.colorScheme.secondary.copy(alpha = 0.08f),
              )
          )
        )
        .safeDrawingPadding(),
    contentAlignment = Alignment.Center,
  ) {
    Column(
      modifier =
        Modifier.widthIn(max = 460.dp)
          .fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .padding(24.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
      Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.primary,
        shadowElevation = 6.dp,
      ) {
        icon()
      }

      Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
          text = "Prospect Manager",
          style = MaterialTheme.typography.displaySmall,
          color = MaterialTheme.colorScheme.primary,
          textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
          text = subtitle,
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          textAlign = TextAlign.Center,
        )
      }

      content()

      Text(
        text = "Votre session reste active après fermeture. Vous pouvez aussi configurer un code PIN de déverrouillage rapide.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
      )
    }
  }
}

@Composable
private fun SectorQuickChips(
  selectedSector: String,
  onSelectSector: (String) -> Unit,
) {
  val suggestions =
    listOf(
      "Longrich",
      "Tasly",
      "NOE",
      "Commerce",
      "Immobilier",
      "Assurance",
      "Services",
      "Formation",
    )
  Row(
    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
    horizontalArrangement = Arrangement.spacedBy(6.dp),
  ) {
    suggestions.forEach { sector ->
      val selected = selectedSector.equals(sector, ignoreCase = true)
      FilterChip(
        selected = selected,
        onClick = { onSelectSector(if (selected) "" else sector) },
        label = { Text(sector, style = MaterialTheme.typography.labelSmall) },
      )
    }
  }
}

@Composable
fun PinKeypadSection(
  pin: String,
  pinVisible: Boolean,
  authError: String?,
  lockoutSeconds: Long = 0L,
  onTogglePinVisibility: () -> Unit,
  onPinChange: (String) -> Unit,
  onSubmitPin: (String) -> Unit,
) {
  val isLockedOut = lockoutSeconds > 0L

  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Column {
      Text(text = "Code PIN (4 à 6 chiffres)", style = MaterialTheme.typography.titleMedium)
      Text(
        text = "Code local confidentiel • Appuyez sur Valider dès 4 chiffres",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
    IconButton(
      onClick = onTogglePinVisibility,
      modifier = Modifier.minimumInteractiveComponentSize().testTag("pin_visibility_toggle"),
    ) {
      Icon(
        imageVector = if (pinVisible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
        contentDescription = "Afficher/Masquer le PIN",
      )
    }
  }

  Row(
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    repeat(6) { index ->
      val filled = index < pin.length
      val isOptionalSlot = index >= 4
      Surface(
        shape = RoundedCornerShape(12.dp),
        color =
          when {
            filled -> MaterialTheme.colorScheme.primaryContainer
            isOptionalSlot -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.32f)
            else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
          },
        border =
          BorderStroke(
            if (filled) 1.5.dp else 1.dp,
            when {
              filled -> MaterialTheme.colorScheme.primary
              isOptionalSlot -> MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
              else -> MaterialTheme.colorScheme.outline
            },
          ),
        modifier = Modifier.size(44.dp).testTag("pin_slot_$index"),
      ) {
        Box(contentAlignment = Alignment.Center) {
          if (filled) {
            if (pinVisible) {
              Text(
                text = pin[index].toString(),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
              )
            } else {
              Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(11.dp),
              ) {}
            }
          }
        }
      }
    }
  }

  if (isLockedOut) {
    Surface(
      shape = RoundedCornerShape(12.dp),
      color = MaterialTheme.colorScheme.errorContainer,
      modifier = Modifier.fillMaxWidth().testTag("pin_lockout_banner"),
    ) {
      Text(
        text = "Trop de tentatives. Déverrouillage bloqué pendant ${lockoutSeconds}s.",
        color = MaterialTheme.colorScheme.onErrorContainer,
        style = MaterialTheme.typography.bodySmall,
        fontWeight = FontWeight.SemiBold,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
      )
    }
  } else if (authError != null) {
    Text(
      text = authError,
      color = MaterialTheme.colorScheme.error,
      style = MaterialTheme.typography.bodySmall,
      textAlign = TextAlign.Center,
      modifier = Modifier.testTag("pin_error_text"),
    )
  }

  val rows =
    listOf(
      listOf("1", "2", "3"),
      listOf("4", "5", "6"),
      listOf("7", "8", "9"),
    )
  Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
    rows.forEach { rowDigits ->
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        rowDigits.forEach { digit ->
          FilledTonalButton(
            onClick = {
              if (!isLockedOut && pin.length < 6) {
                val updated = pin + digit
                onPinChange(updated)
                if (updated.length == 6) {
                  onSubmitPin(updated)
                }
              }
            },
            enabled = !isLockedOut,
            modifier = Modifier.weight(1f).height(54.dp).testTag("pin_key_$digit"),
            shape = RoundedCornerShape(14.dp),
          ) {
            Text(text = digit, style = MaterialTheme.typography.titleLarge)
          }
        }
      }
    }
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      FilledTonalButton(
        onClick = { if (pin.isNotEmpty()) onPinChange(pin.dropLast(1)) },
        enabled = !isLockedOut && pin.isNotEmpty(),
        modifier = Modifier.weight(1f).height(54.dp).testTag("pin_key_backspace"),
        shape = RoundedCornerShape(14.dp),
      ) {
        Icon(
          imageVector = Icons.AutoMirrored.Filled.Backspace,
          contentDescription = "Effacer",
        )
      }
      FilledTonalButton(
        onClick = {
          if (!isLockedOut && pin.length < 6) {
            val updated = pin + "0"
            onPinChange(updated)
            if (updated.length == 6) {
              onSubmitPin(updated)
            }
          }
        },
        enabled = !isLockedOut,
        modifier = Modifier.weight(1f).height(54.dp).testTag("pin_key_0"),
        shape = RoundedCornerShape(14.dp),
      ) {
        Text(text = "0", style = MaterialTheme.typography.titleLarge)
      }
      Button(
        onClick = { onSubmitPin(pin) },
        enabled = !isLockedOut && pin.length in 4..6,
        modifier = Modifier.weight(1f).height(54.dp).testTag("pin_key_submit"),
        shape = RoundedCornerShape(14.dp),
      ) {
        Icon(imageVector = Icons.Filled.Check, contentDescription = "Valider")
      }
    }
  }
}
