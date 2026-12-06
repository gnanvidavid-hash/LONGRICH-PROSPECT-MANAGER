package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Pin
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.model.UserProfileSummary
import com.example.ui.components.PasswordField

@Composable
fun LoginScreen(
  hasPassword: Boolean,
  hasPin: Boolean,
  savedUsers: List<UserProfileSummary>,
  activeUser: UserProfileSummary?,
  isSessionConnected: Boolean,
  displayName: String,
  authError: String?,
  forgotPasswordError: String?,
  onCreateAccount:
    (
      country: String,
      lastName: String,
      firstName: String,
      password: String,
      confirmPassword: String,
      pin: String,
      confirmPin: String,
    ) -> Unit,
  onSetupMissingPin: (pin: String, confirmPin: String) -> Unit,
  onUnlockWithPin: (pin: String, preferredUserId: String?) -> Unit,
  onLoginWithPassword: (password: String, preferredUserId: String?) -> Unit,
  onDisconnectSession: () -> Unit,
  onResetForgottenPassword:
    (
      lastName: String,
      firstName: String,
      country: String,
      pin: String,
      newPassword: String,
      confirmNewPassword: String,
      onSuccess: () -> Unit,
    ) -> Unit,
  onClearError: () -> Unit,
  onClearForgotPasswordError: () -> Unit,
) {
  var country by rememberSaveable { mutableStateOf("") }
  var countryConfirmed by rememberSaveable { mutableStateOf(false) }
  var localCountryError by rememberSaveable { mutableStateOf<String?>(null) }

  var lastName by rememberSaveable { mutableStateOf("") }
  var firstName by rememberSaveable { mutableStateOf("") }
  var password by rememberSaveable { mutableStateOf("") }
  var confirmPassword by rememberSaveable { mutableStateOf("") }
  var pin by rememberSaveable { mutableStateOf("") }
  var confirmPin by rememberSaveable { mutableStateOf("") }
  var pinVisible by rememberSaveable { mutableStateOf(false) }

  var creatingNewAccount by rememberSaveable { mutableStateOf(false) }
  var forcePasswordLogin by rememberSaveable { mutableStateOf(false) }
  var signInWithPinMode by rememberSaveable { mutableStateOf(false) }
  var selectedUserId by rememberSaveable { mutableStateOf<String?>(null) }
  var showForgotDialog by remember { mutableStateOf(false) }

  val isConnectedPinOnlyLock =
    isSessionConnected && activeUser != null && activeUser.hasPin && !creatingNewAccount && !forcePasswordLogin
  val isConnectedMissingPin =
    isSessionConnected && activeUser != null && !activeUser.hasPin && !creatingNewAccount && !forcePasswordLogin
  val isRegistrationFlow = creatingNewAccount || (savedUsers.isEmpty() && !forcePasswordLogin)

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
        Icon(
          imageVector =
            when {
              isConnectedPinOnlyLock -> Icons.Filled.Lock
              isConnectedMissingPin -> Icons.Filled.Pin
              isRegistrationFlow && !countryConfirmed -> Icons.Filled.Public
              isRegistrationFlow -> Icons.Filled.PersonAdd
              else -> Icons.AutoMirrored.Filled.Login
            },
          contentDescription = "Prospect Manager",
          tint = MaterialTheme.colorScheme.onPrimary,
          modifier = Modifier.padding(16.dp).size(36.dp),
        )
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
          text =
            when {
              isConnectedPinOnlyLock ->
                "Bonjour ${activeUser?.fullName ?: displayName} • Déverrouillez avec votre code PIN"
              isConnectedMissingPin -> "Définissez votre code PIN à 5 chiffres"
              isRegistrationFlow && !countryConfirmed ->
                "Indiquez votre pays avant de créer votre compte"
              isRegistrationFlow -> "Créez votre compte personnel"
              else -> "Connectez-vous par mot de passe ou code PIN"
            },
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          textAlign = TextAlign.Center,
        )
      }

      Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
      ) {
        when {
          isConnectedPinOnlyLock -> {
            // Connected session: NEVER ask password — unlock exclusively via 5-digit PIN
            Column(
              modifier = Modifier.fillMaxWidth().padding(20.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
              activeUser?.let { user ->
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
                        text = user.fullName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                      )
                      if (user.country.isNotBlank()) {
                        Text(
                          text = "Session connectée • ${user.country}",
                          style = MaterialTheme.typography.bodySmall,
                          color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                        )
                      }
                    }
                  }
                }
              }

              PinKeypadSection(
                pin = pin,
                pinVisible = pinVisible,
                authError = authError,
                onTogglePinVisibility = { pinVisible = !pinVisible },
                onPinChange = { updated ->
                  pin = updated
                  if (authError != null) onClearError()
                },
                onSubmitPin = { submitted ->
                  onUnlockWithPin(submitted, activeUser?.id)
                  pin = ""
                },
              )

              HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))

              OutlinedButton(
                onClick = {
                  pin = ""
                  onClearError()
                  onDisconnectSession()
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

              TextButton(
                onClick = {
                  onClearForgotPasswordError()
                  showForgotDialog = true
                },
                modifier = Modifier.testTag("pin_forgot_password_button"),
              ) {
                Text("Mot de passe oublié ?")
              }
            }
          }

          isConnectedMissingPin -> {
            Column(
              modifier = Modifier.fillMaxWidth().padding(20.dp),
              verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              Text(text = "Configurer le code PIN", style = MaterialTheme.typography.titleLarge)
              OutlinedTextField(
                value = pin,
                onValueChange = { raw ->
                  pin = raw.filter { it.isDigit() }.take(5)
                  if (authError != null) onClearError()
                },
                label = { Text("Code PIN (5 chiffres) *") },
                singleLine = true,
                visualTransformation =
                  if (pinVisible) VisualTransformation.None else PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                modifier = Modifier.fillMaxWidth().testTag("setup_pin_input"),
              )
              OutlinedTextField(
                value = confirmPin,
                onValueChange = { raw ->
                  confirmPin = raw.filter { it.isDigit() }.take(5)
                  if (authError != null) onClearError()
                },
                label = { Text("Confirmer le code PIN *") },
                singleLine = true,
                visualTransformation =
                  if (pinVisible) VisualTransformation.None else PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                modifier = Modifier.fillMaxWidth().testTag("setup_confirm_pin_input"),
              )
              if (authError != null) {
                Text(
                  text = authError,
                  color = MaterialTheme.colorScheme.error,
                  style = MaterialTheme.typography.bodySmall,
                )
              }
              Button(
                onClick = { onSetupMissingPin(pin, confirmPin) },
                modifier = Modifier.fillMaxWidth().height(50.dp).minimumInteractiveComponentSize(),
              ) {
                Text("Enregistrer le code PIN")
              }
              OutlinedButton(
                onClick = {
                  pin = ""
                  confirmPin = ""
                  onClearError()
                  onDisconnectSession()
                },
                modifier = Modifier.fillMaxWidth().height(48.dp).minimumInteractiveComponentSize(),
              ) {
                Text("Se déconnecter")
              }
            }
          }

          isRegistrationFlow && !countryConfirmed -> {
            // Mandatory Step 1: Every user writes their country before creating their account
            Column(
              modifier = Modifier.fillMaxWidth().padding(20.dp),
              verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              Text(text = "Votre pays", style = MaterialTheme.typography.titleLarge)
              Text(
                text = "Avant de créer votre compte, veuillez écrire le nom de votre pays.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )

              OutlinedTextField(
                value = country,
                onValueChange = {
                  country = it
                  localCountryError = null
                  if (authError != null) onClearError()
                },
                label = { Text("Écrivez votre pays *") },
                placeholder = { Text("Ex : Côte d'Ivoire, Bénin, Sénégal...") },
                leadingIcon = { Icon(Icons.Filled.Public, contentDescription = null) },
                singleLine = true,
                isError = localCountryError != null,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                modifier = Modifier.fillMaxWidth().testTag("register_country_input"),
              )

              if (localCountryError != null) {
                Text(
                  text = localCountryError!!,
                  color = MaterialTheme.colorScheme.error,
                  style = MaterialTheme.typography.bodySmall,
                )
              }

              Button(
                onClick = {
                  if (country.isBlank()) {
                    localCountryError = "Veuillez écrire votre pays pour continuer."
                  } else {
                    localCountryError = null
                    countryConfirmed = true
                    onClearError()
                  }
                },
                modifier =
                  Modifier.fillMaxWidth()
                    .height(50.dp)
                    .minimumInteractiveComponentSize()
                    .testTag("register_country_continue_btn"),
                shape = RoundedCornerShape(14.dp),
              ) {
                Text("Continuer", style = MaterialTheme.typography.labelLarge)
              }

              HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))

              OutlinedButton(
                onClick = {
                  creatingNewAccount = false
                  forcePasswordLogin = savedUsers.isEmpty()
                  onClearError()
                },
                modifier =
                  Modifier.fillMaxWidth()
                    .height(48.dp)
                    .minimumInteractiveComponentSize()
                    .testTag("switch_to_login_button"),
                shape = RoundedCornerShape(14.dp),
              ) {
                Icon(
                  imageVector = Icons.AutoMirrored.Filled.Login,
                  contentDescription = null,
                  modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Se connecter", style = MaterialTheme.typography.labelLarge)
              }
            }
          }

          isRegistrationFlow -> {
            // Step 2: Account registration with confirmed country
            Column(
              modifier = Modifier.fillMaxWidth().padding(20.dp),
              verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              Text(text = "Créer un compte", style = MaterialTheme.typography.titleLarge)

              Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                modifier = Modifier.fillMaxWidth(),
              ) {
                Row(
                  modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                  ) {
                    Icon(
                      imageVector = Icons.Filled.Public,
                      contentDescription = null,
                      tint = MaterialTheme.colorScheme.primary,
                      modifier = Modifier.size(18.dp),
                    )
                    Text(
                      text = "Pays : ${country.trim()}",
                      style = MaterialTheme.typography.labelLarge,
                      color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                  }
                  TextButton(
                    onClick = { countryConfirmed = false },
                    modifier = Modifier.testTag("register_edit_country_btn"),
                  ) {
                    Icon(
                      imageVector = Icons.Filled.Edit,
                      contentDescription = "Modifier le pays",
                      modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Modifier")
                  }
                }
              }

              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                OutlinedTextField(
                  value = lastName,
                  onValueChange = {
                    lastName = it
                    if (authError != null) onClearError()
                  },
                  label = { Text("Nom *") },
                  singleLine = true,
                  keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                  modifier = Modifier.weight(1f).testTag("register_lastname_input"),
                )
                OutlinedTextField(
                  value = firstName,
                  onValueChange = {
                    firstName = it
                    if (authError != null) onClearError()
                  },
                  label = { Text("Prénom *") },
                  singleLine = true,
                  keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                  modifier = Modifier.weight(1f).testTag("register_firstname_input"),
                )
              }

              PasswordField(
                value = password,
                onValueChange = {
                  password = it
                  if (authError != null) onClearError()
                },
                label = "Mot de passe (min. 4 car.) *",
                fieldTestTag = "login_password_input",
                toggleTestTag = "login_password_toggle",
                imeAction = ImeAction.Next,
              )

              PasswordField(
                value = confirmPassword,
                onValueChange = {
                  confirmPassword = it
                  if (authError != null) onClearError()
                },
                label = "Reconfirmer le mot de passe *",
                fieldTestTag = "login_confirm_password_input",
                toggleTestTag = "login_confirm_password_toggle",
                imeAction = ImeAction.Next,
              )

              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                OutlinedTextField(
                  value = pin,
                  onValueChange = { raw ->
                    pin = raw.filter { it.isDigit() }.take(5)
                    if (authError != null) onClearError()
                  },
                  label = { Text("Code PIN (5 chiffres) *") },
                  singleLine = true,
                  visualTransformation =
                    if (pinVisible) VisualTransformation.None else PasswordVisualTransformation(),
                  keyboardOptions =
                    KeyboardOptions(keyboardType = KeyboardType.NumberPassword, imeAction = ImeAction.Next),
                  trailingIcon = {
                    IconButton(onClick = { pinVisible = !pinVisible }) {
                      Icon(
                        imageVector =
                          if (pinVisible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                        contentDescription = "Afficher/Masquer PIN",
                      )
                    }
                  },
                  modifier = Modifier.weight(1f).testTag("register_pin_input"),
                )

                OutlinedTextField(
                  value = confirmPin,
                  onValueChange = { raw ->
                    confirmPin = raw.filter { it.isDigit() }.take(5)
                    if (authError != null) onClearError()
                  },
                  label = { Text("Confirmer PIN *") },
                  singleLine = true,
                  visualTransformation =
                    if (pinVisible) VisualTransformation.None else PasswordVisualTransformation(),
                  keyboardOptions =
                    KeyboardOptions(keyboardType = KeyboardType.NumberPassword, imeAction = ImeAction.Done),
                  modifier = Modifier.weight(1f).testTag("register_confirm_pin_input"),
                )
              }

              if (authError != null) {
                Text(
                  text = authError,
                  color = MaterialTheme.colorScheme.error,
                  style = MaterialTheme.typography.bodySmall,
                )
              }

              Button(
                onClick = {
                  onCreateAccount(
                    country,
                    lastName,
                    firstName,
                    password,
                    confirmPassword,
                    pin,
                    confirmPin,
                  )
                },
                modifier =
                  Modifier.fillMaxWidth()
                    .height(52.dp)
                    .minimumInteractiveComponentSize()
                    .testTag("login_submit_button"),
                shape = RoundedCornerShape(14.dp),
              ) {
                Text(text = "Créer mon compte", style = MaterialTheme.typography.labelLarge)
              }

              OutlinedButton(
                onClick = {
                  creatingNewAccount = false
                  forcePasswordLogin = savedUsers.isEmpty()
                  onClearError()
                },
                modifier =
                  Modifier.fillMaxWidth()
                    .height(48.dp)
                    .minimumInteractiveComponentSize()
                    .testTag("switch_to_login_button"),
                shape = RoundedCornerShape(14.dp),
              ) {
                Icon(
                  imageVector = Icons.AutoMirrored.Filled.Login,
                  contentDescription = null,
                  modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Se connecter", style = MaterialTheme.typography.labelLarge)
              }
            }
          }

          else -> {
            // Disconnected / Switch-user Sign-In screen: recognizes user by Password OR 5-digit PIN
            SignInRecognitionCardContent(
              savedUsers = savedUsers,
              selectedUserId = selectedUserId,
              signInWithPinMode = signInWithPinMode && savedUsers.isNotEmpty(),
              password = password,
              pin = pin,
              pinVisible = pinVisible,
              hasPassword = hasPassword,
              authError = authError,
              onSelectUser = { uid ->
                selectedUserId = uid
                if (authError != null) onClearError()
              },
              onToggleAuthMode = { usePin ->
                signInWithPinMode = usePin
                pin = ""
                password = ""
                onClearError()
              },
              onPasswordChange = {
                password = it
                if (authError != null) onClearError()
              },
              onTogglePinVisibility = { pinVisible = !pinVisible },
              onPinChange = {
                pin = it
                if (authError != null) onClearError()
              },
              onLoginWithPassword = {
                onLoginWithPassword(password, selectedUserId)
              },
              onLoginWithPin = { submitted ->
                onUnlockWithPin(submitted, selectedUserId)
                pin = ""
              },
              onOpenForgotPassword = {
                onClearForgotPasswordError()
                showForgotDialog = true
              },
              onStartCreateAccount = {
                creatingNewAccount = true
                forcePasswordLogin = false
                country = ""
                countryConfirmed = false
                lastName = ""
                firstName = ""
                password = ""
                confirmPassword = ""
                pin = ""
                confirmPin = ""
                localCountryError = null
                onClearError()
              },
            )
          }
        }
      }

      Text(
        text = "Verrouillage automatique actif après 5 minutes d'inactivité.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
      )
    }
  }

  if (showForgotDialog) {
    ForgotPasswordDialog(
      hasPin = hasPin,
      errorText = forgotPasswordError,
      onDismiss = {
        onClearForgotPasswordError()
        showForgotDialog = false
      },
      onClearError = onClearForgotPasswordError,
      onSubmit = { lName, fName, ctry, pCode, newPass, confPass ->
        onResetForgottenPassword(lName, fName, ctry, pCode, newPass, confPass) {
          showForgotDialog = false
        }
      },
    )
  }
}

@Composable
private fun PinKeypadSection(
  pin: String,
  pinVisible: Boolean,
  authError: String?,
  onTogglePinVisibility: () -> Unit,
  onPinChange: (String) -> Unit,
  onSubmitPin: (String) -> Unit,
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(text = "Code PIN (5 chiffres)", style = MaterialTheme.typography.titleMedium)
    IconButton(onClick = onTogglePinVisibility) {
      Icon(
        imageVector = if (pinVisible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
        contentDescription = "Afficher/Masquer le PIN",
      )
    }
  }

  // 5 PIN indicator boxes
  Row(
    horizontalArrangement = Arrangement.spacedBy(10.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    repeat(5) { index ->
      val filled = index < pin.length
      Surface(
        shape = RoundedCornerShape(12.dp),
        color =
          if (filled) MaterialTheme.colorScheme.primaryContainer
          else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
        border =
          BorderStroke(
            1.5.dp,
            if (filled) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.outline,
          ),
        modifier = Modifier.size(48.dp),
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
                modifier = Modifier.size(12.dp),
              ) {}
            }
          }
        }
      }
    }
  }

  if (authError != null) {
    Text(
      text = authError,
      color = MaterialTheme.colorScheme.error,
      style = MaterialTheme.typography.bodySmall,
      textAlign = TextAlign.Center,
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
              if (pin.length < 5) {
                val updated = pin + digit
                onPinChange(updated)
                if (updated.length == 5) {
                  onSubmitPin(updated)
                }
              }
            },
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
          if (pin.length < 5) {
            val updated = pin + "0"
            onPinChange(updated)
            if (updated.length == 5) {
              onSubmitPin(updated)
            }
          }
        },
        modifier = Modifier.weight(1f).height(54.dp).testTag("pin_key_0"),
        shape = RoundedCornerShape(14.dp),
      ) {
        Text(text = "0", style = MaterialTheme.typography.titleLarge)
      }
      Button(
        onClick = { onSubmitPin(pin) },
        enabled = pin.length == 5,
        modifier = Modifier.weight(1f).height(54.dp).testTag("pin_key_submit"),
        shape = RoundedCornerShape(14.dp),
      ) {
        Icon(imageVector = Icons.Filled.Check, contentDescription = "Valider")
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SignInRecognitionCardContent(
  savedUsers: List<UserProfileSummary>,
  selectedUserId: String?,
  signInWithPinMode: Boolean,
  password: String,
  pin: String,
  pinVisible: Boolean,
  hasPassword: Boolean,
  authError: String?,
  onSelectUser: (String?) -> Unit,
  onToggleAuthMode: (Boolean) -> Unit,
  onPasswordChange: (String) -> Unit,
  onTogglePinVisibility: () -> Unit,
  onPinChange: (String) -> Unit,
  onLoginWithPassword: () -> Unit,
  onLoginWithPin: (String) -> Unit,
  onOpenForgotPassword: () -> Unit,
  onStartCreateAccount: () -> Unit,
) {
  Column(
    modifier = Modifier.fillMaxWidth().padding(20.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Text(text = "Se connecter", style = MaterialTheme.typography.titleLarge)

    if (savedUsers.isNotEmpty()) {
      Text(
        text = "Comptes enregistrés (reconnaissance automatique par mot de passe ou PIN) :",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        FilterChip(
          selected = selectedUserId == null,
          onClick = { onSelectUser(null) },
          label = { Text("Auto") },
          modifier = Modifier.testTag("signin_user_auto_chip"),
        )
        savedUsers.forEach { user ->
          FilterChip(
            selected = selectedUserId == user.id,
            onClick = { onSelectUser(user.id) },
            label = {
              Text(
                if (user.country.isNotBlank()) "${user.fullName} (${user.country})"
                else user.fullName
              )
            },
            modifier = Modifier.testTag("signin_user_chip_${user.id}"),
          )
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        FilterChip(
          selected = !signInWithPinMode,
          onClick = { onToggleAuthMode(false) },
          label = { Text("Mot de passe") },
          modifier = Modifier.weight(1f).testTag("signin_mode_password"),
        )
        FilterChip(
          selected = signInWithPinMode,
          onClick = { onToggleAuthMode(true) },
          label = { Text("Code PIN (5 chiffres)") },
          modifier = Modifier.weight(1f).testTag("signin_mode_pin"),
        )
      }
    }

    if (signInWithPinMode) {
      Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        PinKeypadSection(
          pin = pin,
          pinVisible = pinVisible,
          authError = authError,
          onTogglePinVisibility = onTogglePinVisibility,
          onPinChange = onPinChange,
          onSubmitPin = onLoginWithPin,
        )
      }
    } else {
      PasswordField(
        value = password,
        onValueChange = onPasswordChange,
        label = "Mot de passe du compte (ou code admin)",
        fieldTestTag = "login_password_input",
        toggleTestTag = "login_password_toggle",
        isError = authError != null,
        errorText = authError,
        imeAction = ImeAction.Done,
        onDone = onLoginWithPassword,
      )
      Button(
        onClick = onLoginWithPassword,
        modifier =
          Modifier.fillMaxWidth()
            .height(50.dp)
            .minimumInteractiveComponentSize()
            .testTag("login_submit_button"),
        shape = RoundedCornerShape(14.dp),
      ) {
        Icon(
          imageVector = Icons.AutoMirrored.Filled.Login,
          contentDescription = null,
          modifier = Modifier.size(18.dp),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text("Se connecter", style = MaterialTheme.typography.labelLarge)
      }
    }

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      if (hasPassword) {
        TextButton(
          onClick = onOpenForgotPassword,
          modifier = Modifier.testTag("forgot_password_button"),
        ) {
          Text("Mot de passe oublié ?")
        }
      } else {
        Spacer(modifier = Modifier.width(1.dp))
      }

      TextButton(
        onClick = onStartCreateAccount,
        modifier = Modifier.testTag("create_new_account_btn"),
      ) {
        Text("Créer un compte")
      }
    }
  }
}

@Composable
private fun ForgotPasswordDialog(
  hasPin: Boolean,
  errorText: String?,
  onDismiss: () -> Unit,
  onClearError: () -> Unit,
  onSubmit:
    (
      lastName: String,
      firstName: String,
      country: String,
      pin: String,
      newPassword: String,
      confirmNewPassword: String,
    ) -> Unit,
) {
  var lastName by remember { mutableStateOf("") }
  var firstName by remember { mutableStateOf("") }
  var country by remember { mutableStateOf("") }
  var pin by remember { mutableStateOf("") }
  var newPassword by remember { mutableStateOf("") }
  var confirmPassword by remember { mutableStateOf("") }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Mot de passe oublié") },
    text = {
      Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Text(
          text =
            "Confirmez votre identité (Nom, Prénom, Pays${if (hasPin) " et Code PIN à 5 chiffres" else ""}) pour définir un nouveau mot de passe.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedTextField(
          value = lastName,
          onValueChange = {
            lastName = it
            if (errorText != null) onClearError()
          },
          label = { Text("Nom *") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("forgot_lastname_input"),
        )
        OutlinedTextField(
          value = firstName,
          onValueChange = {
            firstName = it
            if (errorText != null) onClearError()
          },
          label = { Text("Prénom *") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("forgot_firstname_input"),
        )
        OutlinedTextField(
          value = country,
          onValueChange = {
            country = it
            if (errorText != null) onClearError()
          },
          label = { Text("Pays *") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("forgot_country_input"),
        )
        if (hasPin) {
          OutlinedTextField(
            value = pin,
            onValueChange = { raw ->
              pin = raw.filter { it.isDigit() }.take(5)
              if (errorText != null) onClearError()
            },
            label = { Text("Code PIN (5 chiffres) *") },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
            modifier = Modifier.fillMaxWidth().testTag("forgot_pin_input"),
          )
        }
        PasswordField(
          value = newPassword,
          onValueChange = {
            newPassword = it
            if (errorText != null) onClearError()
          },
          label = "Nouveau mot de passe (min. 4 car.) *",
          fieldTestTag = "forgot_new_password_input",
          toggleTestTag = "forgot_new_password_toggle",
          imeAction = ImeAction.Next,
        )
        PasswordField(
          value = confirmPassword,
          onValueChange = {
            confirmPassword = it
            if (errorText != null) onClearError()
          },
          label = "Confirmer le nouveau mot de passe *",
          fieldTestTag = "forgot_confirm_password_input",
          toggleTestTag = "forgot_confirm_password_toggle",
          imeAction = ImeAction.Done,
        )
        if (errorText != null) {
          Text(
            text = errorText,
            color = MaterialTheme.colorScheme.error,
            style = MaterialTheme.typography.bodySmall,
          )
        }
      }
    },
    confirmButton = {
      Button(
        onClick = { onSubmit(lastName, firstName, country, pin, newPassword, confirmPassword) },
        modifier = Modifier.testTag("forgot_submit_button"),
      ) {
        Text("Réinitialiser")
      }
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text("Annuler") } },
  )
}
