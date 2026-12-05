package com.dementia.whatsnext

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.util.Log
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.TextView
import java.time.ZonedDateTime

private const val TAG = "WhatsNext"

class MainActivity : Activity() {

    private lateinit var clockView: ClockView
    private lateinit var subtitle: TextView
    private lateinit var tts: TtsController
    private lateinit var store: AppointmentStore

    private val handler = Handler(Looper.getMainLooper())
    private var settings: DisplaySettings = DisplaySettings()
    private var presentation: NightMode.Presentation? = null
    private var pendingSpeak = false
    private var hideSubtitleRunnable: Runnable? = null
    private var ttsDialog: AlertDialog? = null

    private val ticker = object : Runnable {
        override fun run() {
            updateClock()
            handler.postDelayed(this, 1000L)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Log.i(TAG, "MainActivity created")

        store = AppointmentStore(this)
        settings = DisplaySettingsStore.read(this)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        val root = FrameLayout(this).apply {
            isClickable = true
            isFocusable = true
            contentDescription = getString(R.string.tap_to_hear_description)
            setBackgroundColor(getColor(R.color.day_background))
        }

        clockView = ClockView(this)
        root.addView(
            clockView,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )

        subtitle = TextView(this).apply {
            gravity = Gravity.CENTER
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 26f)
            setLineSpacing(0f, 1.15f)
            setPadding(dp(48), dp(8), dp(48), dp(16))
            visibility = View.GONE
            alpha = 0f
            isClickable = false
        }
        root.addView(
            subtitle,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                gravity = Gravity.BOTTOM
                bottomMargin = dp(24)
            }
        )

        root.setOnClickListener { speak() }
        installTouchHandler(root)

        setContentView(root)
        applyButtonImage()

        // Must come after setContentView: PhoneWindow only creates its internal
        // DecorView there, and window.insetsController dereferences it (NPE on
        // API 35 when called earlier in onCreate).
        setImmersive()

        tts = TtsController(this) { ready ->
            Log.i(TAG, "TTS ready callback: $ready")
            runOnUiThread {
                if (ready) {
                    if (pendingSpeak) {
                        pendingSpeak = false
                        speakNow()
                    }
                } else {
                    pendingSpeak = false
                    hideSubtitleNow()
                    showTtsMissingDialog()
                }
            }
        }

        // updateClock() applies the palette: presentation is null until it runs,
        // so the first tick before the first frame does the initial apply.
        updateClock()
        enableKioskIfDeviceOwner()
    }

    override fun onResume() {
        super.onResume()
        setImmersive()
        // The caregiver screen returns here; pick up a changed schedule,
        // brightness, or speech profile before the first tick, not a second later.
        settings = DisplaySettingsStore.read(this)
        tts.updateSettings(SpeechSettingsStore.read(this))
        applyButtonImage()
        handler.post(ticker)
    }

    override fun onPause() {
        super.onPause()
        handler.removeCallbacks(ticker)
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        // The activity is not recreated for rotation, so restore immersive mode
        // explicitly when the window changes shape.
        setImmersive()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) setImmersive()
    }

    override fun onDestroy() {
        Log.i(TAG, "MainActivity destroyed")
        handler.removeCallbacksAndMessages(null)
        ttsDialog?.dismiss()
        ttsDialog = null
        if (::tts.isInitialized) tts.shutdown()
        super.onDestroy()
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        // Deliberately do nothing: the back gesture must not leave the app.
    }

    private fun updateClock() {
        val now = ZonedDateTime.now()
        val next = NightMode.presentation(now.hour * 60 + now.minute, settings)
        // Compared as a whole: a brightness-only change (the caregiver moved the
        // night slider during the night) must repaint immediately, not at dawn.
        if (next != presentation) {
            presentation = next
            applyPalette(next)
        }
        clockView.setNow(now)
    }

    private fun applyPalette(presentation: NightMode.Presentation) {
        val isNight = presentation.night
        clockView.setNight(isNight)
        val background = getColor(if (isNight) R.color.night_background else R.color.day_background)
        val foreground = getColor(if (isNight) R.color.night_foreground else R.color.day_foreground)
        subtitle.setTextColor(foreground)
        subtitle.setBackgroundColor(background)
        window.attributes = window.attributes.apply {
            screenBrightness = presentation.brightness
                ?: WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
        }
        // `window` is read back from the framework, not repeated from the intent:
        // comparing the two is what tells "the app asked for 0.55" apart from
        // "the window actually holds 0.55". A `null` brightness means the window
        // defers to the system brightness.
        Log.i(
            TAG,
            "palette night=$isNight brightness=${presentation.brightness} " +
                "window=${window.attributes.screenBrightness}"
        )
    }

    // setDecorFitsSystemWindows has no AndroidX-free replacement: on targetSdk 35
    // edge-to-edge is enforced anyway, and on API 30-34 it is still the framework
    // call that makes the canvas extend under the hidden bars.
    @Suppress("DEPRECATION")
    private fun setImmersive() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            window.setDecorFitsSystemWindows(false)
            window.insetsController?.let {
                it.hide(WindowInsets.Type.systemBars())
                it.systemBarsBehavior =
                    WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            }
        } else {
            window.decorView.systemUiVisibility =
                View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or
                View.SYSTEM_UI_FLAG_FULLSCREEN or
                View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
                View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or
                View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION or
                View.SYSTEM_UI_FLAG_LAYOUT_STABLE
        }
    }

    private fun installTouchHandler(root: View) {
        val tracker = TouchTracker(
            adminCornerPx = dp(TouchGesture.ADMIN_CORNER_DP).toFloat(),
            swipeSlopPx = dp(TouchGesture.SWIPE_SLOP_DP).toFloat()
        )

        root.setOnTouchListener { view, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> clockView.setButtonPressed(true)
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> clockView.setButtonPressed(false)
            }
            val input = when (event.actionMasked) {
                MotionEvent.ACTION_DOWN ->
                    TouchEvent.Down(event.x, event.y, SystemClock.elapsedRealtime())
                MotionEvent.ACTION_MOVE -> TouchEvent.Move(event.x, event.y)
                MotionEvent.ACTION_POINTER_DOWN -> TouchEvent.PointerDown
                MotionEvent.ACTION_POINTER_UP -> TouchEvent.PointerUp
                MotionEvent.ACTION_CANCEL -> TouchEvent.Cancel
                MotionEvent.ACTION_UP -> TouchEvent.Up(SystemClock.elapsedRealtime())
                else -> null
            }
            if (input != null) {
                when (tracker.onEvent(input)) {
                    TouchAction.OPEN_ADMIN -> {
                        Log.i(TAG, "opening caregiver screen from long-press")
                        startActivity(Intent(this, AdminActivity::class.java))
                    }

                    TouchAction.SPEAK -> view.performClick()
                    TouchAction.NONE, null -> Unit
                }
                if (tracker.isSwiped) clockView.setButtonPressed(false)
            }
            true
        }
    }

    private fun speak() {
        val initialized = ::tts.isInitialized
        if (initialized) {
            Log.d(TAG, "tap: ready=${tts.isReady}, setupRequired=${tts.setupRequired}")
        }
        when (
            TtsTapPolicy.decideTap(
                initialized = initialized,
                ready = initialized && tts.isReady,
                setupRequired = initialized && tts.setupRequired,
                audible = !initialized || tts.isOutputAudible()
            )
        ) {
            TapOutcome.Ignore -> Log.w(TAG, "tap before TTS was initialized")
            TapOutcome.ShowSetup -> {
                Log.w(TAG, "TTS is not ready; showing setup dialog")
                showTtsMissingDialog()
            }

            TapOutcome.WaitForReady -> {
                pendingSpeak = true
                showSubtitle(getString(R.string.one_moment), autoHide = false)
            }

            TapOutcome.ShowMuted -> showMutedDialog()
            TapOutcome.Speak -> speakNow()
        }
    }

    private fun speakNow() {
        if (!tts.isOutputAudible()) {
            Log.w(TAG, "media volume is muted; not speaking")
            showMutedDialog()
            return
        }

        val now = ZonedDateTime.now()
        val load = store.load()
        if (load is AppointmentLoadResult.Failed) {
            Log.e(TAG, "Stored appointments are unreadable: ${load.reason}")
        }
        val text = AnnouncementComposer.compose(now, load)
        Log.i(TAG, "announcement: $text")
        showSubtitle(text, autoHide = true)
        tts.speak(
            text,
            onDone = {
                Log.i(TAG, "speech done callback")
                runOnUiThread { scheduleSubtitleHide() }
            },
            onError = { message ->
                Log.e(TAG, "speech error callback: $message")
                runOnUiThread {
                    scheduleSubtitleHide()
                    showTtsProblemDialog(
                        R.string.tts_failed,
                        R.string.tts_failed_message
                    ) { recreate() }
                }
            }
        )
    }

    private fun showSubtitle(text: String, autoHide: Boolean) {
        hideSubtitleRunnable?.let { handler.removeCallbacks(it) }
        subtitle.animate().cancel()
        subtitle.text = text
        subtitle.visibility = View.VISIBLE
        subtitle.alpha = 0f
        subtitle.animate().alpha(1f).setDuration(200L).start()
        if (autoHide) scheduleSubtitleHide()
    }

    private fun hideSubtitleNow() {
        hideSubtitleRunnable?.let { handler.removeCallbacks(it) }
        hideSubtitleRunnable = null
        subtitle.animate().cancel()
        subtitle.visibility = View.GONE
        subtitle.alpha = 0f
    }

    private fun scheduleSubtitleHide() {
        hideSubtitleRunnable?.let { handler.removeCallbacks(it) }
        val runnable = Runnable {
            subtitle.animate()
                .alpha(0f)
                .setDuration(500L)
                .withEndAction { subtitle.visibility = View.GONE }
                .start()
        }
        hideSubtitleRunnable = runnable
        handler.postDelayed(runnable, 15000L)
    }

    private fun showTtsMissingDialog() {
        if (isFinishing || isDestroyed) return
        if (ttsDialog?.isShowing == true) return
        Log.w(TAG, "showing TTS setup dialog")
        val dialog = AlertDialog.Builder(this)
            .setTitle(R.string.tts_missing)
            .setMessage(R.string.tts_missing_message)
            .setPositiveButton(R.string.open_tts_settings) { _, _ -> openTtsSettings() }
            .setNeutralButton(R.string.retry) { _, _ ->
                Log.i(TAG, "retrying TTS after voice installation")
                recreate()
            }
            .setNegativeButton(R.string.cancel, null)
            .create()
        dialog.setOnDismissListener { ttsDialog = null }
        try {
            dialog.show()
            ttsDialog = dialog
        } catch (e: Exception) {
            Log.e(TAG, "could not show TTS setup dialog", e)
        }
    }

    private fun showTtsProblemDialog(
        titleRes: Int,
        messageRes: Int,
        retry: () -> Unit
    ) {
        if (isFinishing || isDestroyed) return
        if (ttsDialog?.isShowing == true) return
        Log.w(TAG, "showing TTS problem dialog")
        val dialog = AlertDialog.Builder(this)
            .setTitle(titleRes)
            .setMessage(messageRes)
            .setPositiveButton(R.string.retry) { _, _ ->
                Log.i(TAG, "retrying after TTS problem")
                // The dialog dismisses after this listener runs. Post the retry
                // so a retry that shows another dialog is not suppressed.
                handler.post {
                    if (!isFinishing && !isDestroyed) retry()
                }
            }
            .setNegativeButton(R.string.cancel, null)
            .create()
        dialog.setOnDismissListener { ttsDialog = null }
        try {
            dialog.show()
            ttsDialog = dialog
        } catch (e: Exception) {
            Log.e(TAG, "could not show TTS problem dialog", e)
        }
    }

    private fun showMutedDialog() {
        showTtsProblemDialog(
            R.string.tts_silent,
            R.string.tts_silent_message
        ) { speakNow() }
    }

    private fun openTtsSettings() {
        try {
            startActivity(Intent("com.android.settings.TTS_SETTINGS"))
        } catch (_: Exception) {
            startActivity(Intent(Settings.ACTION_SETTINGS))
        }
    }

    private fun applyButtonImage() {
        val id = ButtonImageStore.read(this)
        clockView.setButtonImage(ButtonImageCatalog.choiceFor(id))
    }

    private fun enableKioskIfDeviceOwner() {
        KioskController.enable(this)
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()
}
