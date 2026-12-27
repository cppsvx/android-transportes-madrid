package com.vxmad.transport.tools.snapshots

import com.vxmad.transport.core.feeds.PatternStopEntity
import com.vxmad.transport.core.feeds.RouteEntity
import com.vxmad.transport.core.feeds.SNAPSHOT_FORMAT
import com.vxmad.transport.core.feeds.ServiceEntity
import com.vxmad.transport.core.feeds.ServiceExceptionEntity
import com.vxmad.transport.core.feeds.ShapeEntity
import com.vxmad.transport.core.feeds.SnapshotRows
import com.vxmad.transport.core.feeds.StopEntity
import com.vxmad.transport.core.feeds.TripEntity
import com.vxmad.transport.core.feeds.snapshotTables
import java.io.File
import java.sql.Connection
import java.sql.DriverManager

/** A new SQLite file for a snapshot. It has no rows until [commit]. */
internal class SqliteSnapshot(file: File) :
    SnapshotRows,
    AutoCloseable {
    private val connection: Connection = DriverManager.getConnection("jdbc:sqlite:${file.path}")

    init {
        connection.autoCommit = false
        connection.createStatement().use { statement ->
            snapshotTables.forEach { statement.executeUpdate(it.createStatement) }
            statement.executeUpdate("PRAGMA user_version = $SNAPSHOT_FORMAT")
        }
    }

    override fun insertRoutes(routes: List<RouteEntity>) = insert("routes", routes) {
        listOf(it.key, it.routeId, it.shortName, it.longName, it.colour, it.textColour)
    }

    override fun insertStops(stops: List<StopEntity>) = insert("stops", stops) {
        listOf(
            it.key,
            it.stopId,
            it.code,
            it.name,
            it.description,
            it.latitude,
            it.longitude,
            it.parentKey,
            it.isWheelchairAccessible,
        )
    }

    override fun insertServices(services: List<ServiceEntity>) = insert("services", services) {
        listOf(it.key, it.daysOfWeek, it.firstDay, it.lastDay)
    }

    override fun insertServiceExceptions(exceptions: List<ServiceExceptionEntity>) =
        insert("service_exceptions", exceptions) { listOf(it.serviceKey, it.day, it.isAdded) }

    override fun insertPatternStops(stops: List<PatternStopEntity>) = insert("pattern_stops", stops) {
        listOf(it.key, it.patternKey, it.sequence, it.stopKey, it.arrivalOffset, it.departureOffset, it.isBoardable)
    }

    override fun insertTrips(trips: List<TripEntity>) = insert("trips", trips) {
        listOf(
            it.key,
            it.tripId,
            it.routeKey,
            it.serviceKey,
            it.patternKey,
            it.lastStopKey,
            it.shapeKey,
            it.headsign,
            it.directionId,
            it.startTime,
        )
    }

    override fun insertShapes(shapes: List<ShapeEntity>) = insert("shapes", shapes) { listOf(it.key, it.points) }

    fun commit() = connection.commit()

    override fun close() = connection.close()

    /** [values] gives the columns in the order of [snapshotTables]. */
    private fun <T> insert(table: String, rows: List<T>, values: (T) -> List<Any?>) {
        if (rows.isEmpty()) return
        val places = values(rows.first()).joinToString { "?" }
        connection.prepareStatement("INSERT INTO $table VALUES ($places)").use { statement ->
            rows.forEach { row ->
                values(row).forEachIndexed { index, value -> statement.setObject(index + 1, value) }
                statement.addBatch()
            }
            statement.executeBatch()
        }
    }
}
