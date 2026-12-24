package com.vxmad.transport.di

import org.koin.core.Koin

/** Does nothing: the real check exists only in the debug source set. */
@Suppress("UNUSED_PARAMETER")
fun checkDiHealth(koin: Koin) = Unit
