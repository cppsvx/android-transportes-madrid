package com.vxmad.transport.core.data.feed

import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.vxmad.transport.core.common.TransportMode
import com.vxmad.transport.core.data.TestClock
import com.vxmad.transport.core.data.cache.TransitDatabase
import com.vxmad.transport.core.data.import
import com.vxmad.transport.core.data.inMemoryDatabase
import com.vxmad.transport.core.feeds.SNAPSHOT_FORMAT
import com.vxmad.transport.core.feeds.SnapshotFormat
import com.vxmad.transport.core.feeds.SnapshotKeys
import com.vxmad.transport.core.feeds.SnapshotMigration
import com.vxmad.transport.core.feeds.TransitFeed
import com.vxmad.transport.core.feeds.UnusableFeedException
import com.vxmad.transport.core.feeds.snapshotTables
import com.vxmad.transport.core.network.snapshot.SnapshotManifest
import com.vxmad.transport.core.network.snapshot.SnapshotSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.LocalDate
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File
import kotlin.concurrent.thread

/** The snapshot files that the app writes, and those of older formats. */
@RunWith(RobolectricTestRunner::class)
class SnapshotFileTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val phone = inMemoryDatabase()
    private val otherPhone = inMemoryDatabase()
    private val clock = TestClock()
    private val file by lazy { File(folder.root, "cercanias.db") }

    @After
    fun closeDatabases() {
        phone.close()
        otherPhone.close()
    }

    @Test
    fun `what a phone exports, another one imports without changes`() = runBlocking {
        // The second import has other keys, which must not go to the file.
        phone.import()
        phone.import()

        importer(phone).exportSnapshot(TransitFeed.CERCANIAS, file)
        importer(otherPhone).importSnapshot(TransitFeed.CERCANIAS, file, manifest)

        assertTrue(phone.rows().getValue("trips").isNotEmpty())
        assertEquals(phone.rows(), otherPhone.rows())
    }

    @Test
    fun `an exported file has only its feed, in the current format`() = runBlocking {
        phone.import(feed = TransitFeed.EMT_BUS)
        phone.import()

        importer(phone).exportSnapshot(TransitFeed.CERCANIAS, file)

        open(file).use { database ->
            assertEquals(SNAPSHOT_FORMAT, database.version)
            assertEquals(listOf("3"), database.column("SELECT COUNT(*) FROM stops"))
            assertEquals(listOf("0"), database.column("SELECT MIN(key) FROM stops"))
        }
    }

    @Test
    fun `without data there is nothing to export, and no file`() = runBlocking {
        val error = runCatching { importer(phone).exportSnapshot(TransitFeed.CERCANIAS, file) }.exceptionOrNull()

        assertTrue("$error", error is UnusableFeedException)
        assertFalse(file.exists())
    }

    @Test
    fun `an update during the export does not leave an incomplete file`() = runBlocking {
        lateinit var update: Thread
        val updated = databaseWithQueryListener { sql, database ->
            // The export has copied nothing yet, and already knows which snapshot it copies.
            if (sql.startsWith("SELECT rowid") && "FROM ${snapshotTables.first().name} " in sql) {
                update = thread { runBlocking { database.import() } }
                // An update that has to wait for the export does not end in this time.
                update.join(1_000)
            }
        }
        updated.import()

        importer(updated).exportSnapshot(TransitFeed.CERCANIAS, file)
        importer(otherPhone).importSnapshot(TransitFeed.CERCANIAS, file, manifest)
        update.join()

        assertTrue(updated.rows().getValue("trips").isNotEmpty())
        assertEquals(updated.rows(), otherPhone.rows())
        updated.close()
    }

    /** There is only one real format, so the older ones are invented: the current one, before two changes. */
    @Test
    fun `an old snapshot gets the new tables and keeps its rows`() = runBlocking {
        phone.import()
        importer(phone).exportSnapshot(TransitFeed.CERCANIAS, file)
        open(file).use { database ->
            database.execSQL("ALTER TABLE stops DROP COLUMN isWheelchairAccessible")
            database.execSQL("ALTER TABLE shapes RENAME TO paths")
        }
        val format = SnapshotFormat(
            version = SNAPSHOT_FORMAT + 2,
            migrations = listOf(
                SnapshotMigration(SNAPSHOT_FORMAT + 1, listOf("ALTER TABLE paths RENAME TO shapes")),
                SnapshotMigration(
                    SNAPSHOT_FORMAT,
                    listOf(
                        "ALTER TABLE stops ADD COLUMN isWheelchairAccessible INTEGER",
                        "UPDATE stops SET isWheelchairAccessible = 1 WHERE name = 'Atocha'",
                    ),
                ),
            ),
        )

        migrateSnapshot(file, format)

        open(file).use { database ->
            assertEquals(format.version, database.version)
            assertEquals(
                listOf("Atocha"),
                database.column("SELECT name FROM stops WHERE isWheelchairAccessible = 1"),
            )
            // The app reads only its own version of the tables, which the file has again.
            database.version = SNAPSHOT_FORMAT
        }
        importer(otherPhone).importSnapshot(TransitFeed.CERCANIAS, file, manifest)
        assertEquals(phone.rows().filterKeys { it != "stops" }, otherPhone.rows().filterKeys { it != "stops" })
        assertEquals(3, otherPhone.rows().getValue("stops").size)
    }

    @Test
    fun `a migration that fails leaves the file as it was`() = runBlocking {
        phone.import()
        importer(phone).exportSnapshot(TransitFeed.CERCANIAS, file)
        val broken = SnapshotFormat(
            version = SNAPSHOT_FORMAT + 1,
            migrations = listOf(SnapshotMigration(SNAPSHOT_FORMAT, listOf("DELETE FROM trips", "NOT SQL"))),
        )

        assertTrue(runCatching { migrateSnapshot(file, broken) }.isFailure)

        open(file).use { database ->
            assertEquals(SNAPSHOT_FORMAT, database.version)
            assertEquals(listOf("4"), database.column("SELECT COUNT(*) FROM trips"))
        }
    }

    @Test
    fun `a format that is newer, or that nobody knows, is rejected`() {
        val format = SnapshotFormat(version = 3, migrations = listOf(SnapshotMigration(2, listOf("SELECT 1"))))

        assertEquals(emptyList<String>(), format.statementsFrom(3))
        assertEquals(listOf("SELECT 1"), format.statementsFrom(2))
        assertThrows(UnusableFeedException::class.java) { format.statementsFrom(1) }
        assertThrows(UnusableFeedException::class.java) { format.statementsFrom(4) }
    }

    /** If this fails, a table of the app changed and SnapshotFormat.kt did not. */
    @Test
    fun `the files have the same columns as the cache`() {
        snapshotTables.forEach { table ->
            val columns = phone.query("SELECT * FROM ${table.name}", null).use { it.columnNames.toList() }
            assertEquals(table.name, columns, table.columns)
        }
    }

    private val manifest = SnapshotManifest(
        file = "cercanias.db.gz",
        sha256 = "",
        publishedAt = clock.now,
        firstDay = LocalDate(2026, 12, 1),
        lastDay = LocalDate(2027, 1, 21),
        source = SnapshotSource("", null, "", "", "", "", ""),
    )

    /** Calls [onQuery] before each query, in its thread. */
    private fun databaseWithQueryListener(onQuery: (sql: String, TransitDatabase) -> Unit): TransitDatabase {
        lateinit var database: TransitDatabase
        database = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            TransitDatabase::class.java,
        ).allowMainThreadQueries().setQueryCallback({ sql, _ -> onQuery(sql, database) }, Runnable::run).build()
        return database
    }

    private fun importer(database: TransitDatabase) = FeedImporter(database, clock, Dispatchers.IO)

    private fun open(file: File) =
        SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READWRITE)

    private fun SQLiteDatabase.column(sql: String): List<String> = rawQuery(sql, null).use { cursor ->
        buildList { while (cursor.moveToNext()) add(cursor.getString(0)) }
    }

    /** Every value of the tables, with the keys as if the snapshot was the first one. */
    private suspend fun TransitDatabase.rows(): Map<String, List<List<String?>>> {
        val firstKey = SnapshotKeys(checkNotNull(feedDao().find(TransportMode.CERCANIAS)).snapshotId).all.first
        return snapshotTables.associate { table ->
            table.name to query("SELECT * FROM ${table.name} ORDER BY 1, 2", null).use { cursor ->
                buildList {
                    while (cursor.moveToNext()) {
                        add(
                            table.columns.mapIndexed { index, column ->
                                val value = cursor.getString(index)
                                if (table.hasKeys(column)) value?.let { "${it.toLong() - firstKey}" } else value
                            },
                        )
                    }
                }
            }
        }
    }
}
