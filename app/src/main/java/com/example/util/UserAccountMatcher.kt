package com.example.util

import com.example.model.UserAccount

sealed interface PinMatchResult {
  data class Matched(val user: UserAccount) : PinMatchResult
  data class Ambiguous(val candidates: List<UserAccount>) : PinMatchResult
  data object NotFound : PinMatchResult
}

object UserAccountMatcher {

  fun recognizeByPassword(
    users: List<UserAccount>,
    password: String,
    preferredUserId: String? = null,
  ): UserAccount? {
    if (password.isBlank() || users.isEmpty()) return null
    val ordered = prioritizeUser(users, preferredUserId)
    return ordered.firstOrNull { user ->
      PasswordHasher.verifyPassword(
        password = password,
        saltBase64 = user.passwordSalt,
        expectedHashBase64 = user.passwordHash,
      )
    }
  }

  fun recognizeByPin(
    users: List<UserAccount>,
    pin: String,
    preferredUserId: String? = null,
    restrictToPreferred: Boolean = false,
  ): PinMatchResult {
    if (pin.length != 5 || !pin.all { it.isDigit() } || users.isEmpty()) {
      return PinMatchResult.NotFound
    }

    if (restrictToPreferred && preferredUserId != null) {
      val preferred = users.firstOrNull { it.id == preferredUserId } ?: return PinMatchResult.NotFound
      val ok =
        PasswordHasher.verifyPassword(
          password = pin,
          saltBase64 = preferred.pinSalt,
          expectedHashBase64 = preferred.pinHash,
        )
      return if (ok) PinMatchResult.Matched(preferred) else PinMatchResult.NotFound
    }

    if (preferredUserId != null) {
      val preferred = users.firstOrNull { it.id == preferredUserId }
      if (preferred != null &&
        PasswordHasher.verifyPassword(
          password = pin,
          saltBase64 = preferred.pinSalt,
          expectedHashBase64 = preferred.pinHash,
        )
      ) {
        return PinMatchResult.Matched(preferred)
      }
    }

    val matches =
      users.filter { user ->
        PasswordHasher.verifyPassword(
          password = pin,
          saltBase64 = user.pinSalt,
          expectedHashBase64 = user.pinHash,
        )
      }
    return when {
      matches.isEmpty() -> PinMatchResult.NotFound
      matches.size == 1 -> PinMatchResult.Matched(matches.first())
      else -> PinMatchResult.Ambiguous(matches)
    }
  }

  fun findForIdentityReset(
    users: List<UserAccount>,
    lastName: String,
    firstName: String,
    country: String,
  ): UserAccount? {
    val cleanLast = lastName.trim()
    val cleanFirst = firstName.trim()
    val cleanCountry = country.trim()
    return users.firstOrNull { user ->
      val lastOk = user.lastName.isBlank() || user.lastName.equals(cleanLast, ignoreCase = true)
      val firstOk = user.firstName.isBlank() || user.firstName.equals(cleanFirst, ignoreCase = true)
      val countryOk = user.country.isBlank() || user.country.equals(cleanCountry, ignoreCase = true)
      lastOk && firstOk && countryOk
    }
  }

  private fun prioritizeUser(users: List<UserAccount>, preferredUserId: String?): List<UserAccount> {
    if (preferredUserId == null) return users
    val preferred = users.firstOrNull { it.id == preferredUserId } ?: return users
    return listOf(preferred) + users.filterNot { it.id == preferredUserId }
  }
}
