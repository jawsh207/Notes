package app.slate.notes.data

import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

// Syncthing's conflict copies. When a note is changed on two devices before they sync,
// Syncthing keeps one version under the note's name and the other beside it as
// "Milk.sync-conflict-20261130-021500-ABC1234.md": the date and time it found the conflict, and
// the start of the other device's id. Folio and other apps show that copy as just another note;
// this app shows it on the note it belongs to instead, to settle there. Kept free of Android so
// it can be unit-tested.

/** What a conflict copy's name says: the [original] file name it belongs with, when Syncthing made it ([at]), and from which [device]. */
data class SyncConflict(val original: String, val at: LocalDateTime?, val device: String)

// Lazy, so a copy of a copy ("A.sync-conflict-….sync-conflict-….md") belongs with the first name.
private val CONFLICT_NAME = Regex("""^(.+?)\.sync-conflict-(\d{8})-(\d{6})-([A-Z0-9]{7})((?:\.sync-conflict-\d{8}-\d{6}-[A-Z0-9]{7})*)(\.[^.]*)?$""")
private val STAMP = DateTimeFormatter.ofPattern("yyyyMMddHHmmss")

/** The [SyncConflict] a file name describes, or null when it isn't a Syncthing conflict copy. */
fun syncConflictOf(fileName: String): SyncConflict? {
    val match = CONFLICT_NAME.matchEntire(fileName) ?: return null
    val (base, date, time, device, _, extension) = match.destructured
    val at = runCatching { LocalDateTime.parse(date + time, STAMP) }.getOrNull()
    return SyncConflict(base + extension, at, device)
}

/**
 * Splits [notes] into the notes to list and the conflict copies, by the id of the note each
 * belongs with (newest copy first). A copy whose note is gone (deleted on one device, changed
 * on the other) has nothing to belong with, so it stays in the list as a note of its own.
 */
fun splitConflicts(notes: List<Note>): Pair<List<Note>, Map<String, List<Note>>> {
    val conflicts = notes.mapNotNull { note -> syncConflictOf(note.name)?.let { note to it } }
    if (conflicts.isEmpty()) return notes to emptyMap()
    val byPlace = notes.associateBy { it.parentId to it.name.lowercase() }
    val attached = HashMap<String, MutableList<Pair<Note, SyncConflict>>>()
    for ((copy, conflict) in conflicts) {
        val original = byPlace[copy.parentId to conflict.original.lowercase()] ?: continue
        if (syncConflictOf(original.name) != null) continue
        attached.getOrPut(original.id) { mutableListOf() } += copy to conflict
    }
    val copyIds = attached.values.flatten().mapTo(HashSet()) { it.first.id }
    val newestFirst = compareByDescending<Pair<Note, SyncConflict>> { it.second.at }.thenByDescending { it.first.modified }
    return notes.filter { it.id !in copyIds } to attached.mapValues { (_, copies) -> copies.sortedWith(newestFirst).map { it.first } }
}
