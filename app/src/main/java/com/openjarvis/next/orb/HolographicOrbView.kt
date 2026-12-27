package com.openjarvis.next.orb

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.os.SystemClock
import android.view.View
import kotlin.math.PI
import kotlin.math.sin

/**
 * Custom hardware-accelerated Canvas view for the floating holographic AI orb.
 * Mirrors the Compose HolographicOrb visual design inside WindowManager overlays.
 */
class HolographicOrbView(context: Context) : View(context) {

    var orbState: OrbState = OrbState.IDLE
        set(value) {
            field = value
            invalidate()
        }

    var micActive: Boolean = false
        set(value) {
            field = value
            invalidate()
        }

    var audioLevel: Float = 0f
        set(value) {
            field = value.coerceIn(0f, 1f)
            invalidate()
        }

    var glowIntensity: Float = 1.0f
        set(value) {
            field = value.coerceIn(0.2f, 1.5f)
            invalidate()
        }

    private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val corePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val ovalOuter = RectF()
    private val ovalMid = RectF()
    private val ovalInner = RectF()

    private val startTime = SystemClock.uptimeMillis()

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        val cx = w / 2f
        val cy = h / 2f
        val radius = minOf(w, h) / 2f * 0.90f
        val elapsedSec = (SystemClock.uptimeMillis() - startTime) / 1000f

        val (primaryColor, accentColor, speedMultiplier) = when (orbState) {
            OrbState.IDLE -> Triple(Color.parseColor("#0077FF"), Color.parseColor("#00E5FF"), 0.45f)
            OrbState.LISTENING -> Triple(Color.parseColor("#00E5FF"), Color.parseColor("#66FFFF"), 1.6f)
            OrbState.THINKING -> Triple(Color.parseColor("#0055FF"), Color.parseColor("#47F0FF"), 2.4f)
            OrbState.SPEAKING -> Triple(Color.parseColor("#00AAFF"), Color.parseColor("#00FFE1"), 1.9f)
            OrbState.EXECUTING -> Triple(Color.parseColor("#0088FF"), Color.parseColor("#38F9FF"), 2.8f)
            OrbState.ERROR -> Triple(Color.parseColor("#FF2A55"), Color.parseColor("#FF7A94"), 1.3f)
            OrbState.PAUSED -> Triple(Color.parseColor("#3A4D6B"), Color.parseColor("#7389A8"), 0.12f)
        }

        val pulseBase = when (orbState) {
            OrbState.LISTENING -> 0.5f + 0.5f * sin(elapsedSec * 7.0).toFloat()
            OrbState.SPEAKING -> 0.5f + 0.5f * sin(elapsedSec * 9.5).toFloat()
            OrbState.THINKING -> 0.5f + 0.5f * sin(elapsedSec * 5.0).toFloat()
            OrbState.EXECUTING -> 0.5f + 0.5f * sin(elapsedSec * 8.0).toFloat()
            OrbState.ERROR -> 0.5f + 0.5f * sin(elapsedSec * 10.0).toFloat()
            OrbState.PAUSED -> 0.15f
            OrbState.IDLE -> 0.5f + 0.5f * sin(elapsedSec * 2.1).toFloat()
        }
        val ampBoost = if (orbState == OrbState.LISTENING || orbState == OrbState.SPEAKING) {
            audioLevel * 0.22f
        } else 0f

        val outerGlowRadius = radius * (0.98f + 0.08f * pulseBase + ampBoost).coerceAtMost(1.12f)
        glowPaint.shader = RadialGradient(
            cx, cy, outerGlowRadius,
            intArrayOf(
                withAlpha(accentColor, (145 * glowIntensity).toInt().coerceIn(0, 220)),
                withAlpha(primaryColor, (75 * glowIntensity).toInt().coerceIn(0, 150)),
                Color.TRANSPARENT
            ),
            floatArrayOf(0.22f, 0.62f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawCircle(cx, cy, outerGlowRadius, glowPaint)

        // Deep holographic dark navy sphere backing
        corePaint.shader = RadialGradient(
            cx, cy, radius * 0.72f,
            intArrayOf(
                withAlpha(Color.parseColor("#0A1E3F"), 240),
                withAlpha(Color.parseColor("#030A18"), 248)
            ),
            floatArrayOf(0.3f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawCircle(cx, cy, radius * 0.70f, corePaint)

        // Outer rotating arc segments
        val outerR = radius * 0.80f
        ovalOuter.set(cx - outerR, cy - outerR, cx + outerR, cy + outerR)
        ringPaint.strokeWidth = radius * 0.075f
        ringPaint.color = withAlpha(primaryColor, 225)
        val rotOuter = (elapsedSec * 52f * speedMultiplier) % 360f
        canvas.drawArc(ovalOuter, rotOuter, 115f, false, ringPaint)
        canvas.drawArc(ovalOuter, rotOuter + 180f, 100f, false, ringPaint)

        // Counter-rotating cyan middle ring
        val midR = radius * 0.62f
        ovalMid.set(cx - midR, cy - midR, cx + midR, cy + midR)
        ringPaint.strokeWidth = radius * 0.055f
        ringPaint.color = withAlpha(accentColor, 240)
        val rotMid = (-elapsedSec * 78f * speedMultiplier) % 360f
        canvas.drawArc(ovalMid, rotMid, 95f, false, ringPaint)
        canvas.drawArc(ovalMid, rotMid + 135f, 70f, false, ringPaint)
        canvas.drawArc(ovalMid, rotMid + 250f, 60f, false, ringPaint)

        // Inner thin energy ring
        val innerR = radius * 0.45f
        ovalInner.set(cx - innerR, cy - innerR, cx + innerR, cy + innerR)
        ringPaint.strokeWidth = radius * 0.032f
        ringPaint.color = withAlpha(accentColor, (120 + 100 * pulseBase).toInt().coerceIn(0, 255))
        canvas.drawArc(ovalInner, rotOuter * 1.4f, 240f, false, ringPaint)

        // Pulsating energy core
        val coreRadius = radius * (0.24f + 0.07f * pulseBase + ampBoost * 0.5f)
        corePaint.shader = RadialGradient(
            cx - coreRadius * 0.2f,
            cy - coreRadius * 0.2f,
            coreRadius * 1.35f,
            intArrayOf(
                Color.WHITE,
                withAlpha(accentColor, 245),
                withAlpha(primaryColor, 180),
                Color.TRANSPARENT
            ),
            floatArrayOf(0.0f, 0.35f, 0.72f, 1.0f),
            Shader.TileMode.CLAMP
        )
        canvas.drawCircle(cx, cy, coreRadius * 1.25f, corePaint)

        // Sound wave ring when listening or speaking
        if (orbState == OrbState.LISTENING || orbState == OrbState.SPEAKING) {
            val wavePhase = (elapsedSec * 1.6f) % 1f
            val waveR = radius * (0.35f + 0.52f * wavePhase)
            ringPaint.strokeWidth = radius * 0.03f
            ringPaint.color = withAlpha(accentColor, ((1f - wavePhase) * 190).toInt())
            canvas.drawCircle(cx, cy, waveR, ringPaint)
        }

        // Visible microphone active indicator badge on top-right
        val bx = cx + radius * 0.62f
        val by = cy - radius * 0.62f
        val br = radius * 0.17f
        badgePaint.color = Color.parseColor("#040914")
        canvas.drawCircle(bx, by, br * 1.25f, badgePaint)
        badgePaint.color = when {
            micActive -> Color.parseColor("#00FFAA")
            orbState == OrbState.PAUSED -> Color.parseColor("#FFAA00")
            else -> Color.parseColor("#2A4166")
        }
        canvas.drawCircle(bx, by, br * 0.9f, badgePaint)

        // Keep smooth animation loop active
        postInvalidateOnAnimation()
    }

    private fun withAlpha(color: Int, alpha: Int): Int {
        return Color.argb(alpha.coerceIn(0, 255), Color.red(color), Color.green(color), Color.blue(color))
    }
}
