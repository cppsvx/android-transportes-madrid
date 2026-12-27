package com.vxmad.transport.core.feeds

/**
 * The version of the tables in the snapshot files. Each one is published in its own place, so old apps keep
 * working. To change the tables, see D18 in docs/DECISIONS.md.
 */
const val SNAPSHOT_FORMAT = 1

/** A table of a snapshot file. Each of the [definitions] is a column in SQL. The first one is the key of its rows. */
class SnapshotTable(val name: String, private vararg val definitions: String) {
    val columns: List<String> = definitions.map { it.substringBefore(' ') }
    val createStatement: String get() = "CREATE TABLE $name (${definitions.joinToString()})"

    /** Whether a column has keys of the snapshot (see [SnapshotKeys]), which are other ones in each database. */
    fun hasKeys(column: String) = column == "key" || column.endsWith("Key")
}

/** The same tables as in the app, without indices: the app makes its own when it copies the rows. */
val snapshotTables: List<SnapshotTable> = listOf(
    SnapshotTable(
        "routes",
        "key INTEGER PRIMARY KEY NOT NULL",
        "routeId TEXT NOT NULL",
        "shortName TEXT",
        "longName TEXT",
        "colour INTEGER",
        "textColour INTEGER",
    ),
    SnapshotTable(
        "stops",
        "key INTEGER PRIMARY KEY NOT NULL",
        "stopId TEXT NOT NULL",
        "code TEXT",
        "name TEXT NOT NULL",
        "description TEXT",
        "latitude REAL NOT NULL",
        "longitude REAL NOT NULL",
        "parentKey INTEGER",
        "isWheelchairAccessible INTEGER",
    ),
    SnapshotTable(
        "services",
        "key INTEGER PRIMARY KEY NOT NULL",
        "daysOfWeek INTEGER NOT NULL",
        "firstDay INTEGER NOT NULL",
        "lastDay INTEGER NOT NULL",
    ),
    SnapshotTable(
        "service_exceptions",
        "serviceKey INTEGER NOT NULL",
        "day INTEGER NOT NULL",
        "isAdded INTEGER NOT NULL",
    ),
    SnapshotTable(
        "pattern_stops",
        "key INTEGER PRIMARY KEY NOT NULL",
        "patternKey INTEGER NOT NULL",
        "sequence INTEGER NOT NULL",
        "stopKey INTEGER NOT NULL",
        "arrivalOffset INTEGER",
        "departureOffset INTEGER",
        "isBoardable INTEGER NOT NULL",
    ),
    SnapshotTable(
        "trips",
        "key INTEGER PRIMARY KEY NOT NULL",
        "tripId TEXT NOT NULL",
        "routeKey INTEGER NOT NULL",
        "serviceKey INTEGER NOT NULL",
        "patternKey INTEGER NOT NULL",
        "lastStopKey INTEGER NOT NULL",
        "shapeKey INTEGER",
        "headsign TEXT",
        "directionId INTEGER",
        "startTime INTEGER NOT NULL",
    ),
    SnapshotTable("shapes", "key INTEGER PRIMARY KEY NOT NULL", "points TEXT NOT NULL"),
)

/** The SQL that takes a snapshot of the format [from] to the next one. */
class SnapshotMigration(val from: Int, val statements: List<String>)

/** A format, and how to reach it from the older ones. */
class SnapshotFormat(val version: Int, private val migrations: List<SnapshotMigration>) {
    /**
     * What to run, in order, on a snapshot of the format [oldVersion]. Throws an [UnusableFeedException] if it
     * cannot reach this one, for example because it is newer.
     */
    fun statementsFrom(oldVersion: Int): List<String> {
        if (oldVersion > version) throw UnusableFeedException("Snapshot format $oldVersion is newer than $version")
        return (oldVersion until version).flatMap { step ->
            migrations.find { it.from == step }?.statements
                ?: throw UnusableFeedException("Unknown snapshot format $oldVersion")
        }
    }

    companion object {
        /** The one of this app. There is only one format so far, so there are no migrations. */
        val current = SnapshotFormat(SNAPSHOT_FORMAT, migrations = emptyList())
    }
}
