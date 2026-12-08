package com.example.util

import android.net.Uri
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object Formatters {
  private val frenchLocale = Locale.FRENCH

  private val amountSymbols =
    DecimalFormatSymbols(frenchLocale).apply {
      groupingSeparator = ' '
      decimalSeparator = ','
    }

  private val intFormat = DecimalFormat("#,##0", amountSymbols)
  private val dateFormat = SimpleDateFormat("dd/MM/yyyy", frenchLocale)
  private val dateTimeFormat = SimpleDateFormat("dd/MM/yyyy HH:mm", frenchLocale)

  fun formatCurrency(amount: Long, symbol: String = "F"): String {
    val formatted = intFormat.format(amount).replace('\u00A0', ' ').replace('\u202F', ' ')
    val suffix = symbol.trim().ifEmpty { "F" }
    return "$formatted $suffix"
  }

  fun formatDate(millis: Long): String = dateFormat.format(Date(millis))

  fun formatDateTime(millis: Long): String = dateTimeFormat.format(Date(millis))

  fun startOfDayMillis(timeMillis: Long = System.currentTimeMillis()): Long {
    val cal = Calendar.getInstance()
    cal.timeInMillis = timeMillis
    cal.set(Calendar.HOUR_OF_DAY, 0)
    cal.set(Calendar.MINUTE, 0)
    cal.set(Calendar.SECOND, 0)
    cal.set(Calendar.MILLISECOND, 0)
    return cal.timeInMillis
  }

  fun endOfDayMillis(timeMillis: Long = System.currentTimeMillis()): Long {
    val cal = Calendar.getInstance()
    cal.timeInMillis = timeMillis
    cal.set(Calendar.HOUR_OF_DAY, 23)
    cal.set(Calendar.MINUTE, 59)
    cal.set(Calendar.SECOND, 59)
    cal.set(Calendar.MILLISECOND, 999)
    return cal.timeInMillis
  }

  fun startOfMonthMillis(timeMillis: Long = System.currentTimeMillis()): Long {
    val cal = Calendar.getInstance()
    cal.timeInMillis = timeMillis
    cal.set(Calendar.DAY_OF_MONTH, 1)
    cal.set(Calendar.HOUR_OF_DAY, 0)
    cal.set(Calendar.MINUTE, 0)
    cal.set(Calendar.SECOND, 0)
    cal.set(Calendar.MILLISECOND, 0)
    return cal.timeInMillis
  }

  fun endOfMonthMillis(timeMillis: Long = System.currentTimeMillis()): Long {
    val cal = Calendar.getInstance()
    cal.timeInMillis = timeMillis
    cal.set(Calendar.DAY_OF_MONTH, cal.getActualMaximum(Calendar.DAY_OF_MONTH))
    cal.set(Calendar.HOUR_OF_DAY, 23)
    cal.set(Calendar.MINUTE, 59)
    cal.set(Calendar.SECOND, 59)
    cal.set(Calendar.MILLISECOND, 999)
    return cal.timeInMillis
  }

  fun cleanPhoneDigits(phone: String): String = phone.filter { it.isDigit() }

  fun buildWhatsAppUrl(phone: String, message: String): String {
    val digits = cleanPhoneDigits(phone)
    val encoded = Uri.encode(message)
    return if (digits.isNotEmpty()) {
      "https://wa.me/$digits?text=$encoded"
    } else {
      "https://wa.me/?text=$encoded"
    }
  }

  fun resolveMessageTemplate(
    template: String,
    clientName: String,
    productName: String,
    formattedAmount: String,
  ): String {
    return template
      .replace("{nom}", clientName.ifBlank { "Client" })
      .replace("{produit}", productName.ifBlank { "vos produits & services" })
      .replace("{montant}", formattedAmount.ifBlank { "le montant convenu" })
  }
}
