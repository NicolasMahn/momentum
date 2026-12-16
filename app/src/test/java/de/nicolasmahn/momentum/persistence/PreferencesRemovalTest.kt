package de.nicolasmahn.momentum.persistence

import de.nicolasmahn.momentum.persistence.backup.CurrentBackupFixture
import de.nicolasmahn.momentum.persistence.json.AppStateJsonCodec
import de.nicolasmahn.momentum.persistence.rows.MemoryRowStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The document's removal after an import, against preferences that behave as Android's do: memory
 * changes before the file, a failed write leaves the file as it was, and removing a key memory no
 * longer holds reports success without writing.
 */
class PreferencesRemovalTest {
    private val state = CurrentBackupFixture.state
    private val document = mapOf(
        PreferencesTrackerRepository.STATE_V32_KEY to AppStateJsonCodec.encode(state),
        PreferencesTrackerRepository.RECORDED_TIME_SESSIONS_KEY to RecordedTimeSessionsCodec.encode(state.recordedTimeSessions),
    )

    @Test
    fun aRemovalThatFailedIsRetriedUntilTheFileChanges() {
        val preferences = AndroidLikePreferences(document)
        val rows = MemoryRowStore()
        fun repository() = trackerRepository(SharedPreferencesTrackerStringStore(preferences), rows = rows)

        preferences.failNextCommit = true
        assertEquals(state, repository().loadIfReadable())
        // The file still holds the document, and the marker still names it.
        assertEquals(document, preferences.disk)
        assertEquals(fingerprint(document), rows.meta(PreferencesTrackerRepository.ImportedKey))

        // The next read finds the document in memory again, so its removal writes the file.
        assertEquals(state, repository().loadIfReadable())
        assertEquals(emptyMap<String, Any?>(), preferences.disk)
        assertNull(rows.meta(PreferencesTrackerRepository.ImportedKey))

        preferences.restart()
        assertEquals(state, repository().loadIfReadable())
        assertTrue(repository().save(state))
    }
}
