package com.example.musiccontroler

import android.animation.ValueAnimator
import android.app.*
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.media.AudioManager
import android.media.MediaMetadata
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import android.view.*
import android.view.animation.DecelerateInterpolator
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.SeekBar
import android.widget.TextView
import kotlin.math.abs

class FloatingService : Service() {

    private lateinit var windowManager: WindowManager
    private lateinit var floatingButton: View
    private lateinit var floatingPanel: View
    private lateinit var closeTarget: View // NEW: The Trash Can
    
    private lateinit var buttonParams: WindowManager.LayoutParams
    private lateinit var panelParams: WindowManager.LayoutParams
    private lateinit var closeParams: WindowManager.LayoutParams // NEW

    private val hideHandler = Handler(Looper.getMainLooper())
    private val hideRunnable = Runnable { collapsePanel() }

    private val idleHandler = Handler(Looper.getMainLooper())
    private val idleRunnable = Runnable {
        if (floatingPanel.visibility == View.GONE) {
            floatingButton.animate().alpha(0.5f).setDuration(300).start()
        }
    }

    private val progressHandler = Handler(Looper.getMainLooper())
    private var isUserSeeking = false
    private lateinit var progressRunnable: Runnable

    private lateinit var gestureDetector: GestureDetector
    private var isHoveringClose = false // NEW: Tracks if we are over the trash can

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        startForegroundService()

        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        val inflater = getSystemService(LAYOUT_INFLATER_SERVICE) as LayoutInflater

        floatingButton = inflater.inflate(R.layout.floating_button, null)
        buttonParams = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY else WindowManager.LayoutParams.TYPE_PHONE,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE, PixelFormat.TRANSLUCENT
        )
        buttonParams.gravity = Gravity.TOP or Gravity.START
        buttonParams.x = 0
        buttonParams.y = 100

        floatingPanel = inflater.inflate(R.layout.floating_panel, null)
        panelParams = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY else WindowManager.LayoutParams.TYPE_PHONE,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH,
            PixelFormat.TRANSLUCENT
        )
        panelParams.gravity = Gravity.TOP or Gravity.START
        floatingPanel.visibility = View.GONE

        // --- NEW: Setup Close Target ---
        closeTarget = inflater.inflate(R.layout.layout_close_target, null)
        closeParams = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY else WindowManager.LayoutParams.TYPE_PHONE,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE, PixelFormat.TRANSLUCENT
        )
        closeParams.gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
        closeParams.y = 100 // Hover slightly above the bottom of the screen
        closeTarget.visibility = View.GONE // Hidden by default

        windowManager.addView(floatingButton, buttonParams)
        windowManager.addView(floatingPanel, panelParams)
        windowManager.addView(closeTarget, closeParams)

        setupGestures()
        setupInteractions()
        setupProgressLoop()
        resetIdleTimer() 
    }

    private fun setupGestures() {
        gestureDetector = GestureDetector(this, object : GestureDetector.SimpleOnGestureListener() {
            override fun onDoubleTap(e: MotionEvent): Boolean {
                floatingButton.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                sendMediaCommand("PLAY_PAUSE")
                return true
            }

            override fun onLongPress(e: MotionEvent) {
                floatingButton.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                expandPanel()
            }

            override fun onFling(e1: MotionEvent?, e2: MotionEvent, velocityX: Float, velocityY: Float): Boolean {
                if (e1 == null) return false
                val diffX = e2.x - e1.x
                
                if (abs(diffX) > 30) {
                    floatingButton.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                    if (diffX > 0) sendMediaCommand("NEXT") else sendMediaCommand("PREV")
                    return true
                }
                return false
            }

            override fun onSingleTapConfirmed(e: MotionEvent): Boolean {
                floatingButton.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                expandPanel()
                return true
            }
        })
    }

    private fun setupInteractions() {
        var initialX = 0
        var initialY = 0
        var initialTouchX = 0f
        var initialTouchY = 0f
        var isDragging = false

        val screenWidth = Resources.getSystem().displayMetrics.widthPixels
        val screenHeight = Resources.getSystem().displayMetrics.heightPixels

        floatingButton.setOnTouchListener { _, event ->
            resetIdleTimer() 

            if (gestureDetector.onTouchEvent(event)) {
                return@setOnTouchListener true
            }

            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = buttonParams.x
                    initialY = buttonParams.y
                    initialTouchX = event.rawX
                    initialTouchY = event.rawY
                    isDragging = false
                    
                    // NEW: Show trash can when dragging starts
                    
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - initialTouchX).toInt()
                    val dy = (event.rawY - initialTouchY).toInt()
                    
                    if (abs(dx) > 10 || abs(dy) > 10) {
                        if (!isDragging) {
            isDragging = true

            // ✅ SHOW CLOSE TARGET HERE
            closeTarget.visibility = View.VISIBLE
            closeTarget.alpha = 0f
            closeTarget.animate().alpha(1f).setDuration(200).start()
        }

        buttonParams.x = initialX + dx
        buttonParams.y = initialY + dy
        windowManager.updateViewLayout(floatingButton, buttonParams)
                        windowManager.updateViewLayout(floatingButton, buttonParams)

                        // --- NEW: Check if dragging over the trash can ---
                        // Finger is in the bottom 15% of screen and middle 30% of screen
                        val isNearBottom = event.rawY > screenHeight - 350
                        val isNearCenter = abs(event.rawX - (screenWidth / 2)) < 200

                        if (isNearBottom && isNearCenter) {
                            if (!isHoveringClose) {
                                isHoveringClose = true
                                // Animate trash can popping up
                                closeTarget.animate().scaleX(1.3f).scaleY(1.3f).setDuration(150).start()
                                floatingButton.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS) // Vibrate!
                            }
                        } else {
                            if (isHoveringClose) {
                                isHoveringClose = false
                                // Shrink back to normal
                                closeTarget.animate().scaleX(1f).scaleY(1f).setDuration(150).start()
                            }
                        }
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    // NEW: Hide the trash can
                    closeTarget.visibility = View.GONE
                    
                    if (isHoveringClose) {
                        // KILLS THE WIDGET AND SERVICE
                        stopSelf() 
                        return@setOnTouchListener true
                    } else if (isDragging) {
                        snapToEdge()
                    }
                    true
                }
                else -> false
            }
        }

        floatingPanel.setOnTouchListener { _, event ->
            if (event.action == MotionEvent.ACTION_OUTSIDE) {
                collapsePanel()
                return@setOnTouchListener true
            }
            false
        }

        floatingPanel.findViewById<ImageButton>(R.id.btnPlayPause).setOnClickListener { v ->
            v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
            sendMediaCommand("PLAY_PAUSE")
            resetHideTimer()
            Handler(Looper.getMainLooper()).postDelayed({ updateUI() }, 150)
        }
        floatingPanel.findViewById<ImageButton>(R.id.btnNext).setOnClickListener { v ->
            v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
            sendMediaCommand("NEXT")
            resetHideTimer()
            Handler(Looper.getMainLooper()).postDelayed({ updateUI() }, 250)
        }
        floatingPanel.findViewById<ImageButton>(R.id.btnPrev).setOnClickListener { v ->
            v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
            sendMediaCommand("PREV")
            resetHideTimer()
            Handler(Looper.getMainLooper()).postDelayed({ updateUI() }, 250)
        }
        floatingPanel.findViewById<ImageButton>(R.id.btnVolume).setOnClickListener { v ->
            v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
            val audioManager = getSystemService(Context.AUDIO_SERVICE) as AudioManager
            audioManager.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_SAME, AudioManager.FLAG_SHOW_UI)
            resetHideTimer()
        }

        floatingPanel.findViewById<SeekBar>(R.id.seekBar).setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                if (fromUser) {
                    floatingPanel.findViewById<TextView>(R.id.tvCurrentTime).text = formatTime(progress.toLong())
                    resetHideTimer()
                }
            }
            override fun onStartTrackingTouch(seekBar: SeekBar?) {
                isUserSeeking = true
                resetHideTimer()
            }
            override fun onStopTrackingTouch(seekBar: SeekBar?) {
                isUserSeeking = false
                seekBar?.let { sendMediaCommand("SEEK", it.progress.toLong()) }
                resetHideTimer()
            }
        })
    }

    private fun snapToEdge() {
        val screenWidth = Resources.getSystem().displayMetrics.widthPixels
        val targetX = if (buttonParams.x + (floatingButton.width / 2) < screenWidth / 2) 0 else screenWidth - floatingButton.width

        val animator = ValueAnimator.ofInt(buttonParams.x, targetX)
        animator.duration = 300
        animator.interpolator = DecelerateInterpolator()
        animator.addUpdateListener { animation ->
            buttonParams.x = animation.animatedValue as Int
            windowManager.updateViewLayout(floatingButton, buttonParams)
        }
        animator.start()
    }

    private fun expandPanel() {
        if (floatingPanel.visibility == View.VISIBLE) return
        
        panelParams.x = buttonParams.x
        panelParams.y = buttonParams.y
        windowManager.updateViewLayout(floatingPanel, panelParams)

        floatingPanel.alpha = 0f
        floatingPanel.visibility = View.VISIBLE
        floatingPanel.animate().alpha(1f).setDuration(250).start()
        
        floatingButton.visibility = View.GONE 
        idleHandler.removeCallbacks(idleRunnable) 
        
        updateUI() 
        resetHideTimer()
    }

    private fun collapsePanel() {
        if (floatingPanel.visibility == View.GONE) return
        
        floatingPanel.animate().alpha(0f).setDuration(250).withEndAction {
            floatingPanel.visibility = View.GONE
            floatingButton.visibility = View.VISIBLE 
            snapToEdge()
            resetIdleTimer() 
        }.start()
        
        hideHandler.removeCallbacks(hideRunnable)
    }

    private fun resetHideTimer() {
        hideHandler.removeCallbacks(hideRunnable)
        hideHandler.postDelayed(hideRunnable, 5000) 
    }

    private fun resetIdleTimer() {
        floatingButton.alpha = 1f 
        idleHandler.removeCallbacks(idleRunnable)
        idleHandler.postDelayed(idleRunnable, 3000) 
    }

    private fun setupProgressLoop() {
        progressRunnable = object : Runnable {
            override fun run() {
                if (floatingPanel.visibility == View.VISIBLE && !isUserSeeking) {
                    updateUI() 
                }
                progressHandler.postDelayed(this, 1000) 
            }
        }
        progressHandler.post(progressRunnable)
    }

    private fun updateUI() {
        try {
            val mediaSessionManager = getSystemService(Context.MEDIA_SESSION_SERVICE) as MediaSessionManager
            val componentName = ComponentName(this, NotificationListener::class.java)
            val sessions = mediaSessionManager.getActiveSessions(componentName)

            val btnPlayPause = floatingPanel.findViewById<ImageButton>(R.id.btnPlayPause)
            val btnNext = floatingPanel.findViewById<ImageButton>(R.id.btnNext)
            val btnPrev = floatingPanel.findViewById<ImageButton>(R.id.btnPrev)
            val seekBar = floatingPanel.findViewById<SeekBar>(R.id.seekBar)
            val tvTitle = floatingPanel.findViewById<TextView>(R.id.tvSongTitle)
            val tvArtist = floatingPanel.findViewById<TextView>(R.id.tvArtist)
            val ivAlbumArt = floatingPanel.findViewById<ImageView>(R.id.ivAlbumArt)

            if (sessions.isNotEmpty()) {
                btnPlayPause.isEnabled = true; btnPlayPause.alpha = 1f
                btnNext.isEnabled = true; btnNext.alpha = 1f
                btnPrev.isEnabled = true; btnPrev.alpha = 1f
                seekBar.isEnabled = true
                
                val controller = sessions[0] 
                val metadata = controller.metadata
                tvTitle.text = metadata?.getString(MediaMetadata.METADATA_KEY_TITLE) ?: "Unknown Song"
                tvArtist.text = metadata?.getString(MediaMetadata.METADATA_KEY_ARTIST) ?: "Unknown Artist"

                val artwork: Bitmap? = metadata?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
                    ?: metadata?.getBitmap(MediaMetadata.METADATA_KEY_ART)
                
                if (artwork != null) {
                    ivAlbumArt.setImageBitmap(artwork)
                } else {
                    ivAlbumArt.setImageResource(android.R.drawable.ic_media_play) 
                }

                val state = controller.playbackState
                if (state?.state == PlaybackState.STATE_PLAYING || state?.state == PlaybackState.STATE_BUFFERING) {
                    btnPlayPause.setImageResource(android.R.drawable.ic_media_pause)
                } else {
                    btnPlayPause.setImageResource(android.R.drawable.ic_media_play)
                }

                if (metadata != null && state != null && !isUserSeeking) {
                    val duration = metadata.getLong(MediaMetadata.METADATA_KEY_DURATION)
                    var currentPos = state.position
                    if (state.state == PlaybackState.STATE_PLAYING) {
                        val timeDelta = SystemClock.elapsedRealtime() - state.lastPositionUpdateTime
                        currentPos += (timeDelta * state.playbackSpeed).toLong()
                    }

                    seekBar.max = duration.toInt()
                    seekBar.progress = currentPos.toInt()

                    floatingPanel.findViewById<TextView>(R.id.tvTotalTime).text = formatTime(duration)
                    floatingPanel.findViewById<TextView>(R.id.tvCurrentTime).text = formatTime(currentPos)
                }
            } else {
                tvTitle.text = "No media playing"
                tvArtist.text = "Open Spotify or YouTube"
                btnPlayPause.setImageResource(android.R.drawable.ic_media_play)
                ivAlbumArt.setImageResource(android.R.drawable.ic_media_play) 
                
                btnPlayPause.isEnabled = false; btnPlayPause.alpha = 0.4f
                btnNext.isEnabled = false; btnNext.alpha = 0.4f
                btnPrev.isEnabled = false; btnPrev.alpha = 0.4f
                seekBar.isEnabled = false
                seekBar.progress = 0
                floatingPanel.findViewById<TextView>(R.id.tvTotalTime).text = "0:00"
                floatingPanel.findViewById<TextView>(R.id.tvCurrentTime).text = "0:00"
            }
        } catch (e: SecurityException) {
            Log.e("MediaControls", "Cannot update UI. Missing permissions.")
        }
    }

    private fun sendMediaCommand(command: String, seekPosition: Long = 0L) {
        try {
            val mediaSessionManager = getSystemService(Context.MEDIA_SESSION_SERVICE) as MediaSessionManager
            val componentName = ComponentName(this, NotificationListener::class.java)
            val sessions = mediaSessionManager.getActiveSessions(componentName)

            if (sessions.isNotEmpty()) {
                val controller = sessions[0] 
                when (command) {
                    "PLAY_PAUSE" -> {
                        val state = controller.playbackState?.state
                        if (state == PlaybackState.STATE_PLAYING || state == PlaybackState.STATE_BUFFERING) {
                            controller.transportControls.pause()
                        } else {
                            controller.transportControls.play()
                        }
                    }
                    "NEXT" -> controller.transportControls.skipToNext()
                    "PREV" -> controller.transportControls.skipToPrevious()
                    "SEEK" -> controller.transportControls.seekTo(seekPosition)
                }
            }
        } catch (e: SecurityException) {
            Log.e("MediaControls", "Notification listener permission not granted", e)
        }
    }

    private fun formatTime(ms: Long): String {
        if (ms <= 0) return "0:00"
        val seconds = (ms / 1000) % 60
        val minutes = (ms / (1000 * 60)) % 60
        return String.format("%d:%02d", minutes, seconds)
    }

    private fun startForegroundService() {
        val channelId = "floating_media_channel"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId, "Floating Media Controls", NotificationManager.IMPORTANCE_LOW
            )
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(channel)
        }
        val notification = Notification.Builder(this, channelId)
            .setContentTitle("Media Controls Active")
            .setContentText("Floating widget is running.")
            .setSmallIcon(android.R.drawable.ic_media_play) 
            .build()

        startForeground(1, notification)
    }

    // --- NEW: ENSURE EVERYTHING IS DELETED ON CLOSE ---
    override fun onDestroy() {
        super.onDestroy()
        progressHandler.removeCallbacks(progressRunnable)
        idleHandler.removeCallbacks(idleRunnable)
        if (::floatingButton.isInitialized) windowManager.removeView(floatingButton)
        if (::floatingPanel.isInitialized) windowManager.removeView(floatingPanel)
        if (::closeTarget.isInitialized) windowManager.removeView(closeTarget) // Remove trash can
    }
}