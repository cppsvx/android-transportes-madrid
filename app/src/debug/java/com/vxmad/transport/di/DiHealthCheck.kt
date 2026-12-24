package com.vxmad.transport.di

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.CreationExtras
import org.koin.core.Koin
import org.koin.core.annotation.KoinInternalApi
import org.koin.core.definition.BeanDefinition
import kotlin.reflect.KClass
import kotlin.reflect.cast

private const val TAG = "DiHealth"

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
 * Creates an instance of every binding declared in [koin].
 *
 * No parameters are supplied, so a binding that needs runtime parameters is reported as broken.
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
        val instance = rootScope.get<Any>(definition.primaryType, definition.qualifier)
        if (instance is ViewModel) instance.clear()
        return
    }
    val temporaryScope = createScope("di-health-check", definition.scopeQualifier)
    try {
        val instance = temporaryScope.get<Any>(definition.primaryType, definition.qualifier)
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
