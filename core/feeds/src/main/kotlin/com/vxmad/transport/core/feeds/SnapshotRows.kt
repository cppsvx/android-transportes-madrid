package com.vxmad.transport.core.feeds

/** Where the rows of a snapshot are written: the database of the app, or a file to publish. The calls block. */
interface SnapshotRows {
    fun insertRoutes(routes: List<RouteEntity>)

    fun insertStops(stops: List<StopEntity>)

    fun insertServices(services: List<ServiceEntity>)

    fun insertServiceExceptions(exceptions: List<ServiceExceptionEntity>)

    fun insertPatternStops(stops: List<PatternStopEntity>)

    fun insertTrips(trips: List<TripEntity>)

    fun insertShapes(shapes: List<ShapeEntity>)
}
