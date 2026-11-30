package app.slate.notes.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStoreFile
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** How the note lists are ordered. */
enum class SortOrder {
    /** Most recently changed first. */
    Modified,

    /** A to Z by title. */
    Title,
}

/**
 * One settings file for the whole app. DataStore must only have one instance per file, and the
 * view model can be recreated, so the instance lives here.
 */
private object SettingsFile {
    @Volatile private var store: DataStore<Preferences>? = null

    fun get(context: Context): DataStore<Preferences> = store ?: synchronized(this) {
        store ?: PreferenceDataStoreFactory.create {
            context.applicationContext.preferencesDataStoreFile("settings")
        }.also { store = it }
    }
}

/** The app's settings, kept on the device (the notes themselves are only ever in the folder). */
class Settings(context: Context) {
    private val store = SettingsFile.get(context)

    /** The notes folder, as the tree address the system folder picker gave; null until one is picked. */
    val folder: Flow<String?> = store.data.map { it[FOLDER] }

    /** Remembers the notes folder (or forgets it, with null). */
    suspend fun setFolder(uri: String?) {
        store.edit { if (uri == null) it.remove(FOLDER) else it[FOLDER] = uri }
    }

    /** How lists are sorted. */
    val sortOrder: Flow<SortOrder> = store.data.map { prefs ->
        SortOrder.entries.firstOrNull { it.name == prefs[SORT] } ?: SortOrder.Modified
    }

    /** Changes how lists are sorted. */
    suspend fun setSortOrder(order: SortOrder) {
        store.edit { it[SORT] = order.name }
    }

    /** Notes open formatted (headings, lists, checkboxes) rather than as plain text to edit. */
    val openFormatted: Flow<Boolean> = store.data.map { it[OPEN_FORMATTED] ?: false }

    /** Changes whether notes open formatted. */
    suspend fun setOpenFormatted(on: Boolean) {
        store.edit { it[OPEN_FORMATTED] = on }
    }

    /** Lines in the editor use a fixed-width font, as in a code editor. */
    val monospace: Flow<Boolean> = store.data.map { it[MONOSPACE] ?: false }

    /** Changes the editor font. */
    suspend fun setMonospace(on: Boolean) {
        store.edit { it[MONOSPACE] = on }
    }

    /** Whether the welcome note has already been offered on this phone, so it's only ever made once. */
    val welcomed: Flow<Boolean> = store.data.map { it[WELCOMED] ?: false }

    /** Records that the welcome note was offered. */
    suspend fun setWelcomed() {
        store.edit { it[WELCOMED] = true }
    }

    /** Notes show as a two-column grid of cards rather than one card per row. */
    val grid: Flow<Boolean> = store.data.map { it[GRID] ?: true }

    /** Changes between grid and list. */
    suspend fun setGrid(on: Boolean) {
        store.edit { it[GRID] = on }
    }

    /** Ticked checklist items move below the others, as in Google Keep. */
    val tickedToBottom: Flow<Boolean> = store.data.map { it[TICKED_TO_BOTTOM] ?: true }

    /** Changes whether ticked items move to the bottom. */
    suspend fun setTickedToBottom(on: Boolean) {
        store.edit { it[TICKED_TO_BOTTOM] = on }
    }

    /**
     * Notes this phone moved to the trash: where each came from (to put it back) and when (to
     * empty it after a week). Notes trashed elsewhere aren't in it; they go back to the top
     * folder and stay until the trash is emptied.
     */
    val trashLog: Flow<List<TrashEntry>> = store.data.map { prefs -> prefs[TRASH_LOG].orEmpty().mapNotNull(::decodeTrash) }

    /** Changes the trash log. */
    suspend fun editTrashLog(change: (List<TrashEntry>) -> List<TrashEntry>) {
        store.edit { prefs ->
            prefs[TRASH_LOG] = change(prefs[TRASH_LOG].orEmpty().mapNotNull(::decodeTrash)).map(::encodeTrash).toSet()
        }
    }

    /** The reminder alarms set on this phone, so they can be set again after a restart and cancelled when removed. */
    val scheduledReminders: Flow<List<ScheduledReminder>> =
        store.data.map { prefs -> prefs[REMINDERS].orEmpty().mapNotNull(::decodeReminder) }

    /** Records which reminder alarms are set. */
    suspend fun setScheduledReminders(reminders: List<ScheduledReminder>) {
        store.edit { it[REMINDERS] = reminders.map(::encodeReminder).toSet() }
    }

    /** Which note each home screen widget shows, by the widget's id (widgets that show one note or list). */
    val widgetNotes: Flow<Map<Int, WidgetNote>> =
        store.data.map { prefs -> prefs[WIDGET_NOTES].orEmpty().mapNotNull(::decodeWidgetNote).toMap() }

    /** Changes which notes the widgets show. */
    suspend fun editWidgetNotes(change: (Map<Int, WidgetNote>) -> Map<Int, WidgetNote>) {
        store.edit { prefs ->
            val current = prefs[WIDGET_NOTES].orEmpty().mapNotNull(::decodeWidgetNote).toMap()
            val changed = change(current)
            if (changed != current) prefs[WIDGET_NOTES] = changed.map { (id, note) -> encodeWidgetNote(id, note) }.toSet()
        }
    }

    /**
     * When the background check last looked at the folder, and whether a change the phone
     * reported started it (rather than the half-hourly timer); null if it hasn't run yet.
     */
    val lastBackgroundCheck: Flow<Pair<Long, Boolean>?> = store.data.map { prefs ->
        prefs[LAST_CHECK]?.let { it to (prefs[LAST_CHECK_BY_CHANGE] ?: false) }
    }

    /** Records a background check at [at], started by a reported change when [byChange]. */
    suspend fun setLastBackgroundCheck(at: Long, byChange: Boolean) {
        store.edit {
            it[LAST_CHECK] = at
            it[LAST_CHECK_BY_CHANGE] = byChange
        }
    }

    private companion object {
        val FOLDER = stringPreferencesKey("folder")
        val SORT = stringPreferencesKey("sort")
        val OPEN_FORMATTED = booleanPreferencesKey("open_formatted")
        val MONOSPACE = booleanPreferencesKey("monospace")
        val WELCOMED = booleanPreferencesKey("welcomed")
        val GRID = booleanPreferencesKey("grid")
        val TICKED_TO_BOTTOM = booleanPreferencesKey("ticked_to_bottom")
        val TRASH_LOG = stringSetPreferencesKey("trash_log")
        val REMINDERS = stringSetPreferencesKey("reminders")
        val WIDGET_NOTES = stringSetPreferencesKey("widget_notes")
        val LAST_CHECK = longPreferencesKey("last_background_check")
        val LAST_CHECK_BY_CHANGE = booleanPreferencesKey("last_background_check_by_change")
    }
}
