package com.gongshui.timerrootassistant.splash

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PathMeasure
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import android.graphics.RenderEffect
import android.graphics.Shader
import android.os.Build
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.animation.LinearInterpolator
import android.widget.FrameLayout
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

private const val BG = 0xFF0B0B0B.toInt()
private const val FG = 0xFFF2F2ED.toInt()

class GsSplashView(context: Context) : FrameLayout(context) {
    private var time = 0f
    private var started = false
    /** The opening animation; it is cancelled when the window goes away. */
    private var animator: ValueAnimator? = null
    private val letters = buildLetters()
    private val drops = buildDrops()
    private val liquid = LiquidView(context)

    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 17f
        color = FG
    }
    private val hole = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_OUT)
    }

    init {
        addView(liquid, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
    }

    private fun unit() = min(width * 0.6f / 452f, height * 0.45f / 420f)

    private fun p(a: Float, b: Float, t: Float = time) = ((t - a) / (b - a)).coerceIn(0f, 1f)

    private fun smooth(x: Float) = x * x * (3f - 2f * x)

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        if (started) return
        started = true
        post {
            if (!isAttachedToWindow) return@post
            animator = ValueAnimator.ofFloat(0f, 1.8f).apply {
                // The piece plays faster than it used to: the wait before anything
                // appears was the part that felt like a black screen.
                duration = 1150
                interpolator = LinearInterpolator()
                addUpdateListener {
                    time = it.animatedValue as Float
                    liquid.update()
                    invalidate()
                }
                addListener(object : AnimatorListenerAdapter() {
                    override fun onAnimationEnd(animation: Animator) {
                        post { (parent as? ViewGroup)?.removeView(this@GsSplashView) }
                    }
                })
                start()
            }
        }
    }

    override fun onDetachedFromWindow() {
        // An animation that keeps running holds the view and keeps it
        // drawing; the window is gone, so the piece is over.
        animator?.cancel()
        animator = null
        super.onDetachedFromWindow()
    }

    override fun onTouchEvent(event: MotionEvent) = true

    override fun dispatchDraw(canvas: Canvas) {
        if (width == 0 || height == 0) return
        val w = width.toFloat()
        val h = height.toFloat()
        val s = unit()
        if (s <= 0f) return
        val k = p(1.25f, 1.8f)
        val zoomEnd = max(1f, w * 1.2f / (8f * s))
        val z = zoomEnd.pow(k.pow(1.6f))
        val pan = smooth(p(0f, 0.5f, k))
        // 镜头对准第一个 O 的中心
        val startX = w / 2f + (553f - 512f) * s
        val focusX = startX + (w / 2f - startX) * pan

        val save = canvas.saveLayer(0f, 0f, w, h, null)
        canvas.drawColor(BG)

        canvas.save()
        canvas.scale(z, z, focusX, h / 2f)
        canvas.translate(focusX - startX, 0f)
        super.dispatchDraw(canvas)
        canvas.restore()

        canvas.translate(focusX, h / 2f)
        canvas.scale(s * z, s * z)
        canvas.translate(-553f, -512f)

        stroke.alpha = (255 * smooth(p(0.04f, 0.46f))).toInt()
        for (path in letters) canvas.drawPath(path, stroke)

        if (k > 0f) {
            hole.alpha = (255 * p(0f, 0.35f, k)).toInt()
            canvas.drawRoundRect(549f, 319f, 557f, 705f, 4f, 4f, hole)
        }
        canvas.restoreToCount(save)
    }

    private inner class LiquidView(context: Context) : View(context) {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = FG }

        fun update() {
            alpha = 1f - smooth(p(1.0f, 1.2f))
            visibility = if (time < 1.2f) View.VISIBLE else View.INVISIBLE
            if (Build.VERSION.SDK_INT >= 31) {
                val r = 11f * unit() * (1f - smooth(p(0.65f, 1.1f)))
                setRenderEffect(if (r > 0.5f) gooey(r) else null)
            }
            invalidate()
        }

        private fun gooey(r: Float): RenderEffect {
            val matrix = ColorMatrix(
                floatArrayOf(
                    0f, 0f, 0f, 0f, 242f,
                    0f, 0f, 0f, 0f, 242f,
                    0f, 0f, 0f, 0f, 237f,
                    0f, 0f, 0f, 24f, -2400f,
                ),
            )
            return RenderEffect.createColorFilterEffect(
                ColorMatrixColorFilter(matrix),
                RenderEffect.createBlurEffect(r, r, Shader.TileMode.DECAL),
            )
        }

        override fun onDraw(canvas: Canvas) {
            val s = unit()
            if (s <= 0f) return
            canvas.translate(width / 2f, height / 2f)
            canvas.scale(s, s)
            canvas.translate(-512f, -512f)
            for (d in drops) {
                val x = p(d.delay, d.delay + d.dur)
                if (x <= 0f) continue
                val e = 1f - (1f - x).pow(3)
                val u = 1f - e
                val px = u * u * d.sx + 2 * u * e * d.cx + e * e * d.tx
                val py = u * u * d.sy + 2 * u * e * d.cy + e * e * d.ty
                val radius = (d.r + (9f - d.r) * e) * min(1f, x * 5f)
                canvas.drawCircle(px, py, radius, paint)
            }
        }
    }

    private class Drop(
        val sx: Float, val sy: Float, val cx: Float, val cy: Float,
        val tx: Float, val ty: Float, val r: Float,
        val delay: Float, val dur: Float,
    )

    private fun buildDrops(): List<Drop> {
        val rnd = Random(7)
        val list = ArrayList<Drop>()
        val pos = FloatArray(2)
        for (path in letters) {
            val pm = PathMeasure(path, false)
            do {
                var d = 0f
                while (d <= pm.length) {
                    pm.getPosTan(d, pos, null)
                    val tx = pos[0]
                    val ty = pos[1]
                    val a = rnd.nextFloat() * 2f * PI.toFloat()
                    val dist = 90f + rnd.nextFloat() * 260f
                    val sx = 512f + (tx - 512f) * 0.5f + cos(a) * dist
                    val sy = ty + sin(a) * dist + 160f
                    // 控制点侧向偏移，形成旋涡流动
                    val cx = (sx + tx) / 2f - (ty - sy) * 0.35f
                    val cy = (sy + ty) / 2f + (tx - sx) * 0.35f
                    val delay = (722f - ty) / 420f * 0.2f + rnd.nextFloat() * 0.1f
                    list.add(
                        Drop(
                            sx, sy, cx, cy, tx, ty,
                            5f + rnd.nextFloat() * 12f,
                            delay,
                            0.55f + rnd.nextFloat() * 0.18f,
                        ),
                    )
                    d += 9f
                }
            } while (pm.nextContour())
        }
        return list
    }

    private fun buildLetters(): List<Path> {
        fun arc(cx: Float, cy: Float) = RectF(cx - 12.5f, cy - 12.5f, cx + 12.5f, cy + 12.5f)

        val g = Path().apply {
            moveTo(319.5f, 407f)
            lineTo(319.5f, 323f)
            arcTo(arc(307f, 323f), 0f, -180f)
            lineTo(294.5f, 701f)
            arcTo(arc(307f, 701f), 180f, -180f)
            lineTo(319.5f, 520.5f)
            lineTo(304f, 520.5f)
        }
        val letterS = Path().apply {
            moveTo(401.5f, 398f)
            lineTo(401.5f, 323f)
            arcTo(arc(389f, 323f), 0f, -180f)
            lineTo(376.5f, 512.5f)
            lineTo(401.5f, 512.5f)
            lineTo(401.5f, 701f)
            arcTo(arc(389f, 701f), 0f, 180f)
            lineTo(376.5f, 625f)
        }
        val r = Path().apply {
            moveTo(458.5f, 722f)
            lineTo(458.5f, 310.5f)
            lineTo(471f, 310.5f)
            arcTo(arc(471f, 323f), 270f, 90f)
            lineTo(483.5f, 500f)
            lineTo(475f, 512.5f)
            lineTo(465f, 512.5f)
            moveTo(483.5f, 512f)
            lineTo(483.5f, 722f)
        }
        fun o(left: Float) = Path().apply {
            addRoundRect(left, 310.5f, left + 25f, 713.5f, 12.5f, 12.5f, Path.Direction.CW)
        }
        val t = Path().apply {
            moveTo(696f, 310.5f)
            lineTo(738f, 310.5f)
            moveTo(717.5f, 318f)
            lineTo(717.5f, 722f)
        }
        return listOf(g, letterS, r, o(540.5f), o(622.5f), t)
    }
}
