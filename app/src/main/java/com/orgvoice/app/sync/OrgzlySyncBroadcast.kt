package com.orgvoice.app.sync

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.util.Log

object OrgzlySyncBroadcast {
    private const val TAG = "OrgzlySyncBroadcast"
    private const val ORGZLY_PACKAGE = "com.orgzlyrevived"
    private const val ORGZLY_RECEIVER_CLASS = "com.orgzly.android.ActionReceiver"
    private const val SYNC_ACTION = "com.orgzly.intent.action.SYNC_START"

    fun triggerSync(context: Context) {
        try {
            val intent = Intent(SYNC_ACTION).apply {
                component = ComponentName(ORGZLY_PACKAGE, ORGZLY_RECEIVER_CLASS)
            }
            context.sendBroadcast(intent)
            Log.i(TAG, "Triggered Orgzly Revived sync successfully")
        } catch (e: Exception) {
            Log.e(TAG, "Failed to trigger Orgzly Revived sync", e)
        }
    }

    fun isOrgzlyInstalled(context: Context): Boolean {
        return try {
            context.packageManager.getPackageInfo(ORGZLY_PACKAGE, 0)
            true
        } catch (e: PackageManager.NameNotFoundException) {
            false
        }
    }
}
