package com.smbbrowser.app.data.storage

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.SQLiteMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class MediaIndexDatabaseIntegrationTest {

    private lateinit var db: MediaIndexDatabase

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        context.deleteDatabase("qingzhou_media_index.db")
        db = MediaIndexDatabase(context)
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `upsertRecent trims oldest entries beyond maxRows`() {
        db.upsertRecent(sampleRecord("r1", "srv-a", "a.jpg", visitedAt = 100L), maxRows = 2)
        db.upsertRecent(sampleRecord("r2", "srv-a", "b.jpg", visitedAt = 200L), maxRows = 2)
        db.upsertRecent(sampleRecord("r3", "srv-a", "c.jpg", visitedAt = 300L), maxRows = 2)

        val recent = db.loadRecent(10)
        assertEquals(listOf("r3", "r2"), recent.map { it.id })
    }

    @Test
    fun `upsertIndexedBatch searches via FTS5 and CJK substring and trims maxRows`() {
        val batch = listOf(
            sampleRecord("m1", "srv-a", "Holiday_Photo_2026.jpg", lastModified = 1000L),
            sampleRecord("m2", "srv-a", "轻舟设计规范.pdf", lastModified = 2000L),
            sampleRecord("m3", "srv-b", "QuarterlyReport.xlsx", lastModified = 3000L),
        )
        db.upsertIndexedBatch(batch, maxRows = 2)

        assertEquals(2, db.countIndexed())
        assertEquals(listOf("m3", "m2"), db.loadIndexed(10).map { it.id })

        val enHits = db.searchIndexed("Quarter")
        assertEquals(listOf("m3"), enHits.map { it.id })

        val cjkHits = db.searchIndexed("设计规范")
        assertEquals(listOf("m2"), cjkHits.map { it.id })
    }

    @Test
    fun `removeByServer atomically purges recent, media, and FTS rows for that server only`() {
        db.upsertRecent(sampleRecord("r-a", "srv-a", "alpha.mp4", visitedAt = 100L), maxRows = 10)
        db.upsertRecent(sampleRecord("r-b", "srv-b", "beta.mp4", visitedAt = 200L), maxRows = 10)
        db.upsertIndexedBatch(
            listOf(
                sampleRecord("m-a", "srv-a", "alpha_archive.zip", lastModified = 1000L),
                sampleRecord("m-b", "srv-b", "beta_archive.zip", lastModified = 2000L),
            ),
            maxRows = 10,
        )

        db.removeByServer("srv-a")

        assertEquals(listOf("r-b"), db.loadRecent(10).map { it.id })
        assertEquals(listOf("m-b"), db.loadIndexed(10).map { it.id })
        assertTrue(db.searchIndexed("alpha").isEmpty())
        assertEquals(listOf("m-b"), db.searchIndexed("beta").map { it.id })
    }

    private fun sampleRecord(
        id: String,
        serverId: String,
        name: String,
        lastModified: Long = 1000L,
        visitedAt: Long = 1000L,
    ): RecentFileRecord = RecentFileRecord(
        id = id,
        serverId = serverId,
        serverName = "NAS-$serverId",
        shareName = "Media",
        path = "docs/$name",
        name = name,
        size = 1024L,
        lastModifiedMillis = lastModified,
        visitedAt = visitedAt,
    )
}
