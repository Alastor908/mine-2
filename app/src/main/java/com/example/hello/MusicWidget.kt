package com.example.hello

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.view.KeyEvent
import android.widget.RemoteViews

/** Home-screen widget with previous / play-pause / next buttons for whatever music app is playing. */
class MusicWidget : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val views = RemoteViews(context.packageName, R.layout.widget_music).apply {
            setOnClickPendingIntent(R.id.btn_prev, action(context, ACTION_PREV, 0))
            setOnClickPendingIntent(R.id.btn_play, action(context, ACTION_PLAY, 1))
            setOnClickPendingIntent(R.id.btn_next, action(context, ACTION_NEXT, 2))
        }
        ids.forEach { manager.updateAppWidget(it, views) }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val key = when (intent.action) {
            ACTION_PREV -> KeyEvent.KEYCODE_MEDIA_PREVIOUS
            ACTION_PLAY -> KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE
            ACTION_NEXT -> KeyEvent.KEYCODE_MEDIA_NEXT
            else -> return
        }
        val audio = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        audio.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, key))
        audio.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, key))
    }

    private fun action(context: Context, action: String, code: Int): PendingIntent {
        val intent = Intent(context, MusicWidget::class.java).setAction(action)
        return PendingIntent.getBroadcast(context, code, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
    }

    companion object {
        const val ACTION_PREV = "com.example.hello.MUSIC_PREV"
        const val ACTION_PLAY = "com.example.hello.MUSIC_PLAY"
        const val ACTION_NEXT = "com.example.hello.MUSIC_NEXT"
    }
}
