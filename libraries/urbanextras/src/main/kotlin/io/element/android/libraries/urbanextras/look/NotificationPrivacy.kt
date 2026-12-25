/*
 * UrbanChat extras: whether notifications show what a message says while the app is locked.
 */

package io.element.android.libraries.urbanextras.look

import android.content.Context

/**
 * With a PIN or biometric lock set up, notifications normally only say that new messages arrived. When this is on, they show the
 * sender and the message as usual even while the app is locked. Kept on this phone only; off by default.
 */
object NotificationPrivacy {
    private const val PREFS = "urban_notification_privacy"
    private const val KEY_SHOW_WHEN_LOCKED = "show_content_when_locked"

    fun showContentWhenLocked(context: Context): Boolean =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_SHOW_WHEN_LOCKED, false)

    fun setShowContentWhenLocked(context: Context, show: Boolean) {
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY_SHOW_WHEN_LOCKED, show).apply()
    }
}
