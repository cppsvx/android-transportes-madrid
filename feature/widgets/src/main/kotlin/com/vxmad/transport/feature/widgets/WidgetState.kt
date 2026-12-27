package com.vxmad.transport.feature.widgets

import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

// Glance keeps a small file for each widget, and deletes it with the widget.

private val stopKey = stringPreferencesKey("stop")
private val contentKey = stringPreferencesKey("content")

/** The stop that the user chose for the widget. Null until they choose one. */
internal val Preferences.stopId: String?
    get() = this[stopKey]

/** Null until the first refresh, or if another version of the app saved it in another way. */
internal val Preferences.content: WidgetContent?
    get() = this[contentKey]?.let { text ->
        try {
            Json.decodeFromString<WidgetContent>(text)
        } catch (_: SerializationException) {
            null
        }
    }

/** What was saved is of another stop, so it goes away. */
internal fun MutablePreferences.chooseStop(stopId: String) {
    this[stopKey] = stopId
    remove(contentKey)
}

/** Nothing happens if the user chose another stop while [content] was being read. */
internal fun MutablePreferences.save(content: WidgetContent) {
    if (content.stopId == stopId) this[contentKey] = Json.encodeToString(content)
}
