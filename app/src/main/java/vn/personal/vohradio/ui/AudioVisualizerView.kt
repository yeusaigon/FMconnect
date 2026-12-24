package vn.personal.vohradio.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.util.AttributeSet
import android.view.View
import vn.personal.vohradio.service.AudioVisualizerHub
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Hardware-accelerated live audio-reactive visualizer driven by ExoPlayer PCM FFT (zero mic perms).
 * Supports:
 *  - "wave"  (Cực quang AI — full-width bottom edge aurora + wave ribbons + LED bar)
 *  - "bars"  (Cột phổ — centered spectrum bars)
 *  - "pulse" (Vòng hạt — harmonic mirrored beads)
 */
class AudioVisualizerView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private var styleMode: String = "wave"
    private var aiEdgeMode: Boolean = false
    private var primaryColor: Int = Color.parseColor("#0A84FF")
    private var secondaryColor: Int = Color.parseColor("#32ADE6")
    private var tertiaryColor: Int = Color.parseColor("#A855F7")
    private var isDarkMode: Boolean = true
    private var animating: Boolean = false
    private var phase: Float = 0f

    private val localBands = FloatArray(AudioVisualizerHub.BAND_COUNT)
    private val barRect = RectF()
    private val wavePath = Path()
    private val fillPath = Path()
    private val blobMatrix = Matrix()

    private val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val blobPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val edgeGlowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }

    // Cached shaders to avoid per-frame allocations on low-RAM car head units
    private var cachedW = -1f
    private var cachedH = -1f
    private var cachedPrimary = 0
    private var cachedSecondary = 0
    private var cachedTertiary = 0
    private var cachedDark = true
    private var cachedHorizShader: LinearGradient? = null
    private var cachedAiRibbonShader: LinearGradient? = null
    private var cachedFillShader0: LinearGradient? = null
    private var cachedFillShader1: LinearGradient? = null
    private var cachedAiFillShader: LinearGradient? = null
    private var cachedEdgeFadeShader: LinearGradient? = null
    private var cachedBlob0: RadialGradient? = null
    private var cachedBlob1: RadialGradient? = null
    private var cachedBlob2: RadialGradient? = null

    private fun ensureShaders(w: Float, h: Float) {
        if (w == cachedW && h == cachedH &&
            primaryColor == cachedPrimary && secondaryColor == cachedSecondary &&
            tertiaryColor == cachedTertiary &&
            isDarkMode == cachedDark && cachedHorizShader != null
        ) {
            return
        }
        cachedW = w
        cachedH = h
        cachedPrimary = primaryColor
        cachedSecondary = secondaryColor
        cachedTertiary = tertiaryColor
        cachedDark = isDarkMode
        cachedHorizShader = LinearGradient(0f, 0f, w, 0f, primaryColor, secondaryColor, Shader.TileMode.CLAMP)
        cachedAiRibbonShader = LinearGradient(
            0f, 0f, w, 0f,
            intArrayOf(
                Color.parseColor("#38BDF8"),
                tertiaryColor,
                primaryColor,
                secondaryColor
            ),
            floatArrayOf(0f, 0.36f, 0.70f, 1f),
            Shader.TileMode.CLAMP
        )
        val c0 = Color.argb(if (isDarkMode) 95 else 72, Color.red(primaryColor), Color.green(primaryColor), Color.blue(primaryColor))
        val c1 = Color.argb(if (isDarkMode) 115 else 90, Color.red(secondaryColor), Color.green(secondaryColor), Color.blue(secondaryColor))
        cachedFillShader0 = LinearGradient(0f, h * 0.16f, 0f, h, c0, Color.TRANSPARENT, Shader.TileMode.CLAMP)
        cachedFillShader1 = LinearGradient(0f, h * 0.22f, 0f, h, c1, Color.TRANSPARENT, Shader.TileMode.CLAMP)
        val aiTop = Color.argb(if (isDarkMode) 96 else 72, Color.red(primaryColor), Color.green(primaryColor), Color.blue(primaryColor))
        val aiMid = Color.argb(if (isDarkMode) 48 else 32, Color.red(tertiaryColor), Color.green(tertiaryColor), Color.blue(tertiaryColor))
        cachedAiFillShader = LinearGradient(
            0f, h * 0.30f, 0f, h,
            intArrayOf(aiTop, aiMid, Color.TRANSPARENT),
            floatArrayOf(0f, 0.55f, 1f),
            Shader.TileMode.CLAMP
        )
        cachedEdgeFadeShader = LinearGradient(
            0f, h * 0.72f, 0f, h,
            Color.TRANSPARENT,
            Color.argb(if (isDarkMode) 140 else 95, Color.red(tertiaryColor), Color.green(tertiaryColor), Color.blue(tertiaryColor)),
            Shader.TileMode.CLAMP
        )
        // Unit radial blobs transformed with Matrix inside onDraw (0 allocation per frame!)
        cachedBlob0 = RadialGradient(
            0f, 0f, 1f,
            Color.argb(if (isDarkMode) 150 else 105, Color.red(primaryColor), Color.green(primaryColor), Color.blue(primaryColor)),
            Color.TRANSPARENT,
            Shader.TileMode.CLAMP
        )
        cachedBlob1 = RadialGradient(
            0f, 0f, 1f,
            Color.argb(if (isDarkMode) 145 else 98, Color.red(tertiaryColor), Color.green(tertiaryColor), Color.blue(tertiaryColor)),
            Color.TRANSPARENT,
            Shader.TileMode.CLAMP
        )
        cachedBlob2 = RadialGradient(
            0f, 0f, 1f,
            Color.argb(if (isDarkMode) 135 else 92, 56, 189, 248),
            Color.TRANSPARENT,
            Shader.TileMode.CLAMP
        )
    }

    fun setStyleMode(mode: String) {
        styleMode = mode
        invalidate()
    }

    fun setAiEdgeMode(enabled: Boolean) {
        aiEdgeMode = enabled
        invalidate()
    }

    fun setAccentPalette(hex: String, dark: Boolean) {
        isDarkMode = dark
        val triple = when (hex.uppercase()) {
            "#D97706", "#FF9F0A" -> Triple("#FF9F0A", "#FF453A", "#EC4899") // Amber -> Coral -> Pink
            "#E11D48", "#FF375F" -> Triple("#EC4899", "#F59E0B", "#A855F7") // Ruby -> Gold -> Violet
            "#DB2777" -> Triple("#EC4899", "#FBBF24", "#A855F7")            // FIP Rose -> Gold -> Violet
            "#1B8DC4", "#0A84FF" -> Triple("#38BDF8", "#60A5FA", "#818CF8") // Sapphire -> Sky -> Indigo
            "#059669", "#30D158" -> Triple("#10B981", "#38BDF8", "#6366F1") // Emerald -> Cyan -> Indigo
            "#0D9488" -> Triple("#14B8A6", "#38BDF8", "#A855F7")            // Teal -> Cyan -> Violet
            "#7C3AED", "#BF5AF2", "#4F46E5" -> Triple("#A855F7", "#EC4899", "#6366F1") // Indigo -> Orchid
            "#B91C1C" -> Triple("#EF4444", "#F59E0B", "#A855F7")            // BBC Red -> Amber -> Violet
            "#64748B" -> Triple("#64748B", "#38BDF8", "#818CF8")            // Titanium -> Ice Cyan
            else -> Triple(hex, "#32ADE6", "#A855F7")
        }
        primaryColor = try { Color.parseColor(triple.first) } catch (_: Exception) { Color.parseColor("#0A84FF") }
        secondaryColor = try { Color.parseColor(triple.second) } catch (_: Exception) { Color.parseColor("#32ADE6") }
        tertiaryColor = try { Color.parseColor(triple.third) } catch (_: Exception) { Color.parseColor("#A855F7") }
        invalidate()
    }

    fun setObserving(active: Boolean) {
        animating = active
        if (active && visibility == VISIBLE) {
            postInvalidateOnAnimation()
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        if (animating && visibility == VISIBLE) {
            postInvalidateOnAnimation()
        }
    }

    override fun onWindowVisibilityChanged(visibility: Int) {
        super.onWindowVisibilityChanged(visibility)
        if (visibility == VISIBLE && animating && this.visibility == VISIBLE) {
            postInvalidateOnAnimation()
        }
    }

    override fun onVisibilityChanged(changedView: View, visibility: Int) {
        super.onVisibilityChanged(changedView, visibility)
        if (visibility == VISIBLE && animating && windowVisibility == VISIBLE) {
            postInvalidateOnAnimation()
        }
    }

    override fun onDetachedFromWindow() {
        // Keep animating intent intact across transient detaches; MainActivity controls stop/start cleanly
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        val playing = AudioVisualizerHub.isPlayingLive
        val peak = if (playing) {
            AudioVisualizerHub.snapshotInto(localBands)
        } else {
            AudioVisualizerHub.decayIdle()
            AudioVisualizerHub.snapshotInto(localBands)
        }
        phase += if (playing) 0.068f else 0.018f

        ensureShaders(w, h)
        if (aiEdgeMode) {
            when (styleMode) {
                "bars" -> drawAiBottomBars(canvas, w, h, peak, playing)
                "pulse" -> drawAiBottomPulse(canvas, w, h, peak, playing)
                else -> drawAiBottomAurora(canvas, w, h, peak, playing)
            }
        } else {
            when (styleMode) {
                "bars" -> drawSpectrumBars(canvas, w, h, peak)
                "pulse" -> drawMirrorPulse(canvas, w, h, peak)
                else -> drawAuroraWave(canvas, w, h, peak)
            }
        }

        if (animating) {
            postInvalidateOnAnimation()
        }
    }

    /**
     * Apple Intelligence / Gemini-inspired full-width bottom edge aurora glow.
     * Zero per-frame allocations: radial shaders are moved/scaled via reused Matrix.
     */
    private fun drawAiBottomAurora(canvas: Canvas, w: Float, h: Float, peak: Float, playing: Boolean) {
        val bass = averageBands(0, 6)
        val mid = averageBands(6, 15)
        val high = averageBands(15, 28)
        val energy = (bass * 0.58f + mid * 0.30f + high * 0.12f).coerceIn(0f, 1f)
        val breathScale = (if (playing) 1.0f + energy * 0.42f else 0.86f + 0.08f * sin(phase).toFloat())

        // 1. Soft bottom wash behind blobs
        edgeGlowPaint.shader = cachedEdgeFadeShader
        edgeGlowPaint.alpha = (if (isDarkMode) 115 else 75) + (energy * 65f).toInt()
        canvas.drawRect(0f, h * 0.65f, w, h, edgeGlowPaint)

        // 2. Three drifting luminous aurora blobs anchored beneath the bottom edge
        drawBlob(
            canvas, cachedBlob0,
            cx = w * (0.20f + 0.06f * sin(phase * 0.72f).toFloat()),
            cy = h * (0.98f - 0.10f * bass),
            rx = w * 0.34f * breathScale,
            ry = h * 0.72f * (0.85f + bass * 0.42f),
            alpha = ((if (isDarkMode) 150 else 102) + (bass * 75f).toInt()).coerceAtMost(235)
        )
        drawBlob(
            canvas, cachedBlob1,
            cx = w * (0.50f + 0.08f * cos(phase * 0.58f).toFloat()),
            cy = h * (1.02f - 0.14f * mid),
            rx = w * 0.38f * breathScale,
            ry = h * 0.80f * (0.82f + mid * 0.48f),
            alpha = ((if (isDarkMode) 145 else 96) + (mid * 80f).toInt()).coerceAtMost(235)
        )
        drawBlob(
            canvas, cachedBlob2,
            cx = w * (0.80f - 0.06f * sin(phase * 0.66f + 1.1f).toFloat()),
            cy = h * (0.98f - 0.11f * high),
            rx = w * 0.34f * breathScale,
            ry = h * 0.68f * (0.80f + peak * 0.40f),
            alpha = ((if (isDarkMode) 138 else 90) + (high * 72f).toInt()).coerceAtMost(230)
        )

        // 3. Two silky flowing AI ribbons hovering smoothly near the bottom edge
        val steps = 64
        val ribbonConfigs = arrayOf(
            floatArrayOf(0.68f, 1.35f, 0f, 0.24f + bass * 0.34f, 3.2f, 225f),
            floatArrayOf(0.75f, 2.00f, 1.4f, 0.16f + mid * 0.28f, 1.9f, 155f)
        )
        for (idx in ribbonConfigs.indices) {
            val baseRatio = ribbonConfigs[idx][0]
            val freq = ribbonConfigs[idx][1]
            val phaseOff = ribbonConfigs[idx][2]
            val ampRatio = ribbonConfigs[idx][3]
            val strokeW = ribbonConfigs[idx][4]
            val strokeAlpha = ribbonConfigs[idx][5].toInt()
            val baseY = h * baseRatio
            val amp = h * ampRatio * (if (playing) 1f else 0.42f)

            wavePath.reset()
            fillPath.reset()
            for (i in 0..steps) {
                val t = i.toFloat() / steps
                val x = t * w
                val env = 0.22f + 0.78f * sin(t * PI).toFloat()
                val bandIdx = (t * (AudioVisualizerHub.BAND_COUNT - 1)).toInt()
                val localMod = 0.68f + localBands[bandIdx] * 0.65f
                val y = (baseY - sin(t * PI * freq * 2.0 + phase * (1f + idx * 0.28f) + phaseOff).toFloat() * amp * env * localMod)
                    .coerceIn(h * 0.16f, h - 2f)
                if (i == 0) {
                    wavePath.moveTo(x, y)
                    fillPath.moveTo(x, h)
                    fillPath.lineTo(x, y)
                } else {
                    wavePath.lineTo(x, y)
                    fillPath.lineTo(x, y)
                }
            }
            fillPath.lineTo(w, h)
            fillPath.close()

            if (idx == 0) {
                fillPaint.shader = cachedAiFillShader
                fillPaint.alpha = if (isDarkMode) 175 else 130
                canvas.drawPath(fillPath, fillPaint)
            }
            strokePaint.shader = cachedAiRibbonShader
            strokePaint.strokeWidth = strokeW * resources.displayMetrics.density * 0.48f
            strokePaint.alpha = strokeAlpha
            canvas.drawPath(wavePath, strokePaint)
        }

        // 4. Crisp glowing bottom edge LED line pulsing across the full screen width
        val d = resources.displayMetrics.density
        edgeGlowPaint.shader = cachedAiRibbonShader
        edgeGlowPaint.alpha = ((if (isDarkMode) 140 else 95) + (energy * 90f).toInt()).coerceAtMost(245)
        canvas.drawRect(0f, h - (7f * d + energy * 4f * d), w, h, edgeGlowPaint)
        edgeGlowPaint.alpha = ((if (isDarkMode) 225 else 185) + (energy * 30f).toInt()).coerceAtMost(255)
        canvas.drawRect(0f, h - (2.6f * d), w, h, edgeGlowPaint)
    }

    /**
     * Bottom-anchored equalizer spectrum bars rising from the bottom screen edge.
     * Unified with AI Edge Glow footprint & zero per-frame allocations.
     */
    private fun drawAiBottomBars(canvas: Canvas, w: Float, h: Float, peak: Float, playing: Boolean) {
        val d = resources.displayMetrics.density
        val bass = averageBands(0, 6)
        val mid = averageBands(6, 15)
        val energy = (bass * 0.6f + mid * 0.4f).coerceIn(0f, 1f)

        // Subtle ambient bottom wash behind bars
        edgeGlowPaint.shader = cachedEdgeFadeShader
        edgeGlowPaint.alpha = ((if (isDarkMode) 115 else 75) + (energy * 70f).toInt()).coerceAtMost(215)
        canvas.drawRect(0f, h * 0.56f, w, h, edgeGlowPaint)

        // Rising gradient bars anchored cleanly to y = h
        val count = AudioVisualizerHub.BAND_COUNT
        val padX = w * 0.03f
        val slotW = (w - padX * 2f) / count
        val barW = (slotW * 0.58f).coerceAtLeast(4f * d)
        val minBarH = 5f * d
        val maxBarH = h * (if (playing) 0.72f else 0.22f)

        barPaint.shader = cachedAiRibbonShader
        for (i in 0 until count) {
            val t = i.toFloat() / (count - 1)
            val env = 0.35f + 0.65f * sin(t * PI).toFloat()
            val idleWave = 0.08f + 0.07f * sin(phase * 1.15f + i * 0.42f).toFloat()
            val raw = if (playing) maxOf(idleWave, localBands[i] * 0.88f + peak * 0.14f) else idleWave
            val barH = (maxBarH * raw * env).coerceIn(minBarH, h * 0.86f)
            val cx = padX + i * slotW + slotW * 0.5f

            // Soft glow halo around each bar
            barRect.set(cx - barW * 0.72f, h - barH - 2f * d, cx + barW * 0.72f, h + barW)
            barPaint.alpha = (46 + 48 * raw).toInt().coerceIn(0, 120)
            canvas.drawRoundRect(barRect, barW * 0.72f, barW * 0.72f, barPaint)

            // Crisp luminous core bar
            barRect.set(cx - barW * 0.5f, h - barH, cx + barW * 0.5f, h + barW * 0.5f)
            barPaint.alpha = (165 + 90 * raw).toInt().coerceIn(0, 255)
            canvas.drawRoundRect(barRect, barW * 0.5f, barW * 0.5f, barPaint)
        }

        // Bottom LED baseline anchoring the bars flush to the screen edge
        edgeGlowPaint.shader = cachedAiRibbonShader
        edgeGlowPaint.alpha = ((if (isDarkMode) 190 else 150) + (energy * 65f).toInt()).coerceAtMost(255)
        canvas.drawRect(0f, h - 2.6f * d, w, h, edgeGlowPaint)
    }

    /**
     * Bottom-anchored luminous harmonic bead wave dancing over the bottom LED glow edge.
     */
    private fun drawAiBottomPulse(canvas: Canvas, w: Float, h: Float, peak: Float, playing: Boolean) {
        val d = resources.displayMetrics.density
        val bass = averageBands(0, 6)
        val mid = averageBands(6, 15)
        val energy = (bass * 0.55f + mid * 0.45f).coerceIn(0f, 1f)

        // Soft bottom wash + pulsing central aurora halo
        edgeGlowPaint.shader = cachedEdgeFadeShader
        edgeGlowPaint.alpha = ((if (isDarkMode) 105 else 68) + (energy * 65f).toInt()).coerceAtMost(210)
        canvas.drawRect(0f, h * 0.60f, w, h, edgeGlowPaint)

        drawBlob(
            canvas, cachedBlob1,
            cx = w * (0.50f + 0.08f * sin(phase * 0.62f).toFloat()),
            cy = h * 1.0f,
            rx = w * 0.44f * (1f + energy * 0.30f),
            ry = h * 0.72f * (0.82f + bass * 0.42f),
            alpha = ((if (isDarkMode) 130 else 86) + (energy * 75f).toInt()).coerceAtMost(215)
        )

        // Subtle sweeping harmonic curve anchored above the bottom edge
        val count = AudioVisualizerHub.BAND_COUNT
        val padX = w * 0.04f
        val stepX = (w - padX * 2f) / (count - 1)
        val baseY = h * 0.78f

        wavePath.reset()
        fillPath.reset()
        barPaint.shader = cachedAiRibbonShader
        for (i in 0 until count) {
            val t = i.toFloat() / (count - 1)
            val env = 0.25f + 0.75f * sin(t * PI).toFloat()
            val osc = (0.5f + 0.5f * sin(phase * 1.35f + i * 0.52f).toFloat())
            val liftEnergy = if (playing) (0.14f + localBands[i] * 0.80f + peak * 0.14f) else (0.08f + 0.08f * osc)
            val cy = (baseY - h * 0.50f * liftEnergy * env * (0.65f + 0.35f * osc)).coerceIn(h * 0.18f, h - 8f * d)
            val cx = padX + i * stepX

            if (i == 0) {
                wavePath.moveTo(cx, cy)
                fillPath.moveTo(cx, h)
                fillPath.lineTo(cx, cy)
            } else {
                wavePath.lineTo(cx, cy)
                fillPath.lineTo(cx, cy)
            }
        }
        fillPath.lineTo(w - padX, h)
        fillPath.close()

        fillPaint.shader = cachedAiFillShader
        fillPaint.alpha = if (isDarkMode) 115 else 82
        canvas.drawPath(fillPath, fillPaint)

        strokePaint.shader = cachedAiRibbonShader
        strokePaint.strokeWidth = 1.6f * d
        strokePaint.alpha = 135
        canvas.drawPath(wavePath, strokePaint)

        // Glowing floating beads along the bottom harmonic arc
        for (i in 0 until count) {
            val t = i.toFloat() / (count - 1)
            val env = 0.25f + 0.75f * sin(t * PI).toFloat()
            val osc = (0.5f + 0.5f * sin(phase * 1.35f + i * 0.52f).toFloat())
            val liftEnergy = if (playing) (0.14f + localBands[i] * 0.80f + peak * 0.14f) else (0.08f + 0.08f * osc)
            val cx = padX + i * stepX
            val cy = (baseY - h * 0.50f * liftEnergy * env * (0.65f + 0.35f * osc)).coerceIn(h * 0.18f, h - 8f * d)
            val r = (3.0f + localBands[i] * 4.0f) * d * (0.65f + 0.35f * env)

            // Outer soft glow ring
            barPaint.alpha = 72
            canvas.drawCircle(cx, cy, r * 1.95f, barPaint)
            // Bright luminous core dot
            barPaint.alpha = (180 + 75 * liftEnergy).toInt().coerceIn(0, 255)
            canvas.drawCircle(cx, cy, r * 0.85f, barPaint)
        }

        // Bottom LED bar
        edgeGlowPaint.shader = cachedAiRibbonShader
        edgeGlowPaint.alpha = ((if (isDarkMode) 170 else 125) + (energy * 75f).toInt()).coerceAtMost(255)
        canvas.drawRect(0f, h - 2.6f * d, w, h, edgeGlowPaint)
    }

    private fun drawBlob(
        canvas: Canvas,
        shader: RadialGradient?,
        cx: Float,
        cy: Float,
        rx: Float,
        ry: Float,
        alpha: Int
    ) {
        if (shader == null || rx <= 0f || ry <= 0f) return
        blobMatrix.reset()
        blobMatrix.setScale(rx, ry)
        blobMatrix.postTranslate(cx, cy)
        shader.setLocalMatrix(blobMatrix)
        blobPaint.shader = shader
        blobPaint.alpha = alpha.coerceIn(0, 255)
        canvas.drawOval(cx - rx, cy - ry, cx + rx, cy + ry, blobPaint)
    }

    private fun drawAuroraWave(canvas: Canvas, w: Float, h: Float, peak: Float) {
        val midY = h * 0.56f
        val bass = averageBands(0, 6)
        val mid = averageBands(6, 15)
        val high = averageBands(15, 28)
        val breath = if (AudioVisualizerHub.isPlayingLive) 0.14f else 0.07f

        val layers = listOf(
            0.30f + bass * 0.62f + breath to 1.35f,
            0.24f + mid * 0.58f + breath * 0.7f to 2.05f,
            0.18f + high * 0.45f + peak * 0.25f to 2.85f
        )

        val steps = 56
        layers.forEachIndexed { idx, (ampFactor, freq) ->
            wavePath.reset()
            fillPath.reset()
            val maxAmp = h * 0.42f * ampFactor.coerceIn(0.08f, 0.96f)
            val pShift = phase * (1f + idx * 0.28f) + idx * 1.15f

            for (i in 0..steps) {
                val t = i.toFloat() / steps
                val x = t * w
                val env = sin(t * PI).toFloat()
                val bandIdx = (t * (AudioVisualizerHub.BAND_COUNT - 1)).toInt()
                val localMod = 0.65f + localBands[bandIdx] * 0.75f
                val y = midY + sin(t * PI * freq * 2.0 + pShift).toFloat() * maxAmp * env * localMod
                if (i == 0) {
                    wavePath.moveTo(x, y)
                    fillPath.moveTo(x, h)
                    fillPath.lineTo(x, y)
                } else {
                    wavePath.lineTo(x, y)
                    fillPath.lineTo(x, y)
                }
            }
            fillPath.lineTo(w, h)
            fillPath.close()

            if (idx < 2) {
                fillPaint.shader = if (idx == 0) cachedFillShader0 else cachedFillShader1
                fillPaint.alpha = 255
                canvas.drawPath(fillPath, fillPaint)
            }
            strokePaint.strokeWidth = if (idx == 2) 3.2f else 2.2f
            strokePaint.shader = cachedHorizShader
            strokePaint.alpha = if (idx == 2) 235 else 155
            canvas.drawPath(wavePath, strokePaint)
        }
    }

    private fun drawSpectrumBars(canvas: Canvas, w: Float, h: Float, peak: Float) {
        val count = AudioVisualizerHub.BAND_COUNT
        val padX = w * 0.04f
        val usableW = w - padX * 2f
        val slotW = usableW / count
        val barW = (slotW * 0.56f).coerceAtLeast(4f)
        val centerY = h * 0.5f

        barPaint.shader = cachedHorizShader
        for (i in 0 until count) {
            val t = i.toFloat() / (count - 1)
            val env = 0.45f + 0.55f * sin(t * PI).toFloat()
            val idleWave = 0.08f + 0.05f * sin(phase + i * 0.45f).toFloat()
            val value = maxOf(idleWave, localBands[i] * 0.85f + peak * 0.12f) * env
            val barH = (h * 0.86f * value).coerceAtLeast(barW)
            val cx = padX + i * slotW + slotW * 0.5f
            barRect.set(cx - barW * 0.5f, centerY - barH * 0.5f, cx + barW * 0.5f, centerY + barH * 0.5f)
            barPaint.alpha = (165 + 90 * value).toInt().coerceIn(0, 255)
            canvas.drawRoundRect(barRect, barW * 0.5f, barW * 0.5f, barPaint)
        }
    }

    private fun drawMirrorPulse(canvas: Canvas, w: Float, h: Float, peak: Float) {
        val count = AudioVisualizerHub.BAND_COUNT
        val padX = w * 0.05f
        val stepX = (w - padX * 2f) / (count - 1)
        val centerY = h * 0.5f

        strokePaint.shader = cachedHorizShader
        strokePaint.strokeWidth = 2.5f
        strokePaint.alpha = 110
        canvas.drawLine(padX, centerY, w - padX, centerY, strokePaint)

        barPaint.shader = cachedHorizShader
        for (i in 0 until count) {
            val t = i.toFloat() / (count - 1)
            val env = sin(t * PI).toFloat()
            val osc = cos(phase * 1.4f + i * 0.55f).toFloat()
            val valEnergy = (0.12f + localBands[i] * 0.78f + peak * 0.16f) * env
            val offset = h * 0.38f * valEnergy
            val cx = padX + i * stepX
            val r = (3.5f + localBands[i] * 4.5f).coerceAtMost(8.5f)

            barPaint.alpha = 195
            canvas.drawCircle(cx, centerY - offset * (0.7f + 0.3f * osc), r, barPaint)
            barPaint.alpha = 125
            canvas.drawCircle(cx, centerY + offset * (0.7f + 0.3f * osc), r * 0.78f, barPaint)
        }
    }

    private fun averageBands(start: Int, endExclusive: Int): Float {
        var sum = 0f
        var cnt = 0
        for (i in start until minOf(endExclusive, localBands.size)) {
            sum += localBands[i]
            cnt++
        }
        return if (cnt > 0) sum / cnt else 0f
    }
}
