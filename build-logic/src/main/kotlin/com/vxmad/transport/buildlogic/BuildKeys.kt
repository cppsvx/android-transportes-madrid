package com.vxmad.transport.buildlogic

import java.util.Properties

/** The keys in [FILE_NAME], named `<buildType>.<NAME>` so debug and release never share one by accident. */
class BuildKeys(fileText: String) {
    private val properties = Properties().apply { load(fileText.reader()) }

    // Trimmed because Properties keeps trailing spaces, which would hide the value from SecretScanner.
    private val valuesByName = properties.stringPropertyNames().associateWith { properties.getProperty(it).trim() }

    /** Every value in the file, whatever its name. */
    val values: Set<String> = valuesByName.values.toSet()

    /** A missing key is an empty string in every build type except release, where it is an error. */
    fun get(buildType: String, name: String): String {
        val property = "$buildType.$name"
        val value = valuesByName[property].orEmpty()
        require(value.isNotBlank() || buildType != "release") { "Add '$property' to $FILE_NAME" }
        return value
    }

    companion object {
        /** In the root folder of the project; ignored by Git. */
        const val FILE_NAME = "secrets.properties"
    }
}
