package com.example.data.ai

import android.content.Context
import android.util.Log
import com.example.data.firebase.toFrenchFirebaseMessage
import com.example.model.AiTaskType
import com.example.model.InterestType
import com.example.model.Member
import com.example.model.MembershipPack
import com.example.model.Product
import com.example.ui.MainUiState
import com.example.util.BusinessCalculations
import com.example.util.Formatters
import com.example.util.configureAppCheck
import com.example.util.isAppCheckOrIntegrityError
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeout

private const val TAG = "FirebaseAiRepository"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES =
  listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
  )

data class AiRequest(
  val taskType: AiTaskType,
  val interestType: InterestType,
  val targetMember: Member? = null,
  val targetProduct: Product? = null,
  val targetPack: MembershipPack? = null,
  val customPrompt: String = "",
)

sealed interface AiAssistantUiState {
  data object Idle : AiAssistantUiState
  data object Loading : AiAssistantUiState
  data class Streaming(val text: String, val taskType: AiTaskType) : AiAssistantUiState
  data class Success(val text: String, val taskType: AiTaskType) : AiAssistantUiState
  data class Error(val message: String) : AiAssistantUiState
}

interface AiRepository {
  fun generateStream(request: AiRequest, state: MainUiState): Flow<AiAssistantUiState>
}

object AiPromptBuilder {
  val SYSTEM_INSTRUCTION_TEXT: String =
    """
    Tu es PROSPECT MANAGER AI, l'assistant commercial intelligent intégré à l'application Prospect Manager (en français).
    RÈGLES ABSOLUES ET NON NÉGOCIABLES :
    1. Tu dois TOUJOURS adapter ton discours selon l'intérêt du prospect :
       - "Produits" : prospect intéressé uniquement par l'achat/utilisation des produits.
       - "Opportunité commerciale" : prospect intéressé par le partenariat/activité réseau et les packs d'adhésion.
       - "Produits & Opportunité" : prospect ouvert aux deux aspects.
    2. NE JAMAIS inventer de prix, de caractéristiques produit, d'allégations médicales, de témoignages clients, ni de promesses de revenus ou de gains garantis.
    3. Appuie-toi STRICTEMENT sur les données validées par l'administrateur et les statistiques réelles fournies dans le message utilisateur. Si le catalogue ou un tarif manque, indique-le clairement sans rien inventer.
    4. Produis un contenu directement exploitable (prêt à être copié ou envoyé sur WhatsApp / Facebook / TikTok), poli, structuré et éthique.
    """.trimIndent()

  fun buildPrompt(request: AiRequest, state: MainUiState): String {
    val settings = state.settings
    val currency = settings.currencySymbol
    val interest = request.targetMember?.interestType ?: request.interestType

    val catalogText =
      if (state.products.isEmpty()) {
        "Aucun produit enregistré dans le catalogue validé."
      } else {
        state.products.joinToString("\n") { p ->
          "- ${p.name} | Catégorie : ${p.category} | Prix vente validé : ${Formatters.formatCurrency(p.sellingPrice, currency)}"
        }
      }

    val packsText =
      if (state.packs.isEmpty()) {
        "Aucun pack d'adhésion configuré."
      } else {
        state.packs.joinToString("\n") { pk ->
          "- Pack ${pk.name} : ${Formatters.formatCurrency(pk.amount, currency)}"
        }
      }

    val targetMemberText =
      request.targetMember?.let { m ->
        val sysLabel = m.businessSystem.ifBlank { settings.activeBusinessSystem.ifBlank { "Général" } }
        "Prospect ciblé : ${m.name} | Statut : ${m.status.label} | Intérêt : ${m.interestType.label} | Système : $sysLabel | Pays : ${m.country} | Offre/Pack : ${m.packLevel} | Notes : ${m.notes.ifBlank { "aucune" }}"
      } ?: "Aucun prospect spécifique sélectionné (profil générique à personnaliser)."

    val targetProductText =
      request.targetProduct?.let { p ->
        "Produit mis en avant (validé) : ${p.name} (${p.category}) au prix validé de ${Formatters.formatCurrency(p.sellingPrice, currency)}."
      } ?: "Aucun produit spécifique imposé."

    val targetPackText =
      request.targetPack?.let { pk ->
        "Pack mis en avant (validé) : Pack ${pk.name} à ${Formatters.formatCurrency(pk.amount, currency)}."
      } ?: "Aucun pack spécifique imposé."

    val dailyReport =
      BusinessCalculations.computeDailyReport(
        members = state.members,
        clients = state.clients,
        sales = state.sales,
        followUps = state.followUps,
      )
    val monthlyReport =
      BusinessCalculations.computeMonthlyReport(
        members = state.members,
        clients = state.clients,
        sales = state.sales,
        followUps = state.followUps,
      )
    val kpis = state.dashboardKpis

    val statsText =
      """
      Statistiques réelles en cours :
      - Contacts réseau : ${state.members.size} (dont ${kpis.activeMembersCount} actifs, ${kpis.inactiveProspectsCount} prospects inactifs >= 7 jours)
      - Fiches clients créées : ${state.clients.size}
      - Aujourd'hui : ${dailyReport.ordersCreatedCount} commande(s), ${dailyReport.followUpsDoneCount} relance(s) effectuée(s)
      - Ce mois : ${monthlyReport.ordersCreatedCount} commande(s) créées, ${monthlyReport.ordersConfirmedCount} confirmées, ${monthlyReport.ordersDeliveredCount} livrées
      - CA confirmé du mois : ${Formatters.formatCurrency(monthlyReport.confirmedRevenue, currency)} (objectif : ${Formatters.formatCurrency(settings.monthlySalesGoal, currency)})
      - Relances à traiter : ${kpis.dueTodayOrOverdueCount}
      - Produits vs Opportunité (ce mois) : ${monthlyReport.productInterestCount} intéressés Produits, ${monthlyReport.opportunityInterestCount} intéressés Opportunité
      """.trimIndent()

    val taskDirective =
      when (request.taskType) {
        AiTaskType.WHATSAPP_MESSAGE ->
          "Tâche : Rédige un message professionnel et chaleureux prêt à être envoyé sur WhatsApp."
        AiTaskType.SOCIAL_POST ->
          "Tâche : Rédige deux propositions prêtes à publier : 1) Un post Facebook engageant, 2) Une accroche + légende TikTok."
        AiTaskType.COMMERCIAL_PITCH ->
          "Tâche : Prépare une présentation commerciale structurée (accroche, besoins, offre validée, appel à l'action)."
        AiTaskType.OBJECTION_HANDLER ->
          "Tâche : Rédige une réponse empathique, factuelle et rassurante à l'objection du prospect sans promesse irréaliste."
        AiTaskType.WELCOME_MESSAGE ->
          "Tâche : Rédige un message de bienvenue chaleureux adapté au nouveau client ou partenaire."
        AiTaskType.FOLLOW_UP_MESSAGE ->
          "Tâche : Rédige un message de relance personnalisé, courtois et orienté prochaine étape."
        AiTaskType.CONVERSION_PLAN ->
          "Tâche : Propose un plan de suivi étape par étape (J+0, J+2, J+7...) pour transformer ce prospect intéressé en client ou partenaire."
        AiTaskType.PROSPECTION_STRATEGY ->
          "Tâche : Propose une stratégie de prospection concrète adaptée aux chiffres actuels et à la distinction Produits vs Opportunité."
        AiTaskType.VIDEO_SCRIPT ->
          "Tâche : Génère un script vidéo commercial court (30-45 secondes : Hook, Corps factuel, Appel à l'action) pour TikTok/Reels/Statut WhatsApp."
        AiTaskType.PERFORMANCE_ANALYSIS ->
          "Tâche : Analyse les performances réelles de prospection, vente, livraison et relances ci-dessous, puis donne 3 actions prioritaires concrètes."
      }

    val customNote =
      if (request.customPrompt.isNotBlank()) {
        "Précision / objection saisie par l'utilisateur : ${request.customPrompt.trim()}"
      } else {
        "Aucune précision supplémentaire saisie."
      }

    val activeSystemText =
      request.targetMember?.businessSystem?.takeIf { it.isNotBlank() }
        ?: settings.activeBusinessSystem.takeIf { it.isNotBlank() }
        ?: settings.businessSystems.firstOrNull()
        ?: "Activité commerciale multi-secteurs"

    return """
      $taskDirective

      Profil d'intérêt à cibler impérativement : ${interest.label}
      Entreprise / Système commercial : $activeSystemText
      Nom du conseiller / partenaire : ${settings.displayName}
      $targetMemberText
      $targetProductText
      $targetPackText
      $customNote

      --- DONNÉES VALIDÉES PAR L'ADMINISTRATEUR ---
      Catalogue produits validé :
      $catalogText

      Packs d'adhésion officiels configurés :
      $packsText

      --- PERFORMANCES RÉELLES ---
      $statsText
    """.trimIndent()
  }
}

class FirebaseAiRepository(private val context: Context) : AiRepository {
  private fun ensureFirebaseReady(): Boolean {
    if (FirebaseApp.getApps(context).isEmpty()) {
      FirebaseApp.initializeApp(context)
    }
    if (FirebaseApp.getApps(context).isNotEmpty()) {
      configureAppCheck(context, null)
    }
    return FirebaseApp.getApps(context).isNotEmpty()
  }

  private fun createModel(modelName: String, level: ThinkingLevel): GenerativeModel {
    if (!ensureFirebaseReady()) {
      throw IllegalStateException(
        "Service d'assistance temporairement indisponible. Veuillez réessayer plus tard."
      )
    }
    return Firebase.ai.generativeModel(
      modelName = modelName,
      generationConfig =
        generationConfig {
          thinkingConfig = thinkingConfig { thinkingLevel = level }
        },
      systemInstruction = content { text(AiPromptBuilder.SYSTEM_INSTRUCTION_TEXT) },
    )
  }

  private val primaryModel: GenerativeModel by lazy {
    // gemini-4-hydrogen requires ThinkingLevel.LOW or higher (MINIMAL throws HTTP 400).
    createModel(modelName = "gemini-4-hydrogen", level = ThinkingLevel.LOW)
  }

  private val fallbackModel: GenerativeModel by lazy {
    createModel(modelName = "gemini-3.5-flash-lite", level = ThinkingLevel.MINIMAL)
  }

  private fun isTransientAiFailure(e: Exception): Boolean {
    if (e is RequestTimeoutException || e is QuotaExceededException) {
      return true
    }
    if (e is ServerException) {
      val message = e.message.orEmpty().lowercase()
      if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
        return false
      }
      return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
        TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
    }
    return false
  }

  private suspend fun <T> runWithFallback(block: suspend (GenerativeModel) -> T): T {
    try {
      return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
    } catch (e: TimeoutCancellationException) {
      currentCoroutineContext().ensureActive()
      Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      if (!isTransientAiFailure(e)) {
        throw e
      }
      Log.w(TAG, "Primary model hit transient error; falling back", e)
    }
    return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
  }

  override fun generateStream(request: AiRequest, state: MainUiState): Flow<AiAssistantUiState> =
    flow {
      emit(AiAssistantUiState.Loading)
      val prompt = AiPromptBuilder.buildPrompt(request, state)
      try {
        var finalText = ""
        runWithFallback { model ->
          val accumulated = StringBuilder()
          model.generateContentStream(prompt).collect { chunk ->
            val delta = chunk.text
            if (!delta.isNullOrEmpty()) {
              accumulated.append(delta)
              emit(AiAssistantUiState.Streaming(accumulated.toString(), request.taskType))
            }
          }
          finalText = accumulated.toString()
        }
        if (finalText.isNotBlank()) {
          emit(AiAssistantUiState.Success(finalText, request.taskType))
        } else {
          emit(AiAssistantUiState.Error("L'assistant IA a renvoyé une réponse vide."))
        }
      } catch (e: TimeoutCancellationException) {
        Log.e(TAG, "AI streaming timed out after fallback attempt", e)
        emit(
          AiAssistantUiState.Error(
            "Délai d'attente dépassé. Vérifiez votre connexion Internet puis réessayez."
          )
        )
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        Log.e(TAG, "Firebase AI generation failed", e)
        val rawMsg = e.localizedMessage.orEmpty()
        val displayMsg =
          when {
            rawMsg.contains("Default FirebaseApp is not initialized", ignoreCase = true) ||
              rawMsg.contains("indisponible", ignoreCase = true) ->
              "Service d'assistance temporairement indisponible. Veuillez réessayer plus tard."
            isAppCheckOrIntegrityError(e) || rawMsg.contains("403") ->
              toFrenchFirebaseMessage(e)
            else ->
              "Impossible de générer la réponse pour le moment. Vérifiez votre connexion Internet et réessayez."
          }
        emit(AiAssistantUiState.Error(displayMsg))
      }
    }
}
