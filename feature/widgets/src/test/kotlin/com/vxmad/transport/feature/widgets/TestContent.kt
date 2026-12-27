package com.vxmad.transport.feature.widgets

import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

/** 12:37 in Madrid. */
internal val testNow = Instant.parse("2026-12-24T11:37:00Z")

internal fun testContent(
    source: WidgetSource = WidgetSource.REAL_TIME,
    lines: List<WidgetLine> = listOf(testLine("C1", "Aeropuerto T4", 3, 33)),
) = WidgetContent(stopId = "18000", stopName = "Atocha", source = source, updatedAt = testNow, lines = lines)

/** [minutes] are from [testNow]. */
internal fun testLine(name: String, destination: String, vararg minutes: Int) =
    WidgetLine(name, destination = destination, times = minutes.map { WidgetTime(testNow + it.minutes) })
