package app.slate.notes.data

import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.InputStream
import java.io.OutputStream

// A copy of each note's text as last read, with the file's stamp (modified time and size) at
// the time, kept in the app's own storage. When the stamp in the folder still matches, the copy
// is used instead of reading the file again, so opening the app or checking in the background
// reads only the notes that changed. The notes themselves still live only in the folder: this is
// a cache, thrown away whenever it doesn't match. The format is kept free of Android so it can
// be unit-tested; NoteCacheFile keeps it on disk.

/** The note [id]'s [text] as read when its file was last changed at [modified] and was [size] bytes long. */
data class CachedNote(val id: String, val modified: Long, val size: Long, val text: String) {
    /** Whether this copy is still what the file [note] holds, going by its stamp. */
    fun matches(note: Note): Boolean = note.id == id && note.modified == modified && note.size == size
}

private const val CACHE_VERSION = 1

/** Writes [notes], the cache for the notes folder [folder], to [out]. */
fun writeNoteCache(out: OutputStream, folder: String, notes: Collection<CachedNote>) {
    val data = DataOutputStream(out.buffered())
    data.writeInt(CACHE_VERSION)
    data.writeUTF(folder)
    data.writeInt(notes.size)
    for (note in notes) {
        data.writeUTF(note.id)
        data.writeLong(note.modified)
        data.writeLong(note.size)
        val bytes = note.text.toByteArray()
        data.writeInt(bytes.size)
        data.write(bytes)
    }
    data.flush()
}

/**
 * Reads a cache written by [writeNoteCache], by note id. Empty when it was written for another
 * folder than [folder], by another version of the format, or is damaged: then every note is
 * simply read from the folder again.
 */
fun readNoteCache(input: InputStream, folder: String): Map<String, CachedNote> = runCatching {
    val data = DataInputStream(input.buffered())
    if (data.readInt() != CACHE_VERSION) return@runCatching emptyMap()
    if (data.readUTF() != folder) return@runCatching emptyMap()
    val count = data.readInt()
    require(count >= 0)
    buildMap {
        repeat(count) {
            val id = data.readUTF()
            val modified = data.readLong()
            val size = data.readLong()
            val length = data.readInt()
            require(length >= 0)
            val bytes = ByteArray(length)
            data.readFully(bytes)
            put(id, CachedNote(id, modified, size, String(bytes)))
        }
    }
}.getOrDefault(emptyMap())
