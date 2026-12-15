package de.nicolasmahn.momentum.persistence

import android.content.SharedPreferences
import android.content.Context
import de.nicolasmahn.momentum.persistence.backup.DurableBackupManager
import de.nicolasmahn.momentum.persistence.backup.PersonalDataLock

internal interface TrackerStringStore {
    fun keys(): Set<String>

    fun read(key: String): String?

    fun write(key: String, value: String): Boolean

    /** Writes every entry in one commit: afterwards either all of them are stored or none is. */
    fun writeAll(values: Map<String, String>): Boolean

    /** Removes [keys] in one commit. A store that cannot remove anything says false. */
    fun remove(keys: Set<String>): Boolean = false
}

internal class SharedPreferencesTrackerStringStore(
    private val preferences: SharedPreferences,
    private val backups: DurableBackupManager? = null,
) : TrackerStringStore {
    override fun keys(): Set<String> = synchronized(PersonalDataLock) {
        backups?.recoverBeforeAccess()
        preferences.all.keys.toSet()
    }

    override fun read(key: String): String? = synchronized(PersonalDataLock) {
        backups?.recoverBeforeAccess()
        preferences.getString(key, null)
    }

    override fun write(key: String, value: String): Boolean = writeAll(mapOf(key to value))

    override fun writeAll(values: Map<String, String>): Boolean = commit(values)

    override fun remove(keys: Set<String>): Boolean = commit(keys.associateWith { null })

    /**
     * A failed commit still changes SharedPreferences in memory. Put the old values back before
     * readers or backups see them, so a retry cannot succeed as a no-op while the file is stale.
     */
    private fun commit(changes: Map<String, String?>): Boolean = synchronized(PersonalDataLock) {
        backups?.recoverBeforeAccess()
        val previous = changes.keys.associateWith { preferences.getString(it, null) }
        backups?.beforeChange()
        val saved = writeChanges(changes)
        if (!saved) writeChanges(previous)
        backups?.afterChange()
        saved
    }

    private fun writeChanges(changes: Map<String, String?>): Boolean {
        val editor = preferences.edit()
        for ((key, value) in changes) {
            if (value == null) editor.remove(key) else editor.putString(key, value)
        }
        return editor.commit()
    }
}

/** The values of one store as a snapshot holds them, for reading them the way the app reads its own; nothing is written. */
internal class SnapshotStringStore(private val values: Map<String, String>) : TrackerStringStore {
    override fun keys(): Set<String> = values.keys

    override fun read(key: String): String? = values[key]

    override fun write(key: String, value: String): Boolean = false

    override fun writeAll(values: Map<String, String>): Boolean = false
}

internal fun personalStringStore(context: Context, name: String): TrackerStringStore {
    val backups = DurableBackupManager.get(context)
    backups.recoverBeforeAccess()
    return SharedPreferencesTrackerStringStore(context.getSharedPreferences(name, Context.MODE_PRIVATE), backups)
}
