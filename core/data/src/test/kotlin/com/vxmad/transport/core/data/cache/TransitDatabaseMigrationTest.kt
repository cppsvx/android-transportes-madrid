package com.vxmad.transport.core.data.cache

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import com.vxmad.transport.core.common.TransportMode
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File

private const val SCHEMAS = "schemas/com.vxmad.transport.core.data.cache.TransitDatabase"

@RunWith(RobolectricTestRunner::class)
class TransitDatabaseMigrationTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Test
    fun `the data of the version 1 is still there, as that of the first reader`() = runBlocking {
        createOldDatabase(version = 1) {
            execSQL(
                "INSERT INTO feeds (mode, snapshotId, updatedAt, etag, hasLastUpdateFailed) " +
                    "VALUES ('METRO', 7, 1000, 'v1', 0)",
            )
        }

        val database = TransitDatabase.open(context)
        val feed = database.feedDao().find(TransportMode.METRO)
        database.close()

        assertEquals(FeedEntity(TransportMode.METRO, 7, updatedAt = 1000, etag = "v1", readerVersion = 1), feed)
    }

    /** With the tables that Room exported for that version. */
    private fun createOldDatabase(version: Int, fill: SQLiteDatabase.() -> Unit) {
        val schema = JSONObject(File("$SCHEMAS/$version.json").readText()).getJSONObject("database")
        val file = File(context.noBackupFilesDir, TransitDatabase.FILE_NAME)
        SQLiteDatabase.openOrCreateDatabase(file, null).use { database ->
            schema.getJSONArray("entities").objects().forEach { table ->
                val statements = listOf(table) + table.optJSONArray("indices")?.objects().orEmpty()
                statements.forEach {
                    database.execSQL(it.getString("createSql").replace("\${TABLE_NAME}", table.getString("tableName")))
                }
            }
            val setup = schema.getJSONArray("setupQueries")
            repeat(setup.length()) { database.execSQL(setup.getString(it)) }
            database.fill()
            database.version = version
        }
    }

    private fun JSONArray.objects(): List<JSONObject> = List(length()) { getJSONObject(it) }
}
