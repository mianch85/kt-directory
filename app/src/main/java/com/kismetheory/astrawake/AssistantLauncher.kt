package com.kismetheory.astrawake

import android.app.PendingIntent
import android.content.Context
import android.content.Intent

object AssistantLauncher {
    fun intent(): Intent = Intent(Intent.ACTION_VOICE_COMMAND).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    fun pendingIntent(context: Context): PendingIntent = PendingIntent.getActivity(
        context,
        0,
        intent(),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
}
