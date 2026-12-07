package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.firebase.AuthRepository
import com.example.data.firebase.GoogleSignInOutcome
import com.example.model.UserProfile
import kotlinx.coroutines.launch

@Composable
fun FirebaseAuthScreen(
  authRepository: AuthRepository,
  onAuthSuccess: () -> Unit,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  var isSigningIn by rememberSaveable { mutableStateOf(false) }
  var errorMessage by rememberSaveable { mutableStateOf<String?>(null) }

  AuthBackdrop(
    icon = {
      Icon(
        imageVector = Icons.AutoMirrored.Filled.Login,
        contentDescription = "Prospect Manager",
        tint = MaterialTheme.colorScheme.onPrimary,
        modifier = Modifier.padding(16.dp).size(36.dp),
      )
    },
    subtitle = "Connexion sécurisée Firebase & synchronisation Cloud Firestore",
  ) {
    Card(
      modifier = Modifier.fillMaxWidth(),
      colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
      elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
    ) {
      Column(
        modifier = Modifier.fillMaxWidth().padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        Text(text = "Se connecter", style = MaterialTheme.typography.titleLarge)
        Text(
          text =
            "Connectez-vous avec votre compte Google via Firebase Authentication. Votre session reste active après fermeture de l'application et vos prospects, ventes et relances sont sauvegardés dans Cloud Firestore.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Surface(
          shape = RoundedCornerShape(12.dp),
          color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Icon(
              imageVector = Icons.Filled.CloudDone,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
            )
            Text(
              text = "Session persistante • Isolation multi-utilisateurs • Protection App Check",
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
          }
        }

        if (errorMessage != null) {
          Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.errorContainer,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text(
              text = errorMessage!!,
              color = MaterialTheme.colorScheme.onErrorContainer,
              style = MaterialTheme.typography.bodySmall,
              modifier = Modifier.padding(12.dp),
            )
          }
        }

        Button(
          onClick = {
            if (isSigningIn) return@Button
            isSigningIn = true
            errorMessage = null
            scope.launch {
              when (val outcome = authRepository.signInWithGoogle(context)) {
                is GoogleSignInOutcome.Success -> {
                  isSigningIn = false
                  onAuthSuccess()
                }
                is GoogleSignInOutcome.Cancelled -> {
                  isSigningIn = false
                }
                is GoogleSignInOutcome.Error -> {
                  isSigningIn = false
                  errorMessage = outcome.message
                }
              }
            }
          },
          enabled = !isSigningIn,
          modifier =
            Modifier.fillMaxWidth()
              .height(52.dp)
              .minimumInteractiveComponentSize()
              .testTag("google_sign_in_button"),
          shape = RoundedCornerShape(14.dp),
        ) {
          if (isSigningIn) {
            CircularProgressIndicator(
              modifier = Modifier.size(22.dp),
              color = MaterialTheme.colorScheme.onPrimary,
              strokeWidth = 2.dp,
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text("Connexion en cours...")
          } else {
            Icon(
              imageVector = Icons.AutoMirrored.Filled.Login,
              contentDescription = null,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text("Se connecter avec Google", style = MaterialTheme.typography.labelLarge)
          }
        }
      }
    }
  }
}

@Composable
fun CountryOnboardingScreen(
  defaultFirstName: String,
  defaultLastName: String,
  email: String,
  initialCountry: String,
  isSaving: Boolean,
  errorText: String?,
  onClearError: () -> Unit,
  onSubmit: (country: String, firstName: String, lastName: String) -> Unit,
  onSignOut: () -> Unit,
) {
  var country by rememberSaveable { mutableStateOf(initialCountry) }
  var firstName by rememberSaveable { mutableStateOf(defaultFirstName) }
  var lastName by rememberSaveable { mutableStateOf(defaultLastName) }

  AuthBackdrop(
    icon = {
      Icon(
        imageVector = Icons.Filled.Public,
        contentDescription = "Pays et profil",
        tint = MaterialTheme.colorScheme.onPrimary,
        modifier = Modifier.padding(16.dp).size(36.dp),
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
        Text(text = "Votre pays & identité", style = MaterialTheme.typography.titleLarge)
        if (email.isNotBlank()) {
          Text(
            text = "Compte Firebase : $email",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.primary,
          )
        }
        Text(
          text = "Indiquez votre pays d'activité et votre nom pour finaliser la création de votre profil Cloud Firestore.",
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
          onClick = { onSubmit(country, firstName, lastName) },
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
    subtitle = "Session connectée • Déverrouillez avec votre code PIN à 5 chiffres",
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
    subtitle = "Impossible de charger votre profil Cloud Firestore",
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
        text = "Verrouillage automatique actif après 5 minutes d'inactivité (si code PIN configuré).",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
      )
    }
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
