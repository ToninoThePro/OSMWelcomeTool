package com.antoninofaro.welcometool.data.cache

import android.content.Context
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import com.antoninofaro.welcometool.data.local.AppDatabase
import com.antoninofaro.welcometool.data.local.dao.ChangesetDao
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.time.Duration
import java.time.Instant

class CacheSizeCalculatorTest {

    private lateinit var calculator: CacheSizeCalculator
    private lateinit var mockContext: Context
    private lateinit var mockAppDatabase: AppDatabase
    private lateinit var mockCacheRegistry: CacheRegistry
    private lateinit var mockOpenHelper: SupportSQLiteOpenHelper
    private lateinit var mockDatabase: SupportSQLiteDatabase
    private lateinit var mockChangesetDao: ChangesetDao

    @Before
    fun setup() {
        mockContext = mockk()
        mockAppDatabase = mockk()
        mockCacheRegistry = mockk()
        mockOpenHelper = mockk()
        mockDatabase = mockk()
        mockChangesetDao = mockk()

        every { mockAppDatabase.openHelper } returns mockOpenHelper
        every { mockOpenHelper.readableDatabase } returns mockDatabase

        calculator = CacheSizeCalculator(mockContext, mockAppDatabase, mockChangesetDao)
    }

    @Test
    fun `calculateAllSizes calculates correctly`() = runTest {
        // Setup mock files for datastore
        val tempDir = createTempDir("datastore_test")
        val datastoreDir = File(tempDir, "datastore").apply { mkdirs() }
        val welcomedFile = File(
            datastoreDir,
            "osm_welcomed_registry.preferences_pb"
        ).apply { writeText("welcomed data") }
        val notifiedFile = File(
            datastoreDir,
            "osm_notified_registry.preferences_pb"
        ).apply { writeText("notified data") }

        every { mockContext.filesDir } returns tempDir

        // Mock Cache Categories
        val cat1 = mockk<CacheCategory>()
        every { cat1.id } returns "osm_api"
        every { cat1.sizeBytes } returns 1000L

        val cat2 = mockk<CacheCategory>()
        every { cat2.id } returns "osmcha"
        every { cat2.sizeBytes } returns 2000L

        every { mockCacheRegistry.getCategories() } returns listOf(cat1, cat2)

        // Mock database queries for PRAGMA
        val cursorPageCount = mockk<android.database.Cursor>()
        every { mockDatabase.query("PRAGMA page_count;") } returns cursorPageCount
        every { cursorPageCount.moveToFirst() } returns true
        every { cursorPageCount.getLong(0) } returns 10L
        every { cursorPageCount.close() } returns Unit

        val cursorPageSize = mockk<android.database.Cursor>()
        every { mockDatabase.query("PRAGMA page_size;") } returns cursorPageSize
        every { cursorPageSize.moveToFirst() } returns true
        every { cursorPageSize.getLong(0) } returns 4096L
        every { cursorPageSize.close() } returns Unit

        // Execute
        val result = calculator.calculateAllSizes(mockCacheRegistry)

        // Verify
        assertEquals(3000L, result.totalHttpCacheSize)
        assertEquals(1000L, result.categorySizes["osm_api"])
        assertEquals(2000L, result.categorySizes["osmcha"])
        assertEquals(10L * 4096L, result.roomDatabaseSize)
        assertEquals(welcomedFile.length() + notifiedFile.length(), result.dataStoreSize)

        tempDir.deleteRecursively()
    }

    @Test
    fun `retention does nothing while Room stays under the cap`() = runTest {
        stubPragma("PRAGMA page_count;", 100L)
        stubPragma("PRAGMA freelist_count;", 50L)
        stubPragma("PRAGMA page_size;", 4096L)

        val deleted = calculator.enforceRoomRetention()

        assertEquals(0, deleted)
        coVerify(exactly = 0) { mockChangesetDao.deleteClosedBefore(any()) }
    }

    @Test
    fun `retention prunes closed changesets older than one year when over the cap`() = runTest {
        stubPragma("PRAGMA page_count;", 20_000L)
        stubPragma("PRAGMA freelist_count;", 0L)
        stubPragma("PRAGMA page_size;", 4096L)
        coEvery { mockChangesetDao.deleteClosedBefore(any()) } returns 42

        val deleted = calculator.enforceRoomRetention()

        assertEquals(42, deleted)
        val cutoffSlot = slot<String>()
        coVerify { mockChangesetDao.deleteClosedBefore(capture(cutoffSlot)) }
        val cutoff = Instant.parse(cutoffSlot.captured)
        val days = Duration.between(cutoff, Instant.now()).toDays()
        assertTrue("cutoff was $days days ago", days in 364..365)
    }

    private fun stubPragma(sql: String, value: Long) {
        val cursor = mockk<android.database.Cursor>()
        every { cursor.moveToFirst() } returns true
        every { cursor.getLong(0) } returns value
        every { cursor.close() } returns Unit
        every { mockDatabase.query(sql) } returns cursor
    }

    private fun createTempDir(prefix: String): File {
        return File.createTempFile(prefix, null).apply { delete(); mkdirs() }
    }
}