package com.vxmad.transport.di

import android.util.Log
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.CreationExtras
import com.vxmad.transport.core.common.Route
import com.vxmad.transport.core.common.RouteRef
import com.vxmad.transport.core.common.Stop
import com.vxmad.transport.core.common.StopRef
import com.vxmad.transport.core.common.TransportMode
import com.vxmad.transport.core.common.planner.Itinerary
import com.vxmad.transport.core.common.planner.ItineraryLeg
import com.vxmad.transport.core.common.planner.StopCall
import com.vxmad.transport.feature.city.fares.FaresStart
import com.vxmad.transport.transit.kit.timetable.TimetableRef
import org.koin.core.Koin
import org.koin.core.annotation.KoinInternalApi
import org.koin.core.definition.BeanDefinition
import org.koin.core.parameter.ParametersDefinition
import org.koin.core.parameter.parametersOf
import kotlin.reflect.KClass
import kotlin.reflect.cast
import kotlin.time.Instant

private const val TAG = "DiHealth"

/**
 * An example of each parameter that a screen or Android gives to a ViewModel. Koin finds them by type, so a
 * binding whose parameters are not here is reported as broken.
 */
private val sampleParameters: ParametersDefinition = {
    val stop = StopRef(TransportMode.CERCANIAS, "18000")
    val route = RouteRef(TransportMode.CERCANIAS, "10T0001C1")
    val timetable = TimetableRef(route, directionId = 0, stop.id)
    val ride = sampleRide(stop, route)
    val fares = FaresStart(TransportMode.METRO)
    parametersOf(stop.mode, stop, route, timetable, ride, Itinerary(listOf(ride)), fares, SavedStateHandle())
}

private fun sampleRide(stop: StopRef, route: RouteRef): ItineraryLeg.Ride {
    val place = Stop(stop.mode, stop.id, null, "", null, latitude = 0.0, longitude = 0.0, null)
    val call = StopCall(place, arrival = Instant.DISTANT_FUTURE, departure = Instant.DISTANT_FUTURE, sequence = null)
    return ItineraryLeg.Ride(
        route = Route(route.mode, route.id, shortName = null, longName = null, colour = null, textColour = null),
        destination = null,
        directionId = null,
        calls = listOf(call, call),
        trip = null,
    )
}

/** Outcome of [resolveAllBindings]: how many bindings were tried, and why the broken ones failed. */
class DiHealthReport(val bindingCount: Int, val failures: Map<String, Throwable>)

/**
 * Crashes at startup, listing every broken binding, instead of later on the screen that needs it.
 *
 * Koin has no compile-time validation (docs/DECISIONS.md, D2).
 */
fun checkDiHealth(koin: Koin) {
    val report = resolveAllBindings(koin)
    report.failures.forEach { (binding, error) -> Log.e(TAG, "Cannot resolve $binding", error) }
    check(report.failures.isEmpty()) {
        "DI health check failed for: ${report.failures.keys.joinToString()}"
    }
    Log.i(TAG, "DI health check passed: ${report.bindingCount} bindings resolved")
}

/**
 * Creates an instance of every binding declared in [koin], with the [sampleParameters].
 */
@OptIn(KoinInternalApi::class)
fun resolveAllBindings(koin: Koin): DiHealthReport {
    // A binding with several types is registered once per type.
    val definitions = koin.instanceRegistry.instances.values.map { it.beanDefinition }.distinct()
    val failures = buildMap {
        definitions.forEach { definition ->
            // Throwable, not Exception: a dependency cycle ends in a StackOverflowError.
            runCatching { koin.resolve(definition) }
                .onFailure { error -> put(definition.toString(), error) }
        }
    }
    return DiHealthReport(definitions.size, failures)
}

@OptIn(KoinInternalApi::class)
private fun Koin.resolve(definition: BeanDefinition<*>) {
    val rootScope = scopeRegistry.rootScope
    if (definition.scopeQualifier == rootScope.scopeQualifier) {
        val instance = rootScope.get<Any>(definition.primaryType, definition.qualifier, sampleParameters)
        if (instance is ViewModel) instance.clear()
        return
    }
    val temporaryScope = createScope("di-health-check", definition.scopeQualifier)
    try {
        val instance = temporaryScope.get<Any>(definition.primaryType, definition.qualifier, sampleParameters)
        if (instance is ViewModel) instance.clear()
    } finally {
        temporaryScope.close()
    }
}

/** Cancels any work the ViewModel started, since no screen owns this instance. */
private fun ViewModel.clear() {
    val viewModel = this
    val factory = object : ViewModelProvider.Factory {
        override fun <T : ViewModel> create(modelClass: KClass<T>, extras: CreationExtras): T =
            modelClass.cast(viewModel)
    }
    val store = ViewModelStore()
    ViewModelProvider.create(store, factory)["di-health-check", viewModel::class]
    store.clear()
}
