package com.vxmad.transport.core.data.di

import com.vxmad.transport.core.common.TransportMode
import com.vxmad.transport.core.data.TransportModeRepository
import org.junit.Assert.assertEquals
import org.junit.Test
import org.koin.dsl.koinApplication

class DataModuleTest {
    @Test
    fun `the module provides a repository with every mode`() {
        val koin = koinApplication { modules(dataModule) }.koin

        assertEquals(TransportMode.entries, koin.get<TransportModeRepository>().modes)
    }
}
