/*
 * UrbanChat extras: counts how often each emoji is used as a reaction, so the quick reaction row shows the most used ones.
 */

package io.element.android.libraries.urbanextras.look

import android.content.Context

object EmojiUsage {
    private const val PREFS = "urban_emoji_usage"

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** Counts one more use of [emoji]. */
    fun record(context: Context, emoji: String) {
        val prefs = prefs(context)
        prefs.edit().putInt(emoji, prefs.getInt(emoji, 0) + 1).apply()
    }

    /** The emojis used at least once, the most used first. */
    fun mostUsed(context: Context): List<String> =
        prefs(context).all
            .mapNotNull { (emoji, count) -> (count as? Int)?.let { emoji to it } }
            .sortedByDescending { it.second }
            .map { it.first }
}
