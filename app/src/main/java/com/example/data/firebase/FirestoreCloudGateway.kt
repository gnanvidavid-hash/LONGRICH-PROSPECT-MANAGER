package com.example.data.firebase

import android.content.Context
import android.util.Log
import com.example.R
import com.example.model.ActivityLog
import com.example.model.AppSettings
import com.example.model.Client
import com.example.model.FollowUp
import com.example.model.Member
import com.example.model.MemberInteraction
import com.example.model.MembershipPack
import com.example.model.MessageTemplate
import com.example.model.Product
import com.example.model.Sale
import com.example.model.UserProfile
import com.example.model.UserRole
import com.example.model.Withdrawal
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

private const val TAG = "FirestoreCloudGateway"

data class CloudWorkspacePullResult(
  val settings: AppSettings?,
  val countries: List<String>?,
  val categories: List<String>?,
  val packs: List<MembershipPack>?,
  val templates: List<MessageTemplate>?,
  val members: List<Member>,
  val clients: List<Client>,
  val interactions: List<MemberInteraction>,
  val products: List<Product>,
  val sales: List<Sale>,
  val withdrawals: List<Withdrawal>,
  val followUps: List<FollowUp>,
  val activityLogs: List<ActivityLog>,
) {
  val hasAnyRemoteBusinessData: Boolean
    get() =
      settings != null ||
        !packs.isNullOrEmpty() ||
        !templates.isNullOrEmpty() ||
        members.isNotEmpty() ||
        clients.isNotEmpty() ||
        products.isNotEmpty() ||
        sales.isNotEmpty() ||
        followUps.isNotEmpty()
}

class FirestoreCloudGateway(
  private val db: FirebaseFirestore,
  private val auth: FirebaseAuth = Firebase.auth,
) {
  constructor(context: Context) : this(
    db =
      FirebaseFirestore.getInstance(
        context.applicationContext.getString(R.string.firestore_database_id)
      )
  )

  private fun requireUserId(): String =
    auth.currentUser?.uid
      ?: throw IllegalStateException("Veuillez vous connecter pour accéder à vos données.")

  private fun userDoc(uid: String) = db.collection("users").document(uid)

  fun observeUserProfile(uid: String): Flow<Result<UserProfile?>> = flow {
    if (uid.isBlank()) {
      emit(Result.success(null))
      return@flow
    }
    val path = "users/$uid"
    emitAll(
      userDoc(uid)
        .snapshots()
        .map { snapshot ->
          val verified = auth.currentUser?.isEmailVerified ?: false
          Result.success(UserProfileDoc.fromDocument(snapshot, verified))
        }
        .catch { error ->
          val firestoreError =
            generateSequence(error) { it.cause }
              .filterIsInstance<FirebaseFirestoreException>()
              .firstOrNull()
          if (firestoreError == null && error is CancellationException) throw error
          val ex = firestoreError ?: (error as? Exception) ?: Exception(error)
          if (auth.currentUser?.uid == uid) {
            handleFirestoreError(ex, OperationType.GET, path)
          }
          emit(Result.failure(ex))
        }
    )
  }

  companion object {
    const val PRIMARY_ADMIN_EMAIL = "gnanvidavid@gmail.com"
  }

  private fun isPrimaryAdminEmail(email: String?): Boolean =
    email?.trim().equals(PRIMARY_ADMIN_EMAIL, ignoreCase = true)

  suspend fun createUserProfile(
    country: String,
    firstName: String,
    lastName: String,
    businessSystem: String = "",
  ): Result<UserProfile> {
    var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
    return try {
      val user =
        auth.currentUser
          ?: return Result.failure(IllegalStateException("Aucune session active détectée."))
      runCatching { user.reload().await() }
      val uid = user.uid
      val ref = userDoc(uid)
      docPath = ref.path
      val displayName =
        listOf(firstName.trim(), lastName.trim())
          .filter { it.isNotEmpty() }
          .joinToString(" ")
          .ifBlank { user.displayName?.takeIf { it.isNotBlank() } ?: "Conseiller" }
      val cleanSystem = businessSystem.trim().take(80)
      val systemsList = listOfNotNull(cleanSystem.takeIf { it.isNotEmpty() })
      val verifiedPrimaryAdmin = isPrimaryAdminEmail(user.email) && user.isEmailVerified
      if (verifiedPrimaryAdmin) {
        runCatching { user.getIdToken(true).await() }
      }
      val assignedRole = if (verifiedPrimaryAdmin) "admin" else "user"
      val payload =
        UserProfileDoc.toCreateMap(
          uid = uid,
          displayName = displayName,
          firstName = firstName.ifBlank { displayName.substringBefore(' ') },
          lastName = lastName,
          email = user.email.orEmpty(),
          country = country,
          businessSystem = cleanSystem,
          businessSystems = systemsList,
          role = assignedRole,
        )
      ref.set(payload).await()
      val saved = ref.get().await()
      val profile =
        UserProfileDoc.fromDocument(saved, user.isEmailVerified)
          ?: UserProfile(
            uid = uid,
            displayName = displayName,
            firstName = firstName,
            lastName = lastName,
            email = user.email.orEmpty(),
            country = country.trim(),
            businessSystem = cleanSystem,
            businessSystems = systemsList,
            role = if (verifiedPrimaryAdmin) UserRole.ADMIN else UserRole.USER,
            active = true,
            isEmailVerified = user.isEmailVerified,
          )
      Result.success(profile)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, docPath)
      Result.failure(e)
    }
  }

  suspend fun syncPrimaryAdminRoleIfVerified(): Result<Boolean> {
    var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
    return try {
      val user = auth.currentUser ?: return Result.success(false)
      if (!isPrimaryAdminEmail(user.email)) return Result.success(false)
      runCatching { user.reload().await() }
      if (!user.isEmailVerified) return Result.success(false)
      runCatching { user.getIdToken(true).await() }
      val ref = userDoc(user.uid)
      docPath = ref.path
      val snap = ref.get().await()
      if (!snap.exists()) return Result.success(false)
      val currentRole = snap.getString("role").orEmpty()
      val active = snap.getBoolean("active") ?: true
      if (!active || currentRole.equals("admin", ignoreCase = true)) {
        return Result.success(false)
      }
      ref
        .update(
          mapOf(
            "role" to "admin",
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        )
        .await()
      Result.success(true)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, docPath)
      Result.failure(e)
    }
  }

  suspend fun updateOwnCountryAndIdentity(
    country: String,
    firstName: String,
    lastName: String,
    displayName: String,
    businessSystem: String? = null,
  ): Result<Unit> {
    var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
    return try {
      val user =
        auth.currentUser
          ?: return Result.failure(IllegalStateException("Aucun utilisateur connecté."))
      val ref = userDoc(user.uid)
      docPath = ref.path
      val updates =
        mutableMapOf<String, Any>(
          "country" to country.trim().take(80),
          "firstName" to firstName.trim().take(60),
          "lastName" to lastName.trim().take(60),
          "displayName" to displayName.trim().ifBlank { "Utilisateur" }.take(100),
          "email" to user.email.orEmpty().take(150),
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      if (businessSystem != null) {
        updates["businessSystem"] = businessSystem.trim().take(80)
      }
      ref.update(updates).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, docPath)
      Result.failure(e)
    }
  }

  suspend fun updateOwnBusinessSystems(
    activeBusinessSystem: String,
    businessSystems: List<String>,
  ): Result<Unit> {
    var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
    return try {
      val user =
        auth.currentUser
          ?: return Result.failure(IllegalStateException("Aucun utilisateur connecté."))
      val ref = userDoc(user.uid)
      docPath = ref.path
      val safeSystems =
        businessSystems.map { it.trim().take(80) }.filter { it.isNotEmpty() }.distinct().take(40)
      ref
        .update(
          mapOf(
            "businessSystem" to activeBusinessSystem.trim().take(80),
            "businessSystems" to safeSystems,
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        )
        .await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, docPath)
      Result.failure(e)
    }
  }

  fun observeAllUsersForAdmin(): Flow<Result<List<UserProfile>>> = flow {
    val callerUid = auth.currentUser?.uid
    if (callerUid.isNullOrBlank()) {
      emit(Result.success(emptyList()))
      return@flow
    }
    emitAll(
      db.collection("users")
        .orderBy("createdAt", Query.Direction.DESCENDING)
        .snapshots()
        .map { snapshot ->
          val list = snapshot.documents.mapNotNull { doc -> UserProfileDoc.fromDocument(doc) }
          Result.success(list)
        }
        .catch { error ->
          val firestoreError =
            generateSequence(error) { it.cause }
              .filterIsInstance<FirebaseFirestoreException>()
              .firstOrNull()
          if (firestoreError == null && error is CancellationException) throw error
          val ex = firestoreError ?: (error as? Exception) ?: Exception(error)
          if (auth.currentUser?.uid == callerUid) {
            handleFirestoreError(ex, OperationType.LIST, "users")
          }
          emit(Result.failure(ex))
        }
    )
  }

  suspend fun setUserAccountActive(targetUid: String, active: Boolean): Result<Unit> {
    val docPath = "users/$targetUid"
    return try {
      requireUserId()
      require(targetUid.isNotBlank())
      userDoc(targetUid)
        .update(
          mapOf(
            "active" to active,
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        )
        .await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, docPath)
      Result.failure(e)
    }
  }

  suspend fun pullWorkspaceSnapshot(uid: String): Result<CloudWorkspacePullResult> {
    return try {
      requireUserId()
      val userRef = userDoc(uid)
      val cfgDoc = userRef.collection("config").document("workspace").get().await()
      val cfgTriple = FirestoreMappers.docToWorkspaceConfig(cfgDoc)

      val packs =
        userRef.collection("packs").get().await().documents.mapNotNull { FirestoreMappers.docToPack(it) }
      val templates =
        userRef.collection("templates").get().await().documents.mapNotNull {
          FirestoreMappers.docToTemplate(it)
        }
      val members =
        userRef.collection("members").get().await().documents.mapNotNull {
          FirestoreMappers.docToMember(it)
        }
      val clients =
        userRef.collection("clients").get().await().documents.mapNotNull {
          FirestoreMappers.docToClient(it)
        }
      val interactions =
        userRef.collection("interactions").get().await().documents.mapNotNull {
          FirestoreMappers.docToInteraction(it)
        }
      val products =
        userRef.collection("products").get().await().documents.mapNotNull {
          FirestoreMappers.docToProduct(it)
        }
      val sales =
        userRef.collection("sales").get().await().documents.mapNotNull {
          FirestoreMappers.docToSale(it)
        }
      val withdrawals =
        userRef.collection("withdrawals").get().await().documents.mapNotNull {
          FirestoreMappers.docToWithdrawal(it)
        }
      val followUps =
        userRef.collection("followUps").get().await().documents.mapNotNull {
          FirestoreMappers.docToFollowUp(it)
        }
      val logs =
        userRef.collection("activityLogs").get().await().documents.mapNotNull {
          FirestoreMappers.docToActivityLog(it)
        }

      Result.success(
        CloudWorkspacePullResult(
          settings = cfgTriple?.first,
          countries = cfgTriple?.second?.takeIf { it.isNotEmpty() },
          categories = cfgTriple?.third?.takeIf { it.isNotEmpty() },
          packs = packs.takeIf { it.isNotEmpty() },
          templates = templates.takeIf { it.isNotEmpty() },
          members = members,
          clients = clients,
          interactions = interactions,
          products = products,
          sales = sales,
          withdrawals = withdrawals,
          followUps = followUps,
          activityLogs = logs,
        )
      )
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.LIST, "users/$uid")
      Result.failure(e)
    }
  }

  suspend fun saveWorkspaceConfig(
    settings: AppSettings,
    countries: List<String>,
    categories: List<String>,
  ): Result<Unit> {
    var path = "users/unauthenticated/config/workspace"
    return try {
      val uid = requireUserId()
      val ref = userDoc(uid).collection("config").document("workspace")
      path = ref.path
      val existing = ref.get().await()
      if (existing.exists()) {
        val updateMap =
          FirestoreMappers.workspaceConfigToMap(uid, settings, countries, categories, isCreate = false)
            .filterKeys { it != "userId" }
        ref.update(updateMap).await()
      } else {
        ref
          .set(FirestoreMappers.workspaceConfigToMap(uid, settings, countries, categories, isCreate = true))
          .await()
      }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, path)
      Result.failure(e)
    }
  }

  suspend fun syncPacks(packs: List<MembershipPack>): Result<Unit> {
    return try {
      val uid = requireUserId()
      val col = userDoc(uid).collection("packs")
      val remoteDocs = col.get().await().documents
      val keepIds = packs.map { sanitizeDocId(it.id, "pack") }.toSet()
      remoteDocs.filter { it.id !in keepIds }.forEach { it.reference.delete().await() }
      val remoteIdSet = remoteDocs.map { it.id }.toSet()
      packs.forEach { pack ->
        val docId = sanitizeDocId(pack.id, "pack")
        val ref = col.document(docId)
        if (docId in remoteIdSet) {
          val updateMap =
            FirestoreMappers.packToMap(uid, pack, isCreate = false).filterKeys { it != "userId" }
          ref.update(updateMap).await()
        } else {
          ref.set(FirestoreMappers.packToMap(uid, pack, isCreate = true)).await()
        }
      }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, "users/${auth.currentUser?.uid}/packs")
      Result.failure(e)
    }
  }

  suspend fun syncTemplates(templates: List<MessageTemplate>): Result<Unit> {
    return try {
      val uid = requireUserId()
      val col = userDoc(uid).collection("templates")
      val remoteDocs = col.get().await().documents
      val keepIds = templates.map { sanitizeDocId(it.id, "tpl") }.toSet()
      remoteDocs.filter { it.id !in keepIds }.forEach { it.reference.delete().await() }
      val remoteIdSet = remoteDocs.map { it.id }.toSet()
      templates.forEach { tpl ->
        val docId = sanitizeDocId(tpl.id, "tpl")
        val ref = col.document(docId)
        if (docId in remoteIdSet) {
          val updateMap =
            FirestoreMappers.templateToMap(uid, tpl, isCreate = false).filterKeys { it != "userId" }
          ref.update(updateMap).await()
        } else {
          ref.set(FirestoreMappers.templateToMap(uid, tpl, isCreate = true)).await()
        }
      }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, "users/${auth.currentUser?.uid}/templates")
      Result.failure(e)
    }
  }

  suspend fun upsertMember(member: Member): Result<Unit> =
    upsertLocalEntity(
      collectionName = "members",
      docId = "m_${member.id}",
      createPayload = { uid -> FirestoreMappers.memberToMap(uid, member, isCreate = true) },
      updatePayload = { uid ->
        FirestoreMappers.memberToMap(uid, member, isCreate = false)
          .filterKeys { it != "userId" && it != "localId" }
      },
    )

  suspend fun deleteMember(memberId: Long): Result<Unit> =
    deleteLocalEntity("members", "m_$memberId")

  suspend fun upsertClient(client: Client): Result<Unit> =
    upsertLocalEntity(
      collectionName = "clients",
      docId = "c_${client.id}",
      createPayload = { uid -> FirestoreMappers.clientToMap(uid, client, isCreate = true) },
      updatePayload = { uid ->
        FirestoreMappers.clientToMap(uid, client, isCreate = false)
          .filterKeys { it != "userId" && it != "localId" }
      },
    )

  suspend fun deleteClient(clientId: Long): Result<Unit> =
    deleteLocalEntity("clients", "c_$clientId")

  suspend fun upsertInteraction(item: MemberInteraction): Result<Unit> =
    upsertLocalEntity(
      collectionName = "interactions",
      docId = "i_${item.id}",
      createPayload = { uid -> FirestoreMappers.interactionToMap(uid, item, isCreate = true) },
      updatePayload = { uid ->
        FirestoreMappers.interactionToMap(uid, item, isCreate = false)
          .filterKeys { it != "userId" && it != "localId" }
      },
    )

  suspend fun deleteInteraction(interactionId: Long): Result<Unit> =
    deleteLocalEntity("interactions", "i_$interactionId")

  suspend fun upsertProduct(product: Product): Result<Unit> =
    upsertLocalEntity(
      collectionName = "products",
      docId = "pr_${product.id}",
      createPayload = { uid -> FirestoreMappers.productToMap(uid, product, isCreate = true) },
      updatePayload = { uid ->
        FirestoreMappers.productToMap(uid, product, isCreate = false)
          .filterKeys { it != "userId" && it != "localId" }
      },
    )

  suspend fun deleteProduct(productId: Long): Result<Unit> =
    deleteLocalEntity("products", "pr_$productId")

  suspend fun upsertSale(sale: Sale): Result<Unit> =
    upsertLocalEntity(
      collectionName = "sales",
      docId = "s_${sale.id}",
      createPayload = { uid -> FirestoreMappers.saleToMap(uid, sale, isCreate = true) },
      updatePayload = { uid ->
        FirestoreMappers.saleToMap(uid, sale, isCreate = false)
          .filterKeys { it != "userId" && it != "localId" }
      },
    )

  suspend fun deleteSale(saleId: Long): Result<Unit> =
    deleteLocalEntity("sales", "s_$saleId")

  suspend fun createWithdrawal(withdrawal: Withdrawal): Result<Unit> {
    var docPath = "users/unauthenticated/withdrawals/w_${withdrawal.id}"
    return try {
      val uid = requireUserId()
      val ref = userDoc(uid).collection("withdrawals").document("w_${withdrawal.id}")
      docPath = ref.path
      if (!ref.get().await().exists()) {
        ref.set(FirestoreMappers.withdrawalToMap(uid, withdrawal)).await()
      }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, docPath)
      Result.failure(e)
    }
  }

  suspend fun upsertFollowUp(followUp: FollowUp): Result<Unit> =
    upsertLocalEntity(
      collectionName = "followUps",
      docId = "f_${followUp.id}",
      createPayload = { uid -> FirestoreMappers.followUpToMap(uid, followUp, isCreate = true) },
      updatePayload = { uid ->
        FirestoreMappers.followUpToMap(uid, followUp, isCreate = false)
          .filterKeys { it != "userId" && it != "localId" }
      },
    )

  suspend fun deleteFollowUp(followUpId: Long): Result<Unit> =
    deleteLocalEntity("followUps", "f_$followUpId")

  suspend fun createActivityLog(log: ActivityLog): Result<Unit> {
    var docPath = "users/unauthenticated/activityLogs/a_${log.id}"
    return try {
      val uid = requireUserId()
      val ref = userDoc(uid).collection("activityLogs").document("a_${log.id}")
      docPath = ref.path
      if (!ref.get().await().exists()) {
        ref.set(FirestoreMappers.activityLogToMap(uid, log)).await()
      }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, docPath)
      Result.failure(e)
    }
  }

  suspend fun clearAllUserSubcollections(): Result<Unit> {
    return try {
      val uid = requireUserId()
      val userRef = userDoc(uid)
      val subcollections =
        listOf(
          "config",
          "packs",
          "templates",
          "members",
          "clients",
          "interactions",
          "products",
          "sales",
          "withdrawals",
          "followUps",
          "activityLogs",
        )
      for (colName in subcollections) {
        val docs = userRef.collection(colName).get().await().documents
        docs.forEach { it.reference.delete().await() }
      }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, "users/${auth.currentUser?.uid}")
      Result.failure(e)
    }
  }

  suspend fun pushFullWorkspace(
    settings: AppSettings,
    countries: List<String>,
    categories: List<String>,
    packs: List<MembershipPack>,
    templates: List<MessageTemplate>,
    members: List<Member>,
    clients: List<Client>,
    interactions: List<MemberInteraction>,
    products: List<Product>,
    sales: List<Sale>,
    withdrawals: List<Withdrawal>,
    followUps: List<FollowUp>,
    activityLogs: List<ActivityLog>,
  ): Result<Unit> {
    return try {
      requireUserId()
      saveWorkspaceConfig(settings, countries, categories).getOrThrow()
      syncPacks(packs).getOrThrow()
      syncTemplates(templates).getOrThrow()
      members.forEach { upsertMember(it).getOrThrow() }
      clients.forEach { upsertClient(it).getOrThrow() }
      interactions.forEach { upsertInteraction(it).getOrThrow() }
      products.forEach { upsertProduct(it).getOrThrow() }
      sales.forEach { upsertSale(it).getOrThrow() }
      withdrawals.forEach { createWithdrawal(it).getOrThrow() }
      followUps.forEach { upsertFollowUp(it).getOrThrow() }
      activityLogs.take(50).forEach { createActivityLog(it).getOrThrow() }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Log.w(TAG, "Full workspace push failed: ${e.message}")
      Result.failure(e)
    }
  }

  private suspend fun upsertLocalEntity(
    collectionName: String,
    docId: String,
    createPayload: (String) -> Map<String, Any>,
    updatePayload: (String) -> Map<String, Any>,
  ): Result<Unit> {
    var docPath = "users/unauthenticated/$collectionName/$docId"
    return try {
      val uid = requireUserId()
      val ref = userDoc(uid).collection(collectionName).document(docId)
      docPath = ref.path
      val snap = ref.get().await()
      if (snap.exists()) {
        ref.update(updatePayload(uid)).await()
      } else {
        ref.set(createPayload(uid)).await()
      }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, docPath)
      Result.failure(e)
    }
  }

  private suspend fun deleteLocalEntity(collectionName: String, docId: String): Result<Unit> {
    var docPath = "users/unauthenticated/$collectionName/$docId"
    return try {
      val uid = requireUserId()
      val ref = userDoc(uid).collection(collectionName).document(docId)
      docPath = ref.path
      ref.delete().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, docPath)
      Result.failure(e)
    }
  }

  private fun sanitizeDocId(raw: String, prefix: String): String {
    val cleaned = raw.trim().replace(Regex("[^a-zA-Z0-9_-]"), "_")
    return if (cleaned.isNotEmpty()) cleaned.take(120) else "${prefix}_item"
  }
}
