package com.kevin.icc

import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * Compose resources print strings as written: unlike Android's aapt, they do not turn a doubled
 * apostrophe into one, so "d''envoi" would reach the screen as is.
 */
class StringResourcesTest {

    private val strings = File("src/commonMain/composeResources/values/strings.xml")

    @Test
    fun noDoubledApostropheInComposeStrings() {
        assertTrue(strings.isFile, "strings.xml not found from ${File(".").absolutePath}")
        val offenders = strings.readLines()
            .withIndex()
            .filter { (_, line) -> "''" in line }
            .map { (i, line) -> "${i + 1}: ${line.trim()}" }
        assertTrue(offenders.isEmpty(), "Doubled apostrophes shown as is:\n" + offenders.joinToString("\n"))
    }
}
