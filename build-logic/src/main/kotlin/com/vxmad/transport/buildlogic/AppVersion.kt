package com.vxmad.transport.buildlogic

import java.io.Serializable

private const val MAX_PART = 99
private const val MINOR_WEIGHT = 100
private const val MAJOR_WEIGHT = 10_000

/** The `versionCode` and `versionName` of the app. */
data class AppVersion(val code: Int, val name: String) : Serializable {
    companion object {
        private const val serialVersionUID = 1L

        private val describedTag = Regex("""v(\d+)\.(\d+)\.(\d+)-(\d+)-g([0-9a-f]+)""")
        private val commitOnly = Regex("[0-9a-f]+")

        /** Used when there is no version tag yet, or no Git repository. */
        val UNTAGGED = AppVersion(code = 1, name = "0.0.0")

        /**
         * Reads the output of `git describe --tags --long --always`.
         *
         * Tag `v1.2.3` gives code 10203 and name `1.2.3`. Commits after the tag keep the code and
         * add their distance and hash to the name: `1.2.3-4-gabc1234`.
         */
        fun fromGitDescribe(description: String): AppVersion {
            if (commitOnly.matches(description)) return UNTAGGED.copy(name = "${UNTAGGED.name}-g$description")

            val match = requireNotNull(describedTag.matchEntire(description)) {
                "Version tags must look like v1.2.3, but Git describes this commit as '$description'"
            }
            val (major, minor, patch, distance, hash) = match.destructured
            require(minor.toInt() <= MAX_PART && patch.toInt() <= MAX_PART) {
                "Minor and patch versions go up to $MAX_PART, or version codes would collide: '$description'"
            }

            val code = major.toInt() * MAJOR_WEIGHT + minor.toInt() * MINOR_WEIGHT + patch.toInt()
            val release = "$major.$minor.$patch"
            return AppVersion(
                code = code.coerceAtLeast(UNTAGGED.code),
                name = if (distance == "0") release else "$release-$distance-g$hash",
            )
        }
    }
}
