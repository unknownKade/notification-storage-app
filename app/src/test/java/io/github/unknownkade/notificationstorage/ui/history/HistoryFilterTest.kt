package io.github.unknownkade.notificationstorage.ui.history

import io.github.unknownkade.notificationstorage.testEntry
import org.junit.Assert.assertEquals
import org.junit.Test

class HistoryFilterTest {
    private val chat = testEntry(id = 1, packageName = "com.example.chat", appLabel = "Chat", title = "Alex", text = "Lunch at noon?")
    private val mail = testEntry(id = 2, packageName = "com.example.mail", appLabel = "Mail", title = "Invoice", text = null, bigText = "Your invoice for lunch")
    private val news = testEntry(id = 3, packageName = "com.example.news", appLabel = "", title = "Headline", text = "Markets")
    private val all = listOf(chat, mail, news)

    @Test
    fun emptyQueryKeepsEverythingInOrder() {
        assertEquals(all, filterEntries(all, "  ", null))
    }

    @Test
    fun searchIgnoresCaseAndLooksAtBigText() {
        assertEquals(listOf(chat, mail), filterEntries(all, "LUNCH", null))
    }

    @Test
    fun everyWordMustMatch() {
        assertEquals(listOf(mail), filterEntries(all, "invoice lunch", null))
    }

    @Test
    fun searchMatchesAppName() {
        assertEquals(listOf(chat), filterEntries(all, "chat", null))
    }

    @Test
    fun filtersByApp() {
        assertEquals(listOf(mail), filterEntries(all, "", "com.example.mail"))
        assertEquals(emptyList<Any>(), filterEntries(all, "alex", "com.example.mail"))
    }

    @Test
    fun appOptionsAreDistinctSortedAndFallBackToPackageName() {
        val options = appOptions(all + testEntry(id = 4, packageName = "com.example.chat", appLabel = "Chat"))
        assertEquals(
            listOf(
                AppOption("com.example.chat", "Chat"),
                AppOption("com.example.news", "com.example.news"),
                AppOption("com.example.mail", "Mail"),
            ),
            options,
        )
    }

    @Test
    fun starredShowsOnlyFavorites() {
        val starred = mail.copy(isFavorite = true)
        assertEquals(listOf(starred), filterEntries(listOf(chat, starred, news), "", null, HistoryCollection.Starred))
    }

    @Test
    fun folderShowsOnlyItsEntriesAndCombinesWithSearchAndApp() {
        val work = 7L
        val inWork = listOf(chat.copy(folderId = work), mail.copy(folderId = work))
        val entries = inWork + news.copy(folderId = 8L)
        assertEquals(inWork, filterEntries(entries, "", null, HistoryCollection.Folder(work)))
        assertEquals(listOf(inWork[1]), filterEntries(entries, "invoice", null, HistoryCollection.Folder(work)))
        assertEquals(listOf(inWork[0]), filterEntries(entries, "", "com.example.chat", HistoryCollection.Folder(work)))
    }

    @Test
    fun deletedFolderFallsBackToAll() {
        assertEquals(HistoryCollection.All, validCollection(HistoryCollection.Folder(3), setOf(1, 2)))
        assertEquals(HistoryCollection.Folder(2), validCollection(HistoryCollection.Folder(2), setOf(1, 2)))
        assertEquals(HistoryCollection.Starred, validCollection(HistoryCollection.Starred, emptySet()))
    }

    @Test
    fun folderNamesAreTrimmedAndBlankIsRejected() {
        assertEquals("Work stuff", cleanFolderName("  Work   stuff "))
        assertEquals(null, cleanFolderName("   "))
        assertEquals(40, cleanFolderName("x".repeat(100))?.length)
    }
}
