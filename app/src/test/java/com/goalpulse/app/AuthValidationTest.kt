package com.goalpulse.app

import com.goalpulse.app.core.util.AuthValidation
import com.goalpulse.app.core.util.PasswordStrength
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AuthValidationTest {

    @Test
    fun isValidEmail_acceptsValidAndRejectsInvalid() {
        assertTrue(AuthValidation.isValidEmail("fan@goalpulse.app"))
        assertTrue(AuthValidation.isValidEmail("user.name+1@gmail.com"))
        assertFalse(AuthValidation.isValidEmail(""))
        assertFalse(AuthValidation.isValidEmail("missing-at.com"))
        assertFalse(AuthValidation.isValidEmail("bad@domain"))
    }

    @Test
    fun isValidFourDigitOtp_acceptsExactlyFourDigits() {
        assertTrue(AuthValidation.isValidFourDigitOtp("1234"))
        assertTrue(AuthValidation.isValidFourDigitOtp("0099"))
        assertFalse(AuthValidation.isValidFourDigitOtp(""))
        assertFalse(AuthValidation.isValidFourDigitOtp("123"))
        assertFalse(AuthValidation.isValidFourDigitOtp("12345"))
        assertFalse(AuthValidation.isValidFourDigitOtp("12ab"))
    }

    @Test
    fun passwordStrength_classifiesWeakFairStrong() {
        assertEquals(PasswordStrength.WEAK, AuthValidation.passwordStrength("1234"))
        assertEquals(PasswordStrength.FAIR, AuthValidation.passwordStrength("soccer1"))
        assertEquals(PasswordStrength.STRONG, AuthValidation.passwordStrength("GoalPulse#2026"))
    }
}

