package app.slate.notes.data

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NoteCacheTest {
    private fun bytes(folder: String, notes: List<CachedNote>): ByteArray =
        ByteArrayOutputStream().also { writeNoteCache(it, folder, notes) }.toByteArray()

    @Test
    fun roundTrip() {
        val notes = listOf(
            CachedNote("primary:Notes/Unsorted/Milk.md", 1_700_000_000_000, 12, "- [ ] milk\n"),
            CachedNote("primary:Notes/Work/Plan.md", 5, 0, ""),
            CachedNote("x", 9, 100, "Ünïcödé ✓ " + "long ".repeat(20_000)),
        )
        val read = readNoteCache(ByteArrayInputStream(bytes("tree", notes)), "tree")
        assertEquals(notes.associateBy { it.id }, read)
    }

    @Test
    fun anotherFolderOrDamageGivesNothing() {
        val data = bytes("tree", listOf(CachedNote("a", 1, 2, "text")))
        assertEquals(emptyMap<String, CachedNote>(), readNoteCache(ByteArrayInputStream(data), "other tree"))
        assertEquals(emptyMap<String, CachedNote>(), readNoteCache(ByteArrayInputStream(data.copyOf(data.size - 2)), "tree"))
        assertEquals(emptyMap<String, CachedNote>(), readNoteCache(ByteArrayInputStream(ByteArray(0)), "tree"))
    }

    @Test
    fun matchesByStamp() {
        val note = Note("a", "A.md", "p", "Unsorted", 10, 20)
        assertTrue(CachedNote("a", 10, 20, "").matches(note))
        assertFalse(CachedNote("a", 11, 20, "").matches(note))
        assertFalse(CachedNote("a", 10, 21, "").matches(note))
        assertFalse(CachedNote("b", 10, 20, "").matches(note))
    }
}
