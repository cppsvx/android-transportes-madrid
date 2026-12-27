package com.vxmad.transport.feature.widgets

import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

// Glance keeps a small file for each widget, and deletes it with the widget.

private val contentKey = stringPreferencesKey("content")

/** Null until the first refresh, or if another version of the app saved it in another way. */
internal val Preferences.content: WidgetContent?
    get() = this[contentKey]?.let { text ->
        try {
            Json.decodeFromString<WidgetContent>(text)
        } catch (_: SerializationException) {
            null
        }
    }

internal fun MutablePreferences.save(content: WidgetContent) {
    this[contentKey] = Json.encodeToString(content)
}
