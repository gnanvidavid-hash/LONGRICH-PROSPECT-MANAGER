package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Spa
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.ui.components.PasswordField

@Composable
fun LoginScreen(
  hasPassword: Boolean,
  authError: String?,
  onCreatePassword: (password: String, confirm: String) -> Unit,
  onLogin: (password: String) -> Unit,
  onClearError: () -> Unit,
) {
  var password by rememberSaveable { mutableStateOf("") }
  var confirmPassword by rememberSaveable { mutableStateOf("") }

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
      verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
      Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.primary,
        shadowElevation = 6.dp,
      ) {
        Icon(
          imageVector = if (hasPassword) Icons.Filled.Lock else Icons.Filled.Spa,
          contentDescription = "Longrich Pro",
          tint = MaterialTheme.colorScheme.onPrimary,
          modifier = Modifier.padding(18.dp).size(40.dp),
        )
      }

      Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
          text = "Longrich Pro",
          style = MaterialTheme.typography.displaySmall,
          color = MaterialTheme.colorScheme.primary,
          textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
          text =
            if (hasPassword) "Espace privé du propriétaire — hors ligne"
            else "Première ouverture : créez votre mot de passe privé",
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
        Column(
          modifier = Modifier.fillMaxWidth().padding(20.dp),
          verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
          Text(
            text = if (hasPassword) "Connexion" else "Créer votre mot de passe",
            style = MaterialTheme.typography.titleLarge,
          )

          PasswordField(
            value = password,
            onValueChange = {
              password = it
              if (authError != null) onClearError()
            },
            label = if (hasPassword) "Mot de passe" else "Nouveau mot de passe (min. 4 car.)",
            fieldTestTag = "login_password_input",
            toggleTestTag = "login_password_toggle",
            isError = authError != null,
            errorText = if (hasPassword) authError else null,
            imeAction = if (hasPassword) ImeAction.Done else ImeAction.Next,
            onDone = {
              if (hasPassword) onLogin(password)
            },
          )

          if (!hasPassword) {
            PasswordField(
              value = confirmPassword,
              onValueChange = {
                confirmPassword = it
                if (authError != null) onClearError()
              },
              label = "Confirmer le mot de passe",
              fieldTestTag = "login_confirm_password_input",
              toggleTestTag = "login_confirm_password_toggle",
              isError = authError != null,
              errorText = authError,
              imeAction = ImeAction.Done,
              onDone = { onCreatePassword(password, confirmPassword) },
            )
          }

          Button(
            onClick = {
              if (hasPassword) onLogin(password)
              else onCreatePassword(password, confirmPassword)
            },
            modifier =
              Modifier.fillMaxWidth()
                .height(52.dp)
                .minimumInteractiveComponentSize()
                .testTag("login_submit_button"),
            shape = RoundedCornerShape(14.dp),
          ) {
            Text(
              text = if (hasPassword) "Déverrouiller" else "Enregistrer et commencer",
              style = MaterialTheme.typography.labelLarge,
            )
          }

          Text(
            text =
              "Toutes vos données restent stockées localement sur votre téléphone. Pensez à faire des sauvegardes JSON depuis l'espace administratif.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    }
  }
}
