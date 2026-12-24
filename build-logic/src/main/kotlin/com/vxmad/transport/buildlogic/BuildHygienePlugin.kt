package com.vxmad.transport.buildlogic

import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.provider.Provider
import org.gradle.kotlin.dsl.create
import org.gradle.kotlin.dsl.of
import org.gradle.kotlin.dsl.register

/** For `:app`: the version from Git tags, the build keys, and a release build that rejects committed secrets. */
class BuildHygienePlugin : Plugin<Project> {
    override fun apply(target: Project) {
        val root = target.rootProject.layout.projectDirectory

        val appVersion = target.providers.of(GitVersionSource::class) {
            parameters.repository.set(root)
        }
        val buildKeys = target.providers.fileContents(root.file(BuildKeys.FILE_NAME)).asText
            .orElse("")
            .map(::BuildKeys)
        target.extensions.create<BuildHygieneExtension>("buildHygiene", appVersion, buildKeys)

        val checkCommittedSecrets = target.tasks.register<CheckCommittedSecretsTask>("checkCommittedSecrets") {
            group = "verification"
            description = "Fails if a file tracked by Git holds a secret."
            repository.set(root)
        }
        target.tasks.configureEach {
            if (name == "preReleaseBuild") dependsOn(checkCommittedSecrets)
        }
    }
}

abstract class BuildHygieneExtension(
    val appVersion: Provider<AppVersion>,
    private val buildKeys: Provider<BuildKeys>,
) {
    /** The key `<buildType>.<name>` of `secrets.properties`, as a string literal for `BuildConfig`. */
    fun keyLiteral(buildType: String, name: String): Provider<String> =
        buildKeys.map { keys ->
            val escaped = keys.get(buildType, name).replace("\\", "\\\\").replace("\"", "\\\"")
            "\"$escaped\""
        }
}
