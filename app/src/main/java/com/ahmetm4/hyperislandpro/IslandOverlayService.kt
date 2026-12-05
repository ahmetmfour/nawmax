package com.ahmetm4.hyperislandpro

import android.app.*
import android.content.*
import android.graphics.*
import android.graphics.drawable.GradientDrawable
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.*
import android.provider.Settings
import android.view.*
import android.widget.*
import kotlin.math.abs

class IslandOverlayService : Service() {
    private lateinit var wm: WindowManager
    private var island: LinearLayout? = null
    private var expanded = false
    private var media: MediaController? = null
    private var downX = 0f
    private var downY = 0f
    private var moved = false
    private val handler = Handler(Looper.getMainLooper())
    private val prefs by lazy { getSharedPreferences("island_settings", MODE_PRIVATE) }
    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) { refresh() }
    }

    override fun onCreate() {
        super.onCreate()
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        createChannel()
        val notification = Notification.Builder(this, CHANNEL)
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setContentTitle("HyperIsland Pro")
            .setContentText("Floating island is active")
            .setOngoing(true)
            .build()
        startForeground(41, notification)
        if (Build.VERSION.SDK_INT >= 33) {
            registerReceiver(receiver, IntentFilter(ACTION_REFRESH), RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("DEPRECATION")
            registerReceiver(receiver, IntentFilter(ACTION_REFRESH))
        }
        buildIsland()
        refresh()
        handler.postDelayed(object : Runnable {
            override fun run() { refresh(); handler.postDelayed(this, 1200) }
        }, 1200)
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            val channel = NotificationChannel(CHANNEL, "HyperIsland service", NotificationManager.IMPORTANCE_LOW)
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    private fun dp(v: Float) = (v * resources.displayMetrics.density).toInt()
    private fun bg(color: Int, radius: Float): GradientDrawable =
        GradientDrawable().apply { setColor(color); cornerRadius = dp(radius).toFloat(); setStroke(dp(1f), Color.argb(35,255,255,255)) }

    private fun buildIsland() {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(12f), dp(7f), dp(12f), dp(7f))
            background = bg(Color.BLACK, 30f)
            alpha = 0f
            visibility = View.GONE
            elevation = dp(12f).toFloat()
        }
        box.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downX = event.rawX; downY = event.rawY; moved = false; true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = event.rawX - downX
                    val dy = event.rawY - downY
                    if (abs(dx) > dp(12f) || abs(dy) > dp(12f)) moved = true
                    if (moved && abs(dx) > abs(dy) && expanded) {
                        box.translationX = dx * .18f
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    val dx = event.rawX - downX
                    val dy = event.rawY - downY
                    if (moved && abs(dx) > dp(55f)) {
                        box.animate().translationX(if (dx > 0) dp(18f).toFloat() else -dp(18f).toFloat())
                            .setDuration(150).withEndAction {
                                box.translationX = 0f
                                if (dx > 0) media?.transportControls?.skipToNext()
                                else media?.transportControls?.skipToPrevious()
                                refresh()
                            }.start()
                    } else if (moved && dy < -dp(55f)) {
                        collapse()
                    } else if (!moved) {
                        if (expanded) collapse() else expand()
                    } else {
                        box.animate().translationX(0f).setDuration(180).start()
                    }
                    true
                }
                else -> true
            }
        }
        island = box
        val params = WindowManager.LayoutParams(
            dp(112f), dp(38f),
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            y = dp(7f)
        }
        wm.addView(box, params)
    }

    private fun activeMedia(): MediaController? {
        return try {
            val manager = getSystemService(MEDIA_SESSION_SERVICE) as MediaSessionManager
            val component = ComponentName(this, IslandNotificationListener::class.java)
            manager.getActiveSessions(component).firstOrNull {
                it.playbackState?.state == PlaybackState.STATE_PLAYING ||
                    it.playbackState?.state == PlaybackState.STATE_PAUSED
            }
        } catch (_: Exception) { null }
    }

    private fun refresh() {
        media = activeMedia()
        val p = getSharedPreferences("island", MODE_PRIVATE)
        val title = p.getString("notification_title", "").orEmpty()
        val body = p.getString("notification_body", "").orEmpty()
        val time = p.getLong("notification_time", 0L)
        val hasNotification = title.isNotBlank() && System.currentTimeMillis() - time < 9000
        val playing = media?.playbackState?.state == PlaybackState.STATE_PLAYING
        val battery = registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val charging = (battery?.getIntExtra("status", -1) ?: -1) in listOf(2, 5)
        val shouldShow = playing || hasNotification || charging
        val box = island ?: return
        if (!shouldShow) {
            if (box.visibility == View.VISIBLE) box.animate().alpha(0f).scaleX(.86f).scaleY(.86f).setDuration(180)
                .withEndAction { if (!expanded) box.visibility = View.GONE }.start()
            return
        }
        val oldVisibility = box.visibility
        box.visibility = View.VISIBLE
        if (oldVisibility != View.VISIBLE) {
            box.scaleX = .78f; box.scaleY = .78f
            box.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(320)
                .setInterpolator(android.view.animation.OvershootInterpolator(1.15f)).start()
        }
        render(playing, hasNotification, title, body, charging)
    }

    private fun render(playing: Boolean, hasNotification: Boolean, title: String, body: String, charging: Boolean) {
        val box = island ?: return
        box.removeAllViews()
        val meta = media?.metadata
        val song = meta?.getString(MediaMetadata.METADATA_KEY_TITLE).orEmpty()
        val artist = meta?.getString(MediaMetadata.METADATA_KEY_ARTIST).orEmpty()
        if (!expanded) {
            val row = LinearLayout(this).apply { gravity = Gravity.CENTER; orientation = LinearLayout.HORIZONTAL }
            val cover = ImageView(this).apply {
                val art = meta?.getBitmap(MediaMetadata.METADATA_KEY_ART) ?: meta?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
                if (art != null) setImageBitmap(art) else setImageResource(android.R.drawable.ic_media_play)
                scaleType = ImageView.ScaleType.CENTER_CROP
                background = bg(Color.DKGRAY, 50f)
                clipToOutline = true
            }
            row.addView(cover, LinearLayout.LayoutParams(dp(24f), dp(24f)))
            val label = TextView(this).apply {
                text = when {
                    playing -> "  ${song.ifBlank { "Now playing" }.take(16)}"
                    hasNotification -> "  ${title.take(16)}"
                    charging -> "  ⚡ Charging"
                    else -> "  •••"
                }
                setTextColor(Color.WHITE); textSize = 11f; maxLines = 1
            }
            row.addView(label)
            val wave = TextView(this).apply {
                text = if (playing) "  ▮▮▮" else "  •"
                setTextColor(Color.WHITE); textSize = 13f
            }
            row.addView(wave)
            box.addView(row)
            return
        }
        box.setPadding(dp(16f), dp(14f), dp(16f), dp(14f))
        box.background = bg(Color.rgb(13, 14, 19), 28f)
        val top = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val cover = ImageView(this).apply {
            val art = meta?.getBitmap(MediaMetadata.METADATA_KEY_ART) ?: meta?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
            if (art != null) setImageBitmap(art) else setImageResource(android.R.drawable.ic_media_play)
            scaleType = ImageView.ScaleType.CENTER_CROP
            background = bg(Color.DKGRAY, 12f); clipToOutline = true
        }
        top.addView(cover, LinearLayout.LayoutParams(dp(48f), dp(48f)))
        val details = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(10f),0,0,0) }
        details.addView(TextView(this).apply { text = if (playing || song.isNotBlank()) song.ifBlank { "Now playing" } else title.ifBlank { "HyperIsland" }; setTextColor(Color.WHITE); textSize = 14f; maxLines = 1 })
        details.addView(TextView(this).apply { text = if (playing) artist else body; setTextColor(Color.LTGRAY); textSize = 11f; maxLines = 1 })
        top.addView(details, LinearLayout.LayoutParams(0, -2, 1f))
        box.addView(top)
        if (playing) {
            val duration = meta?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: 0L
            val state = media?.playbackState
            val position = state?.position ?: 0L
            val progress = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
                max = 1000
                progress = if (duration > 0) ((position.coerceAtMost(duration) * 1000) / duration).toInt() else 0
                progressTintList = android.content.res.ColorStateList.valueOf(Color.WHITE)
                progressBackgroundTintList = android.content.res.ColorStateList.valueOf(Color.DKGRAY)
            }
            box.addView(progress, LinearLayout.LayoutParams(-1, dp(3f)).apply { topMargin = dp(14f) })
            val controls = LinearLayout(this).apply { gravity = Gravity.CENTER; orientation = LinearLayout.HORIZONTAL }
            fun control(icon: String, action: () -> Unit) {
                controls.addView(TextView(this@IslandOverlayService).apply {
                    text = icon; textSize = 25f; gravity = Gravity.CENTER; setTextColor(Color.WHITE)
                    setPadding(dp(15f), dp(5f), dp(15f), dp(5f))
                    setOnClickListener { action() }
                }, LinearLayout.LayoutParams(0, dp(48f), 1f))
            }
            control("|◀") { media?.transportControls?.skipToPrevious() }
            control(if (playing) "Ⅱ" else "▶") { media?.transportControls?.pause() }
            control("▶|") { media?.transportControls?.skipToNext() }
            box.addView(controls)
        } else if (hasNotification) {
            box.addView(TextView(this).apply {
                text = "Notification preview"
                setTextColor(Color.LTGRAY); textSize = 11f; setPadding(0, dp(12f), 0, 0)
            })
        } else if (charging) {
            box.addView(TextView(this).apply { text = "⚡ Charging · ${batteryPercent()}%"; setTextColor(Color.WHITE); textSize = 13f })
        }
        box.animate().alpha(1f).setDuration(170).start()
    }

    private fun batteryPercent(): Int {
        val intent = registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = intent?.getIntExtra("level", 0) ?: 0
        val scale = intent?.getIntExtra("scale", 100) ?: 100
        return if (scale > 0) level * 100 / scale else 0
    }

    private fun expand() {
        expanded = true
        val box = island ?: return
        val params = box.layoutParams as WindowManager.LayoutParams
        params.width = dp(330f)
        params.height = dp(190f)
        params.y = dp(10f)
        wm.updateViewLayout(box, params)
        box.animate().scaleX(1f).scaleY(1f).setDuration(360)
            .setInterpolator(android.view.animation.OvershootInterpolator(1.05f)).start()
        refresh()
    }

    private fun collapse() {
        expanded = false
        val box = island ?: return
        val params = box.layoutParams as WindowManager.LayoutParams
        params.width = dp(112f)
        params.height = dp(38f)
        params.y = dp(7f)
        wm.updateViewLayout(box, params)
        box.setPadding(dp(12f), dp(7f), dp(12f), dp(7f))
        box.background = bg(Color.BLACK, 30f)
        refresh()
    }

    override fun onDestroy() {
        try { unregisterReceiver(receiver) } catch (_: Exception) {}
        handler.removeCallbacksAndMessages(null)
        island?.let { try { wm.removeView(it) } catch (_: Exception) {} }
        island = null
        super.onDestroy()
    }

    override fun onBind(intent: Intent?) = null

    companion object {
        const val ACTION_REFRESH = "com.ahmetm4.hyperislandpro.REFRESH"
        private const val CHANNEL = "hyperisland_service"
    }
}
