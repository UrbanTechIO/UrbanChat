/*
 * UrbanChat extras: chats put away from the chat list without leaving them.
 */

package io.element.android.libraries.urbanextras.archive

import android.content.Context
import io.element.android.libraries.urbanextras.store.JsonFileStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * The chats the person archived. An archived chat is hidden from the chat list and shown in the Archived chats screen
 * instead. It comes back to the list by itself when something new arrives that would notify (see the chat list).
 * Kept on this phone only.
 */
class ArchivedChats private constructor(context: Context) {
    private val store = JsonFileStore(context, "archived_chats.json")
    private val _roomIds = MutableStateFlow(load())

    /** The ids of the archived chats. */
    val roomIds: StateFlow<Set<String>> = _roomIds

    private fun load(): Set<String> = store.readObject().keys().asSequence().toSet()

    @Synchronized
    fun archive(roomId: String) {
        val obj = store.readObject()
        obj.put(roomId, System.currentTimeMillis())
        store.writeObject(obj)
        _roomIds.value = load()
    }

    @Synchronized
    fun unarchive(roomId: String) {
        val obj = store.readObject()
        if (obj.remove(roomId) != null) store.writeObject(obj)
        _roomIds.value = load()
    }

    companion object {
        @Volatile
        private var instance: ArchivedChats? = null

        fun get(context: Context): ArchivedChats = instance ?: synchronized(this) {
            instance ?: ArchivedChats(context.applicationContext).also { instance = it }
        }
    }
}
