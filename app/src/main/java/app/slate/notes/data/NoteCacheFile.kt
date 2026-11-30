package app.slate.notes.data

import android.content.Context
import android.util.AtomicFile
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Keeps the note cache ([CachedNote]) in one file in the app's own storage, which Android
 * doesn't back up, so the copies stay on this phone. The app and the background check both
 * read and write it; each write is a whole, consistent copy, so whichever writes last wins and
 * a stale entry only means one more file read.
 */
object NoteCacheFile {
    private val lock = Mutex()

    private fun file(context: Context) = AtomicFile(File(context.noBackupFilesDir, "note-cache.bin"))

    /** The cache for the notes folder [folder], by note id; empty if there's none for it. */
    suspend fun load(context: Context, folder: String): Map<String, CachedNote> = withContext(Dispatchers.IO) {
        lock.withLock {
            runCatching { file(context).openRead().use { readNoteCache(it, folder) } }.getOrDefault(emptyMap())
        }
    }

    /** Replaces the cache with [notes], for the notes folder [folder]. */
    suspend fun save(context: Context, folder: String, notes: Collection<CachedNote>) = withContext(Dispatchers.IO) {
        lock.withLock {
            val atomic = file(context)
            val out = runCatching { atomic.startWrite() }.getOrNull() ?: return@withLock
            runCatching {
                writeNoteCache(out, folder, notes)
                atomic.finishWrite(out)
            }.onFailure { atomic.failWrite(out) }
        }
    }

    /** Deletes the cache, when the app stops using a folder. */
    suspend fun clear(context: Context) = withContext(Dispatchers.IO) {
        lock.withLock { file(context).delete() }
    }
}
