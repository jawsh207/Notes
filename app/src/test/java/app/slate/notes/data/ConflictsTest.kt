package app.slate.notes.data

import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ConflictsTest {
    private fun note(id: String, name: String, parent: String = "p", modified: Long = 0) = Note(id, name, parent, "Unsorted", modified, 0)

    @Test
    fun readsSyncthingNames() {
        assertEquals(
            SyncConflict("Milk.md", LocalDateTime.of(2026, 11, 30, 2, 15, 0), "ABC1234"),
            syncConflictOf("Milk.sync-conflict-20261130-021500-ABC1234.md"),
        )
        // A copy of a copy belongs with the first name.
        assertEquals("Plan v2.md", syncConflictOf("Plan v2.sync-conflict-20261130-021500-ABC1234.sync-conflict-20261201-101010-ZZZ9999.md")?.original)
        assertNull(syncConflictOf("Milk.md"))
        assertNull(syncConflictOf("Milk sync-conflict notes.md"))
        assertNull(syncConflictOf("Milk.sync-conflict-2026-021500-ABC1234.md"))
    }

    @Test
    fun copiesGoWithTheirNote() {
        val milk = note("milk", "Milk.md")
        val older = note("c1", "Milk.sync-conflict-20261129-090000-ABC1234.md")
        val newer = note("c2", "milk.sync-conflict-20261130-090000-DEF5678.md")
        val elsewhere = note("c3", "Milk.sync-conflict-20261130-090000-DEF5678.md", parent = "other")
        val orphan = note("c4", "Gone.sync-conflict-20261130-090000-DEF5678.md")
        val (listed, conflicts) = splitConflicts(listOf(milk, older, newer, elsewhere, orphan))
        assertEquals(listOf(milk, elsewhere, orphan), listed)
        assertEquals(mapOf("milk" to listOf(newer, older)), conflicts)
    }

    @Test
    fun nothingToSplit() {
        val notes = listOf(note("a", "A.md"), note("b", "B.md"))
        assertEquals(notes to emptyMap<String, List<Note>>(), splitConflicts(notes))
    }
}
