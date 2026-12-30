package com.goalpulse.app.core.util

enum class PasswordStrength(val label: String, val score: Float) {
    WEAK("Weak", 0.33f),
    FAIR("Fair", 0.66f),
    STRONG("Strong", 1.0f)
}

object AuthValidation {
    private val emailRegex = Regex("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")
    private val fourDigitRegex = Regex("^\\d{4}$")

    fun isValidEmail(email: String): Boolean =
        emailRegex.matches(email.trim())

    fun isValidFourDigitOtp(code: String): Boolean =
        fourDigitRegex.matches(code.trim())

    fun passwordStrength(password: String): PasswordStrength {
        if (password.length < 6) return PasswordStrength.WEAK
        var points = 0
        if (password.length >= 8) points += 1
        if (password.any { it.isUpperCase() } && password.any { it.isLowerCase() }) points += 1
        if (password.any { it.isDigit() }) points += 1
        if (password.any { !it.isLetterOrDigit() }) points += 1
        return when {
            points >= 3 -> PasswordStrength.STRONG
            points >= 1 -> PasswordStrength.FAIR
            else -> PasswordStrength.WEAK
        }
    }
}

