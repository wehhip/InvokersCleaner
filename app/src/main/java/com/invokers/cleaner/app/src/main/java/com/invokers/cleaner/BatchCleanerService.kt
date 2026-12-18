package com.invokers.cleaner

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Bitmap
import android.graphics.Path
import android.graphics.PixelFormat
import android.os.Build
import android.view.Display
import android.view.Gravity
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import java.util.concurrent.Executors
import kotlin.coroutines.resume
import kotlinx.coroutines.*

class BatchCleanerService : AccessibilityService() {

    private lateinit var windowManager: WindowManager
    private lateinit var overlayView: LinearLayout
    private lateinit var statusText: TextView
    private lateinit var btnStart: Button
    private lateinit var presetManager: FilterPresetManager
    private val scanner = ScreenScanner()

    private val serviceScope = CoroutineScope(Dispatchers.Main + Job())
    private var isRunning = false

    private val gridColsX = listOf(0.585f, 0.655f, 0.725f, 0.795f, 0.865f, 0.935f)
    private val gridRowsY = listOf(0.235f, 0.415f, 0.595f, 0.775f)

    private val btnMemoriumPct = Pair(0.105f, 0.895f)
    private val btnGoldPct = Pair(0.285f, 0.895f)
    private val btnModalConfirmPct = Pair(0.615f, 0.630f)

    override fun onServiceConnected() {
        super.onServiceConnected()
        presetManager = FilterPresetManager(this)
        setupFloatingOverlay()
    }

    private fun setupFloatingOverlay() {
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        overlayView = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(0xDD141B29.toInt())
            setPadding(24, 16, 24, 16)
        }

        statusText = TextView(this).apply {
            text = "Фильтр: ${presetManager.getActiveProfile().name}"
            setTextColor(0xFFFFFFFF.toInt())
            textSize = 12f
        }

        btnStart = Button(this).apply {
            text = "▶ ОПТОВАЯ ЧИСТКА"
            textSize = 12f
            setOnClickListener {
                if (isRunning) stopCleaning() else startBatchCleaning()
            }
        }

        val btnNextFilter = Button(this).apply {
            text = "🔄 Сменить фильтр"
            textSize = 11f
            setOnClickListener { cycleActiveFilter() }
        }

        overlayView.addView(statusText)
        overlayView.addView(btnStart)
        overlayView.addView(btnNextFilter)

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            y = 12
        }

        windowManager.addView(overlayView, params)
    }

    private fun cycleActiveFilter() {
        val all = presetManager.getAllProfiles()
        val current = presetManager.getActiveProfile()
        val nextIdx = (all.indexOfFirst { it.id == current.id } + 1) % all.size
        presetManager.setActiveProfileId(all[nextIdx].id)
        statusText.text = "Фильтр: ${all[nextIdx].name}"
    }

    private fun startBatchCleaning() {
        isRunning = true
        btnStart.text = "⏹ СТОП"

        serviceScope.launch {
            val profile = presetManager.getActiveProfile()
            val verdicts = mutableMapOf<Pair<Int, Int>, ActionVerdict>()

            statusText.text = "Сканирую сетку..."
            for (r in gridRowsY.indices) {
                for (c in gridColsX.indices) {
                    if (!isRunning) return@launch
                    val x = gridColsX[c]
                    val y = gridRowsY[r]

                    tapPercent(x, y)
                    delay(260)

                    val scanned = captureScreenRelic()
                    val verdict = evaluateWithProfile(scanned, profile)
                    verdicts[Pair(r, c)] = verdict

                    tapPercent(x, y)
                    delay(140)
                }
            }

            val memoriumSlots = verdicts.filter { it.value == ActionVerdict.MEMORIUM }.keys
            if (memoriumSlots.isNotEmpty() && isRunning) {
                statusText.text = "Меморій: ${memoriumSlots.size} шт."
                for ((r, c) in memoriumSlots) {
                    if (!isRunning) return@launch
                    tapPercent(gridColsX[c], gridRowsY[r])
                    delay(130)
                }
                delay(250)
                tapPercent(btnMemoriumPct.first, btnMemoriumPct.second)
                delay(550)
                tapPercent(btnModalConfirmPct.first, btnModalConfirmPct.second)
                delay(700)
            }

            val goldSlots = verdicts.filter { it.value == ActionVerdict.GOLD }.keys
            if (goldSlots.isNotEmpty() && isRunning) {
                statusText.text = "Золото: ${goldSlots.size} шт."
                for ((r, c) in goldSlots) {
                    if (!isRunning) return@launch
                    tapPercent(gridColsX[c], gridRowsY[r])
                    delay(130)
                }
                delay(250)
                tapPercent(btnGoldPct.first, btnGoldPct.second)
                delay(550)
                tapPercent(btnModalConfirmPct.first, btnModalConfirmPct.second)
                delay(700)
            }

            stopCleaning()
            statusText.text = "Готово! (${profile.name})"
        }
    }

    private fun stopCleaning() {
        isRunning = false
        btnStart.text = "▶ ОПТОВАЯ ЧИСТКА"
    }

    private fun evaluateWithProfile(relic: ScannedRelic, p: FilterProfile): ActionVerdict {
        if (relic.upgradeLevel > 0) return ActionVerdict.KEEP
        if (relic.stars <= p.goldMaxStars) return ActionVerdict.GOLD

        val slotLower = relic.slotAndSet.lowercase()
        val mainLower = relic.mainStatName.lowercase()
        val isBottomRow = slotLower.contains("рукавиц") || slotLower.contains("обладун") || slotLower.contains("чобот") ||
                          slotLower.contains("gloves") || slotLower.contains("chest") || slotLower.contains("boots")
        val isSpeed = mainLower.contains("швд") || mainLower.contains("spd")

        if (p.flatBottomToGold && isBottomRow && !relic.isMainStatPercent && !isSpeed) {
            return ActionVerdict.GOLD
        }

        val goodSubs = relic.subStats.count { s ->
            val l = s.lowercase()
            l.contains("швд") || l.contains("spd") || l.contains("к.шанс") || l.contains("к.шкод") ||
            l.contains("точн") || l.contains("%")
        }

        val hasSpeedSub = relic.subStats.any { it.lowercase().contains("швд") || it.lowercase().contains("spd") }
        if (p.keepAnySpeedSub5Plus && relic.stars >= 5 && hasSpeedSub) return ActionVerdict.KEEP

        val reqSubs = when (relic.stars) {
            4 -> p.minGoodSubsFor4Star
            5 -> p.minGoodSubsFor5Star
            else -> p.minGoodSubsFor6Star
        }

        return if (goodSubs >= reqSubs) ActionVerdict.KEEP else ActionVerdict.MEMORIUM
    }

    private suspend fun captureScreenRelic(): ScannedRelic {
        val bmp = takeFullBitmap() ?: return ScannedRelic(5, "ЕПІЧНИЙ", "", "", true, listOf("ШВД"), 0)
        return scanner.analyzeScreenshot(bmp)
    }

    private suspend fun takeFullBitmap(): Bitmap? = suspendCancellableCoroutine { cont ->
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            takeScreenshot(Display.DEFAULT_DISPLAY, Executors.newSingleThreadExecutor(), object : TakeScreenshotCallback {
                override fun onSuccess(screenshot: ScreenshotResult) {
                    val bmp = Bitmap.wrapHardwareBuffer(screenshot.hardwareBuffer, screenshot.colorSpace)
                        ?.copy(Bitmap.Config.ARGB_8888, false)
                    screenshot.hardwareBuffer.close()
                    cont.resume(bmp)
                }

                override fun onFailure(errorCode: Int) {
                    cont.resume(null)
                }
            })
        } else {
            cont.resume(null)
        }
    }

    private fun tapPercent(xPct: Float, yPct: Float) {
        val metrics = windowManager.currentWindowMetrics.bounds
        val x = metrics.width() * xPct
        val y = metrics.height() * yPct

        val path = Path().apply { moveTo(x, y) }
        val stroke = GestureDescription.StrokeDescription(path, 0, 50)
        val gesture = GestureDescription.Builder().addStroke(stroke).build()
        dispatchGesture(gesture, null, null)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}
    override fun onInterrupt() { stopCleaning() }
}
