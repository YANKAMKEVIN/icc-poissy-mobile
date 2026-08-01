package com.kevin.icc

import com.kevin.icc.core.util.ValidationUtils
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ValidationUtilsTest {

    @Test
    fun testEmailValidation() {
        assertTrue(ValidationUtils.isValidEmail("test@example.com"))
        assertTrue(ValidationUtils.isValidEmail("user.name+tag@domain.co.uk"))
        assertFalse(ValidationUtils.isValidEmail("test@example"))
        assertFalse(ValidationUtils.isValidEmail("test.example.com"))
        assertFalse(ValidationUtils.isValidEmail(""))
    }

    @Test
    fun testLoginValidation() {
        // Username cases
        assertTrue(ValidationUtils.isValidLogin("jd"))
        assertTrue(ValidationUtils.isValidLogin("jdupont"))
        assertFalse(ValidationUtils.isValidLogin("a")) // Too short
        
        // Email cases
        assertTrue(ValidationUtils.isValidLogin("test@icc.fr"))
        assertFalse(ValidationUtils.isValidLogin("test@icc")) // Incomplete email
        
        // Blank case
        assertFalse(ValidationUtils.isValidLogin("   "))
    }
}
