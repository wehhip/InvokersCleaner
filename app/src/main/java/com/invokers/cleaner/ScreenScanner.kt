package com.invokers.cleaner

import android.graphics.Bitmap
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine

class ScreenScanner {

    private val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    private val cardCropRectPct = floatArrayOf(0.36f, 0.12f, 0.56f, 0.70f)

    suspend fun analyzeScreenshot(fullBmp: Bitmap): ScannedRelic = suspendCancellableCoroutine { cont ->
        val cropX = (fullBmp.width * cardCropRectPct[0]).toInt()
        val cropY = (fullBmp.height * cardCropRectPct[1]).toInt()
        val cropW = (fullBmp.width * (cardCropRectPct[2] - cardCropRectPct[0])).toInt()
        val cropH = (fullBmp.height * (cardCropRectPct[3] - cardCropRectPct[1])).toInt()
        val cropped = Bitmap.createBitmap(fullBmp, cropX, cropY, cropW, cropH)

        val starsCount = countYellowStars(cropped)
        val image = InputImage.fromBitmap(cropped, 0)

        recognizer.process(image)
            .addOnSuccessListener { visionText ->
                val lines = visionText.textBlocks.flatMap { it.lines }.map { it.text }
                cont.resume(parseLinesToRelic(lines, starsCount))
            }
            .addOnFailureListener {
                cont.resume(ScannedRelic(starsCount, "", "", "", true, emptyList(), 0))
            }
    }

    private fun countYellowStars(cardBmp: Bitmap): Int {
        val y = (cardBmp.height * 0.21f).toInt().coerceIn(0, cardBmp.height - 1)
        var starClusters = 0
        var inYellow = false
        val maxX = (cardBmp.width * 0.35f).toInt()

        for (x in 5 until maxX) {
            val pixel = cardBmp.getPixel(x, y)
            val r = (pixel shr 16) and 0xFF
            val g = (pixel shr 8) and 0xFF
            val b = pixel and 0xFF
            val isGoldStar = r > 200 && g > 165 && b < 90
            if (isGoldStar && !inYellow) {
                starClusters++
                inYellow = true
            } else if (!isGoldStar) {
                inYellow = false
            }
        }
        return starClusters.coerceIn(1, 6)
    }

    private fun parseLinesToRelic(lines: List<String>, stars: Int): ScannedRelic {
        val fullText = lines.joinToString(" ")
        val isUpgraded = fullText.contains("+")
        val rarity = lines.firstOrNull { line ->
            val u = line.uppercase()
            u.contains("ЗВИЧ") || u.contains("ОСОБ") || u.contains("РІДК") || u.contains("ЕПІЧ") || u.contains("ЛЕГЕНД")
        } ?: ""
        val slotAndSet = lines.getOrNull(1) ?: ""
        val mainLine = lines.getOrNull(2) ?: ""
        val subs = if (lines.size > 3) lines.drop(3) else emptyList()

        return ScannedRelic(
            stars = stars,
            rarity = rarity,
            slotAndSet = slotAndSet,
            mainStatName = mainLine,
            isMainStatPercent = mainLine.contains("%"),
            subStats = subs,
            upgradeLevel = if (isUpgraded) 1 else 0
        )
    }
}
