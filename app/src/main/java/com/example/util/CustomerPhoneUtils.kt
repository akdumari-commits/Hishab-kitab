package com.example.util

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import com.example.data.model.CustomerEntity

data class CallablePhoneOption(
    val labelKey: String,
    val rawNumber: String,
    val formattedNumber: String,
    val slotIndex: Int // 1..4
)

object CustomerPhoneUtils {
    /**
     * Collects all non-empty phone numbers stored for [customer] in order:
     * 1. Primary / 1st (`phone`)
     * 2. 2nd (`secondaryPhone`)
     * 3. 3rd (`alternativePhone`)
     * 4. 4th / Alternate (`whatsapp`)
     *
     * Blank entries are ignored, and exact duplicate numbers (matching normalized digits)
     * are collapsed while preserving the earliest slot's label.
     */
    fun getCallableNumbers(customer: CustomerEntity): List<CallablePhoneOption> {
        val candidates = listOf(
            Triple(1, "phone_label_primary", customer.phone),
            Triple(2, "phone_label_secondary", customer.secondaryPhone),
            Triple(3, "phone_label_third", customer.alternativePhone),
            Triple(4, "phone_label_fourth", customer.whatsapp)
        )

        val seenNormalized = mutableSetOf<String>()
        val result = mutableListOf<CallablePhoneOption>()

        for ((slot, labelKey, raw) in candidates) {
            val trimmed = raw.trim()
            if (trimmed.isEmpty()) continue
            val normalized = normalizeForDedup(trimmed)
            if (normalized.isEmpty()) continue
            if (seenNormalized.add(normalized)) {
                result.add(
                    CallablePhoneOption(
                        labelKey = labelKey,
                        rawNumber = cleanDialNumber(trimmed),
                        formattedNumber = formatPhoneNumber(trimmed),
                        slotIndex = slot
                    )
                )
            }
        }
        return result
    }

    fun cleanDialNumber(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return ""
        val hasLeadingPlus = trimmed.startsWith("+")
        val digits = trimmed.filter { it.isDigit() }
        return if (hasLeadingPlus) "+$digits" else digits
    }

    fun formatPhoneNumber(raw: String): String {
        val cleaned = cleanDialNumber(raw)
        if (cleaned.isEmpty()) return raw.trim()
        val digits = cleaned.filter { it.isDigit() }
        return when {
            cleaned.length == 10 && digits.length == 10 ->
                "${digits.substring(0, 5)} ${digits.substring(5)}"
            cleaned.startsWith("+91") && digits.length == 12 ->
                "+91 ${digits.substring(2, 7)} ${digits.substring(7)}"
            digits.length == 12 && digits.startsWith("91") ->
                "+91 ${digits.substring(2, 7)} ${digits.substring(7)}"
            else -> cleaned
        }
    }

    private fun normalizeForDedup(raw: String): String {
        val digits = raw.filter { it.isDigit() }
        return if (digits.length == 12 && digits.startsWith("91")) {
            digits.substring(2)
        } else {
            digits
        }
    }

    fun launchDialer(context: Context, phoneNumber: String): Boolean {
        val dialTarget = cleanDialNumber(phoneNumber)
        if (dialTarget.isEmpty()) return false
        return try {
            val dialIntent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$dialTarget"))
            context.startActivity(dialIntent)
            true
        } catch (_: ActivityNotFoundException) {
            false
        }
    }
}
