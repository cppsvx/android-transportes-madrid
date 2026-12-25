package com.vxmad.transport.buildlogic

import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.tasks.Internal
import org.gradle.api.tasks.TaskAction
import org.gradle.process.ExecOperations
import org.gradle.work.DisableCachingByDefault
import java.io.ByteArrayOutputStream
import javax.inject.Inject

/**
 * Fails if a file tracked by Git holds a secret. It has no outputs, so it runs every time.
 *
 * It reads the current files, not the history: a secret that was committed and then deleted is not
 * found, and has to be revoked anyway.
 */
@DisableCachingByDefault(because = "The result depends on the Git index")
abstract class CheckCommittedSecretsTask : DefaultTask() {
    @get:Internal
    abstract val repository: DirectoryProperty

    @get:Inject
    abstract val execOperations: ExecOperations

    @TaskAction
    fun check() {
        val root = repository.get().asFile
        val keysFile = root.resolve(BuildKeys.FILE_NAME)
        val knownSecrets = if (keysFile.isFile) BuildKeys(keysFile.readBytes().decodeText()).values else emptySet()
        val scanner = SecretScanner(knownSecrets)

        val problems = trackedFiles().flatMap { path ->
            val file = root.resolve(path)
            val content = if (file.isFile) scanner.checkContent(path, file.readBytes().decodeText()) else emptyList()
            listOfNotNull(scanner.checkName(path)) + content
        }
        if (problems.isNotEmpty()) {
            throw GradleException(
                "Secrets found in files tracked by Git. Remove them, and revoke any that were pushed:\n" +
                    problems.joinToString("\n") { "  $it" },
            )
        }
    }

    private fun trackedFiles(): List<String> {
        val output = ByteArrayOutputStream()
        execOperations.exec {
            workingDir(repository)
            commandLine("git", "ls-files", "-z")
            standardOutput = output
        }
        return output.toString(Charsets.UTF_8).split('\u0000').filter(String::isNotEmpty)
    }
}
