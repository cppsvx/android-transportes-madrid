package com.vxmad.transport.core.data.feed

import androidx.test.platform.app.InstrumentationRegistry
import com.vxmad.transport.core.network.FileDownloader
import com.vxmad.transport.core.network.FileVersion
import com.vxmad.transport.core.network.HttpFileDownloader
import com.vxmad.transport.core.network.HttpTextFetcher
import com.vxmad.transport.core.network.TextFetcher
import com.vxmad.transport.core.network.snapshot.SnapshotClient
import java.io.File

/**
 * Reads the published snapshots, as the app does. Before publishing them, it can read those of
 * `./gradlew :tools:snapshots:run` instead: copy them to a folder of the phone, and give it in the
 * instrumentation argument `snapshots`.
 */
internal fun testSnapshotClient(): SnapshotClient {
    val localDirectory = InstrumentationRegistry.getArguments().getString("snapshots")
        ?: return SnapshotClient(HttpTextFetcher(), HttpFileDownloader(), SNAPSHOTS_URL)
    val copyingDownloader = FileDownloader { url, target, _, _ ->
        File(url).copyTo(target, overwrite = true)
        FileVersion(null, null)
    }
    return SnapshotClient(TextFetcher { File(it).readText() }, copyingDownloader, localDirectory)
}
