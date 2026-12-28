package com.vxmad.transport.feature.city.weather

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vxmad.transport.core.common.GeoPoint
import com.vxmad.transport.core.common.weather.WeatherState
import com.vxmad.transport.core.data.WeatherRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val STOP_TIMEOUT_MILLIS = 5_000L

class WeatherViewModel(private val repository: WeatherRepository) : ViewModel() {
    private val isRetrying = MutableStateFlow(false)

    internal val state: StateFlow<WeatherState> = combine(repository.weather, isRetrying) { weather, isRetrying ->
        // Without it, a retry that fails would look like a button that does nothing.
        if (isRetrying && weather is WeatherState.Unavailable) WeatherState.Loading(weather.town) else weather
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), WeatherState.Loading(town = null))

    fun lookFrom(place: GeoPoint) {
        viewModelScope.launch { repository.lookFrom(place) }
    }

    fun lookAtMadrid() {
        viewModelScope.launch { repository.lookAtMadrid() }
    }

    fun retry() {
        // A second request would only wait for the first one.
        if (!isRetrying.compareAndSet(expect = false, update = true)) return
        viewModelScope.launch {
            try {
                repository.refresh()
            } finally {
                isRetrying.value = false
            }
        }
    }
}
