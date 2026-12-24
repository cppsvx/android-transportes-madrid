package com.vxmad.transport.di

import androidx.lifecycle.ViewModel
import com.vxmad.transport.TransportModesViewModel
import com.vxmad.transport.core.common.TransportMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.koin.core.module.Module
import org.koin.core.module.dsl.viewModel
import org.koin.core.qualifier.named
import org.koin.dsl.koinApplication
import org.koin.dsl.module

class DiHealthCheckTest {
    private class ClearableViewModel : ViewModel() {
        var isCleared = false
            private set

        override fun onCleared() {
            isCleared = true
        }
    }

    private class Dependency
    private class Consumer(val dependency: Dependency)
    private class CycleA(val b: CycleB)
    private class CycleB(val a: CycleA)

    private fun report(module: Module) =
        resolveAllBindings(koinApplication { modules(module) }.koin)

    @Test
    fun `every binding of the app resolves`() {
        val report = report(appModule)

        assertEquals(emptyMap<String, Throwable>(), report.failures)
        assertTrue(report.bindingCount > 0)
    }

    @Test
    fun `the repository is injected into the ViewModel`() {
        val koin = koinApplication { modules(appModule) }.koin

        assertEquals(TransportMode.entries, koin.get<TransportModesViewModel>().modes)
    }

    @Test
    fun `the ViewModels it creates are cleared`() {
        val created = mutableListOf<ClearableViewModel>()
        val report = report(module { viewModel { ClearableViewModel().also(created::add) } })

        assertEquals(emptyMap<String, Throwable>(), report.failures)
        assertTrue(created.single().isCleared)
    }

    @Test
    fun `a missing dependency is reported`() {
        val report = report(module { factory { Consumer(get()) } })

        assertEquals(1, report.failures.size)
        assertTrue(report.failures.keys.single().contains("Consumer"))
    }

    @Test
    fun `a dependency cycle is reported`() {
        val report = report(
            module {
                factory { CycleA(get()) }
                factory { CycleB(get()) }
            },
        )

        assertEquals(2, report.failures.size)
    }

    @Test
    fun `scoped bindings are checked too`() {
        val report = report(
            module {
                scope(named("screen")) {
                    scoped { Dependency() }
                    scoped { Consumer(get()) }
                    scoped { CycleA(get()) }
                }
            },
        )

        assertEquals(3, report.bindingCount)
        assertTrue(report.failures.keys.single().contains("CycleA"))
    }
}
