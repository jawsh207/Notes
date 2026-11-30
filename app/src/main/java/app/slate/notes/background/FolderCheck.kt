package app.slate.notes.background

import android.content.Context
import android.provider.MediaStore
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import app.slate.notes.data.CachedNote
import app.slate.notes.data.NoteCacheFile
import app.slate.notes.data.NoteStore
import app.slate.notes.data.Settings
import app.slate.notes.data.noteInfoOf
import app.slate.notes.data.remindersOf
import app.slate.notes.reminders.ReminderAlarms
import app.slate.notes.widgets.Widgets
import java.time.Duration
import java.time.ZoneId
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * The background check: looks at the notes folder while the app is closed, so reminders added
 * on another device ring and widgets show what was synced in, without opening the app.
 *
 * It runs two ways, both through Android's WorkManager:
 * - **When the phone reports a change.** For a folder on the phone's own storage, Android's media
 *   store indexes every file written, Syncthing's included, and says when its index changes. A
 *   job waits for that, runs a few seconds after the changes settle, and then waits again. The
 *   media store doesn't say which file changed, and other apps' photos and downloads count too,
 *   so each run lists the folder; only notes whose file changed are read.
 * - **Every half hour**, for every folder, as a fallback for storage that reports nothing and to
 *   move "Today" to "Tomorrow" in the reminders widget.
 *
 * Each run reads only the notes that changed since the copies in the note cache, sets or
 * cancels alarms to match the reminders in the notes, and refreshes widgets. Settings shows when
 * it last ran and why.
 */
object FolderCheck {
    private const val PERIODIC = "folder_check"
    private const val ON_CHANGE = "folder_check_on_change"
    private const val OLD_WIDGET_REFRESH = "widget_refresh"

    /** The tag of the job that waits for a reported change. */
    const val CHANGE_TAG = "on_change"

    private const val EVERY_MINUTES = 30L
    private val SETTLE = Duration.ofSeconds(5)
    private val AT_MOST = Duration.ofSeconds(30)

    // One check at a time: a reported change can land during the half-hourly one.
    private val lock = Mutex()

    /** Starts both kinds of check for a folder; [reportsChanges] says whether its storage is watched for changes. Safe to call often. */
    fun schedule(context: Context, reportsChanges: Boolean) {
        val work = WorkManager.getInstance(context)
        // Versions 0.2.1 and 0.2.2 refreshed widgets with a job of their own, which this replaces.
        work.cancelUniqueWork(OLD_WIDGET_REFRESH)
        work.enqueueUniquePeriodicWork(
            PERIODIC,
            ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<FolderCheckWorker>(EVERY_MINUTES, TimeUnit.MINUTES).build(),
        )
        if (reportsChanges) waitForChange(context, ExistingWorkPolicy.KEEP) else work.cancelUniqueWork(ON_CHANGE)
    }

    /** Stops both kinds of check, when no folder is chosen. */
    fun stop(context: Context) {
        val work = WorkManager.getInstance(context)
        work.cancelUniqueWork(PERIODIC)
        work.cancelUniqueWork(ON_CHANGE)
    }

    /**
     * Sets up the job that runs on the next reported change. A job like that runs once, so each
     * run sets up the next with [ExistingWorkPolicy.APPEND_OR_REPLACE], which starts it waiting
     * once the current one finishes.
     */
    fun waitForChange(context: Context, policy: ExistingWorkPolicy) {
        val constraints = Constraints.Builder()
            .addContentUriTrigger(MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL), true)
            .setTriggerContentUpdateDelay(SETTLE)
            .setTriggerContentMaxDelay(AT_MOST)
            .build()
        val request = OneTimeWorkRequestBuilder<FolderCheckWorker>()
            .setConstraints(constraints)
            .addTag(CHANGE_TAG)
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(ON_CHANGE, policy, request)
    }

    /**
     * Looks at the folder [store] (the folder [folder]) once. Reads the notes whose file changed
     * since the note cache's copy, updates the cache, sets alarms for the reminders, and
     * refreshes widgets when anything changed or [refreshWidgets] asks for it anyway.
     */
    suspend fun check(context: Context, store: NoteStore, folder: String, refreshWidgets: Boolean) = lock.withLock {
        val library = withContext(Dispatchers.IO) { store.scan() }
        val cached = NoteCacheFile.load(context, folder)
        val texts = HashMap<String, CachedNote>()
        var read = 0
        withContext(Dispatchers.IO) {
            // The trash too, so the cache stays the same set of notes the app keeps.
            for (note in library.notes + library.trash) {
                val copy = cached[note.id]?.takeIf { it.matches(note) }
                val text = copy?.text ?: runCatching { store.read(note.id) }.getOrNull()?.also { read++ } ?: continue
                texts[note.id] = copy ?: CachedNote(note.id, note.modified, note.size, text)
            }
        }
        val changed = read > 0 || texts.keys != cached.keys
        if (changed) NoteCacheFile.save(context, folder, texts.values)
        val infos = library.notes.mapNotNull { note -> texts[note.id]?.let { note.id to noteInfoOf(it.text, note.title) } }.toMap()
        ReminderAlarms.sync(context, remindersOf(library.notes, infos, ZoneId.systemDefault()))
        if (changed || refreshWidgets) {
            Widgets.forgetRemoved(context)
            Widgets.refreshAll(context)
        }
    }
}

/** Runs one [FolderCheck], and sets up the next when it was started by a reported change. */
class FolderCheckWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val context = applicationContext
        val byChange = FolderCheck.CHANGE_TAG in tags
        val settings = Settings(context)
        val folder = settings.folder.first()
        if (folder == null) {
            FolderCheck.stop(context)
            return Result.success()
        }
        val store = Widgets.openStore(context)
        // Access lost, or a provider that's briefly away: the next run tries again.
        if (store != null) runCatching { FolderCheck.check(context, store, folder, refreshWidgets = !byChange) }
        settings.setLastBackgroundCheck(System.currentTimeMillis(), byChange)
        if (byChange) FolderCheck.waitForChange(context, ExistingWorkPolicy.APPEND_OR_REPLACE)
        return Result.success()
    }
}
