package com.vxmad.transport.core.map

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import org.maplibre.android.MapLibre
import org.maplibre.android.offline.OfflineManager
import java.io.IOException
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** The parts of the background map that the library keeps on the phone, to show them without a connection. */
class MapCache(private val context: Context) {
    /** Throws an [IOException] if it cannot delete them. */
    suspend fun clear() = withContext(Dispatchers.Main) {
        MapLibre.getInstance(context)
        suspendCancellableCoroutine { continuation ->
            val callback = object : OfflineManager.FileSourceCallback {
                override fun onSuccess() = continuation.resume(Unit)

                override fun onError(message: String) =
                    continuation.resumeWithException(IOException("Cannot clear the map: $message"))
            }
            OfflineManager.getInstance(context).clearAmbientCache(callback)
        }
    }
}
