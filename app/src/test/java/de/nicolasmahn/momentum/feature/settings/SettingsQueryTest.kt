package de.nicolasmahn.momentum.feature.settings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsQueryTest {
    @Test
    fun acceptsCommonTyposButKeepsShortTermsAndUnrelatedWordsStrict() {
        for ((word, label) in listOf(
            "colur" to "Colour", "coloor" to "Colour", "colouur" to "Colour",
            "icno" to "Icon", "remnidres" to "Reminders", "weckziet" to "Weckzeit",
            "sprcahe" to "Sprache", "erinerungen" to "Erinnerungen",
        )) {
            assertNotNull(word, SettingsQuery(word).match(listOf(label)))
        }
        assertNull(SettingsQuery("gps").match(listOf("Gym", "GPA")))
        assertNull(SettingsQuery("mo").match(listOf("Me", "No")))
        assertNull(SettingsQuery("colour").match(listOf("Cool down")))
        assertNull(SettingsQuery("unrelated").match(listOf("Sleep", "Reminders")))
        assertNull(SettingsQuery("!").match(listOf("Everything")))
    }

    @Test
    fun matchesWordsAcrossTheTitleAndFieldsAndReturnsTheRelevantField() {
        val query = SettingsQuery("  COLur   reading  ")
        assertEquals(2, query.match(listOf("Evening reading", "Look", "Colour"))?.field)
        assertNull(query.match(listOf("Weight", "Look", "Colour")))
        assertNull(query.match(listOf("Evening reading", "Reminders")))
        assertEquals(0, SettingsQuery("  oOD ").match(listOf("Mood", "Measurement"))?.field)
        assertEquals(3, SettingsQuery("more colors").match(listOf("Reading", "Colour colors", "More icons", "More colours"))?.field)
        assertEquals(1, SettingsQuery("weekly goal").match(listOf("Substances", "Weekly goals", "Clear goal"))?.field)
    }

    @Test
    fun keepsExactMatchesAheadOfPrefixesSubstringsAndTypos() {
        val query = SettingsQuery("time")
        val results = listOf("Time", "Timer", "Bedtime", "Tile").map { requireNotNull(query.match(listOf(it))).score }
        assertTrue(results.zipWithNext().all { (left, right) -> left > right })
    }

    @Test
    fun foldsAccentsAndPunctuationWithoutLosingSymbolsOrPersonalNames() {
        assertNotNull(SettingsQuery("grosse ubung").match(listOf("Große Übung")))
        assertNotNull(SettingsQuery("check in").match(listOf("Check-in reminder")))
        assertNotNull(SettingsQuery("cafe").match(listOf("Cafe\u0301")))
        assertNotNull(SettingsQuery("🫗").match(listOf("🫗 Water")))
    }
}
