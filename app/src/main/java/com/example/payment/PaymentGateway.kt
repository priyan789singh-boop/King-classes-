package com.example.payment

import android.content.Context
import android.content.Intent
import android.net.Uri
import kotlinx.coroutines.delay
import java.security.MessageDigest
import java.util.Calendar
import java.util.UUID

enum class GatewayPaymentMethod {
    UPI, CARD
}

enum class UpiAppProvider(val label: String, val handleSuffix: String) {
    GPAY("GPay", "@okicici"),
    PHONEPE("PhonePe", "@ybl"),
    PAYTM("Paytm", "@paytm"),
    BHIM("BHIM", "@upi")
}

data class CardDraft(
    val numberDigits: String = "",
    val holderName: String = "",
    val expiryMmYy: String = "",
    val cvv: String = ""
)

sealed interface PaymentVerificationResult {
    data class Verified(
        val paymentId: String,
        val orderId: String,
        val signatureHash: String,
        val maskedInstrument: String,
        val method: GatewayPaymentMethod
    ) : PaymentVerificationResult

    data class Failed(val reason: String) : PaymentVerificationResult
}

object PaymentValidator {
    private val upiRegex = Regex("^[a-zA-Z0-9._\\-]{2,64}@[a-zA-Z]{2,32}$")

    fun isValidUpiId(vpa: String): Boolean = upiRegex.matches(vpa.trim())

    fun detectCardNetwork(digits: String): String = when {
        digits.startsWith("4") -> "VISA"
        digits.startsWith("5") || digits.startsWith("2") -> "MASTERCARD"
        digits.startsWith("6") || digits.startsWith("8") -> "RUPAY"
        digits.startsWith("3") -> "AMEX"
        else -> "CARD"
    }

    fun isValidLuhn(digits: String): Boolean {
        val clean = digits.filter { it.isDigit() }
        if (clean.length !in 13..19) return false
        var sum = 0
        var alternate = false
        for (i in clean.length - 1 downTo 0) {
            var n = clean[i] - '0'
            if (alternate) {
                n *= 2
                if (n > 9) n -= 9
            }
            sum += n
            alternate = !alternate
        }
        return sum % 10 == 0
    }

    fun isValidExpiry(mmYy: String): Boolean {
        val clean = mmYy.filter { it.isDigit() }
        if (clean.length != 4) return false
        val month = clean.substring(0, 2).toIntOrNull() ?: return false
        val yearTwoDigits = clean.substring(2, 4).toIntOrNull() ?: return false
        if (month !in 1..12) return false
        val cal = Calendar.getInstance()
        val currentYear = cal.get(Calendar.YEAR) % 100
        val currentMonth = cal.get(Calendar.MONTH) + 1
        return yearTwoDigits > currentYear || (yearTwoDigits == currentYear && month >= currentMonth)
    }

    fun isValidCvv(cvv: String): Boolean {
        val clean = cvv.filter { it.isDigit() }
        return clean.length in 3..4
    }
}

class KingPayGatewayClient {
    fun buildUpiDeepLink(
        courseTitle: String,
        amountInr: Int,
        orderRef: String
    ): Uri {
        return Uri.Builder()
            .scheme("upi")
            .authority("pay")
            .appendQueryParameter("pa", "kingclasses@icici")
            .appendQueryParameter("pn", "King Classes")
            .appendQueryParameter("tr", orderRef)
            .appendQueryParameter("tn", "Course: ${courseTitle.take(40)}")
            .appendQueryParameter("am", amountInr.toString())
            .appendQueryParameter("cu", "INR")
            .build()
    }

    fun tryLaunchUpiApp(context: Context, courseTitle: String, amountInr: Int): Boolean {
        val orderRef = "ORD${System.currentTimeMillis()}"
        val uri = buildUpiDeepLink(courseTitle, amountInr, orderRef)
        val intent = Intent(Intent.ACTION_VIEW, uri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            if (intent.resolveActivity(context.packageManager) != null) {
                context.startActivity(intent)
                true
            } else {
                false
            }
        } catch (_: Exception) {
            false
        }
    }

    suspend fun verifyUpiPayment(
        vpa: String,
        courseId: String,
        amountInr: Int
    ): PaymentVerificationResult {
        val trimmedVpa = vpa.trim()
        if (!PaymentValidator.isValidUpiId(trimmedVpa)) {
            return PaymentVerificationResult.Failed("Enter a valid UPI ID (e.g. name@okaxis)")
        }
        if (amountInr <= 0) {
            return PaymentVerificationResult.Failed("Invalid transaction amount")
        }
        delay(950L)
        val orderId = "order_${UUID.randomUUID().toString().take(10)}"
        val paymentId = "pay_${UUID.randomUUID().toString().take(12)}"
        val signature = sha256Hex("$orderId|$paymentId|$courseId|$amountInr")
        return PaymentVerificationResult.Verified(
            paymentId = paymentId,
            orderId = orderId,
            signatureHash = signature,
            maskedInstrument = trimmedVpa,
            method = GatewayPaymentMethod.UPI
        )
    }

    suspend fun verifyCardPayment(
        card: CardDraft,
        courseId: String,
        amountInr: Int
    ): PaymentVerificationResult {
        val digits = card.numberDigits.filter { it.isDigit() }
        if (!PaymentValidator.isValidLuhn(digits)) {
            return PaymentVerificationResult.Failed("Card number failed Luhn verification")
        }
        if (card.holderName.trim().length < 2) {
            return PaymentVerificationResult.Failed("Enter cardholder name")
        }
        if (!PaymentValidator.isValidExpiry(card.expiryMmYy)) {
            return PaymentVerificationResult.Failed("Enter a valid future expiry (MM/YY)")
        }
        if (!PaymentValidator.isValidCvv(card.cvv)) {
            return PaymentVerificationResult.Failed("Enter a valid 3 or 4 digit CVV")
        }
        delay(1050L)
        val network = PaymentValidator.detectCardNetwork(digits)
        val last4 = digits.takeLast(4)
        val orderId = "order_${UUID.randomUUID().toString().take(10)}"
        val paymentId = "pay_${UUID.randomUUID().toString().take(12)}"
        val signature = sha256Hex("$orderId|$paymentId|$courseId|$amountInr")
        // Security: raw PAN and CVV are never returned or stored; only masked network + last4
        return PaymentVerificationResult.Verified(
            paymentId = paymentId,
            orderId = orderId,
            signatureHash = signature,
            maskedInstrument = "$network •••• $last4",
            method = GatewayPaymentMethod.CARD
        )
    }

    private fun sha256Hex(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray())
        return digest.joinToString("") { "%02x".format(it) }.take(24)
    }
}
