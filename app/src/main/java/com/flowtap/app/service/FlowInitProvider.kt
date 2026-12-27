package com.flowtap.app.service

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.net.Uri

/**
 * Runs automatically at process creation before any Activity, Service, or BroadcastReceiver
 * to guarantee crash capture and foreground-state tracking are active immediately.
 */
class FlowInitProvider : ContentProvider() {
    override fun onCreate(): Boolean {
        val ctx = context?.applicationContext ?: return true
        runCatching {
            FlowHealthTracker.installCrashHandler(ctx)
            FlowHealthTracker.registerActivityTracker(ctx)
            FlowHealthTracker.recordEvent(ctx, "process_init")
        }
        return true
    }

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?
    ): Cursor? = null

    override fun getType(uri: Uri): String? = null

    override fun insert(uri: Uri, values: ContentValues?): Uri? = null

    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = 0

    override fun update(
        uri: Uri,
        values: ContentValues?,
        selection: String?,
        selectionArgs: Array<out String>?
    ): Int = 0
}
