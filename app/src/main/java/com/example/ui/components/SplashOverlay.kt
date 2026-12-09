package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.NavyBrand
import com.example.ui.theme.NavySplashDeep
import com.example.ui.theme.RoyalAccent
import com.example.ui.theme.SkyAccent

@Composable
fun SplashScreenContent(
  modifier: Modifier = Modifier,
) {
  var started by remember { mutableStateOf(false) }
  LaunchedEffect(Unit) { started = true }

  val logoScale by
    animateFloatAsState(
      targetValue = if (started) 1f else 0.78f,
      animationSpec = tween(durationMillis = 520, easing = FastOutSlowInEasing),
      label = "splash_logo_scale",
    )
  val logoAlpha by
    animateFloatAsState(
      targetValue = if (started) 1f else 0f,
      animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing),
      label = "splash_logo_alpha",
    )
  val textAlpha by
    animateFloatAsState(
      targetValue = if (started) 1f else 0f,
      animationSpec = tween(durationMillis = 560, delayMillis = 120, easing = FastOutSlowInEasing),
      label = "splash_text_alpha",
    )

  val infiniteTransition = rememberInfiniteTransition(label = "splash_glow")
  val glowPulse by
    infiniteTransition.animateFloat(
      initialValue = 0.78f,
      targetValue = 1.12f,
      animationSpec =
        infiniteRepeatable(
          animation = tween(durationMillis = 1500, easing = FastOutSlowInEasing),
          repeatMode = RepeatMode.Reverse,
        ),
      label = "splash_glow_pulse",
    )

  Box(
    modifier =
      modifier
        .fillMaxSize()
        .background(
          Brush.verticalGradient(
            colors = listOf(NavySplashDeep, NavyBrand, Color(0xFF10346B))
          )
        )
        .safeDrawingPadding()
        .testTag("splash_screen_overlay"),
    contentAlignment = Alignment.Center,
  ) {
    // Subtle luminous blue aura behind the brand emblem
    Canvas(modifier = Modifier.fillMaxSize()) {
      val center = Offset(size.width / 2f, size.height * 0.44f)
      val baseRadius = (size.minDimension * 0.42f) * glowPulse
      drawCircle(
        brush =
          Brush.radialGradient(
            colors =
              listOf(
                SkyAccent.copy(alpha = 0.24f),
                RoyalAccent.copy(alpha = 0.14f),
                Color.Transparent,
              ),
            center = center,
            radius = baseRadius,
          ),
        radius = baseRadius,
        center = center,
      )
    }

    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.Center,
      modifier = Modifier.padding(horizontal = 32.dp),
    ) {
      Surface(
        shape = RoundedCornerShape(30.dp),
        color = NavyBrand,
        border = BorderStroke(1.5.dp, SkyAccent.copy(alpha = 0.42f)),
        shadowElevation = 14.dp,
        modifier =
          Modifier.size(116.dp)
            .scale(logoScale)
            .alpha(logoAlpha)
            .testTag("splash_logo_container"),
      ) {
        Image(
          painter = painterResource(id = R.drawable.img_prospect_manager_logo),
          contentDescription = "Logo Prospect Manager",
          contentScale = ContentScale.Crop,
          modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(30.dp)),
        )
      }

      Spacer(modifier = Modifier.height(26.dp))

      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.alpha(textAlpha),
      ) {
        Text(
          text = "PROSPECT MANAGER",
          style = MaterialTheme.typography.headlineMedium.copy(letterSpacing = 1.6.sp),
          fontWeight = FontWeight.Bold,
          color = Color.White,
          textAlign = TextAlign.Center,
          modifier = Modifier.testTag("splash_brand_title"),
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
          text = "Gestion commerciale multi-secteurs",
          style = MaterialTheme.typography.bodyMedium,
          color = Color(0xFFBAE6FD),
          textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(28.dp))
        LinearProgressIndicator(
          modifier =
            Modifier.width(120.dp)
              .height(3.5.dp)
              .clip(RoundedCornerShape(999.dp)),
          color = SkyAccent,
          trackColor = Color.White.copy(alpha = 0.16f),
        )
      }
    }
  }
}
