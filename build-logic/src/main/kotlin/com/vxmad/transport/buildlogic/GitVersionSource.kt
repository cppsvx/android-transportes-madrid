package com.vxmad.transport.buildlogic

import org.gradle.api.file.DirectoryProperty
import org.gradle.api.provider.ValueSource
import org.gradle.api.provider.ValueSourceParameters
import org.gradle.process.ExecOperations
import java.io.ByteArrayOutputStream
import javax.inject.Inject

/** Reads the app version from the nearest `vX.Y.Z` tag. Tags with a suffix (`v1.0.0-rc1`) are ignored. */
abstract class GitVersionSource : ValueSource<AppVersion, GitVersionSource.Parameters> {
    interface Parameters : ValueSourceParameters {
        val repository: DirectoryProperty
    }

    @get:Inject
    abstract val execOperations: ExecOperations

    override fun obtain(): AppVersion {
        val output = ByteArrayOutputStream()
        val result = execOperations.exec {
            workingDir(parameters.repository)
            commandLine(
                "git", "describe", "--tags", "--long", "--always",
                "--match", "v[0-9]*", "--exclude", "*-*",
            )
            standardOutput = output
            isIgnoreExitValue = true
        }
        return if (result.exitValue == 0) {
            AppVersion.fromGitDescribe(output.toString(Charsets.UTF_8).trim())
        } else {
            AppVersion.UNTAGGED
        }
    }
}
