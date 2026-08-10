package com.kevin.icc.core.util

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PasswordStrengthTest {

    @Test fun empty_isNone() {
        assertEquals(PasswordStrength.None, PasswordPolicy.evaluate(""))
    }

    @Test fun tooShort_isWeak() {
        assertEquals(PasswordStrength.Weak, PasswordPolicy.evaluate("aB1!"))
    }

    @Test fun missingDigitOrSpecial_isWeak() {
        assertEquals(PasswordStrength.Weak, PasswordPolicy.evaluate("abcdefgh"))   // no digit/special
        assertEquals(PasswordStrength.Weak, PasswordPolicy.evaluate("abcdefg1"))   // no special
        assertEquals(PasswordStrength.Weak, PasswordPolicy.evaluate("abcdefg!"))   // no digit
    }

    @Test fun minimumMet_isMedium() {
        // 8 chars, a digit, a special — accepted but not "excellent" (short / single case)
        assertEquals(PasswordStrength.Medium, PasswordPolicy.evaluate("abcdef1!"))
    }

    @Test fun longMixedCase_isExcellent() {
        assertEquals(PasswordStrength.Excellent, PasswordPolicy.evaluate("Abcdefgh1!xy"))
    }

    @Test fun acceptability() {
        assertFalse(PasswordPolicy.isAcceptable(""))
        assertFalse(PasswordPolicy.isAcceptable("abcdefg1"))     // weak
        assertTrue(PasswordPolicy.isAcceptable("abcdef1!"))       // medium
        assertTrue(PasswordPolicy.isAcceptable("Abcdefgh1!xy"))   // excellent
    }
}
