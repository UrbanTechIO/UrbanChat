/*
 * UrbanChat extras.
 */

package io.element.android.libraries.core.silent

/**
 * A message sent silently ends with this invisible marker. Matrix has no way to say "do not notify", so UrbanChat on the
 * other phone looks for it and shows the notification without sound or vibration. Other Matrix apps just show the message
 * and notify as usual.
 */
object SilentMessageMarker {
    /** Three invisible characters: an invisible separator, a zero-width space, an invisible separator. */
    const val MARKER = "⁣​⁣"

    fun isSilent(text: CharSequence?): Boolean = text != null && text.contains(MARKER)
}
