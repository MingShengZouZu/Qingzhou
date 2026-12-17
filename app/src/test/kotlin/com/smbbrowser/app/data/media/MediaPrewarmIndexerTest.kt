package com.smbbrowser.app.data.media

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.smbbrowser.app.data.model.SmbFileItem
import com.smbbrowser.app.data.model.SmbServer
import com.smbbrowser.app.data.smb.SmbClientManager
import com.smbbrowser.app.data.storage.RecentFilesRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class MediaPrewarmIndexerTest {

    private fun newServer(id: String, name: String): SmbServer =
        SmbServer(id = id, name = name, host = "192.168.1.$id", port = 445)

    private fun newImage(name: String, mtime: Long): SmbFileItem =
        SmbFileItem(
            name = name,
            path = "photos/$name",
            isDirectory = false,
            size = 4096L,
            lastModifiedMillis = mtime,
        )

    @Test
    fun selectDueServersSkipsRecentlyPrewarmedAndAllowsForceOrExpired() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val store = SharedPrefsPrewarmCooldownStore(context)
        val smbClient = SmbClientManager()
        val recentRepo = RecentFilesRepository(context)
        val thumbLoader = ThumbnailLoader(context, smbClient)

        var now = 1_000_000_000L
        val indexer = MediaPrewarmIndexer(
            smbClient = smbClient,
            recentFilesRepository = recentRepo,
            thumbnailLoader = thumbLoader,
            cooldownStore = store,
            clock = { now },
        )

        val nas = newServer("10", "Home-NAS")
        val pc = newServer("20", "Studio-PC")

        // Never prewarmed -> both due
        assertEquals(listOf("10", "20"), indexer.selectDueServers(listOf(nas, pc), force = false).map { it.id })

        // Mark Home-NAS prewarmed -> only Studio-PC remains due within 6h window
        store.markPrewarmed(nas.id, now)
        now += 60 * 60 * 1000L // +1h
        assertEquals(listOf("20"), indexer.selectDueServers(listOf(nas, pc), force = false).map { it.id })

        // Force ignores cooldown -> both due
        assertEquals(listOf("10", "20"), indexer.selectDueServers(listOf(nas, pc), force = true).map { it.id })

        // After 6h cooldown expires -> Home-NAS becomes due again
        now += MediaPrewarmIndexer.AUTO_COOLDOWN_MS
        assertEquals(listOf("10", "20"), indexer.selectDueServers(listOf(nas, pc), force = false).map { it.id })

        // cancelServer clears persisted cooldown timestamp
        store.markPrewarmed(nas.id, now)
        indexer.cancelServer(nas.id)
        assertEquals(0L, store.getLastPrewarmedAt(nas.id))
    }

    @Test
    fun selectBalancedThumbnailsPreventsSingleServerStarvation() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val smbClient = SmbClientManager()
        val indexer = MediaPrewarmIndexer(
            smbClient = smbClient,
            recentFilesRepository = RecentFilesRepository(context),
            thumbnailLoader = ThumbnailLoader(context, smbClient),
            cooldownStore = InMemoryPrewarmCooldownStore(),
        )

        val nas = newServer("10", "Home-NAS")
        val pc = newServer("20", "Studio-PC")

        // NAS has 10 brand-new photos; PC has 5 slightly older photos
        val nasItems = (1..10).map { i -> nas to newImage("nas_$i.jpg", 9_000_000L + i) }
        val pcItems = (1..5).map { i -> pc to newImage("pc_$i.jpg", 1_000_000L + i) }

        val selected = indexer.selectBalancedThumbnails(
            candidatesByServer = linkedMapOf(nas.id to nasItems, pc.id to pcItems),
            budget = 6,
        )

        assertEquals(6, selected.size)
        val nasCount = selected.count { it.first.id == nas.id }
        val pcCount = selected.count { it.first.id == pc.id }
        assertEquals(3, nasCount)
        assertEquals(3, pcCount)
        assertTrue(selected.any { it.second.name == "pc_5.jpg" })
    }
}
