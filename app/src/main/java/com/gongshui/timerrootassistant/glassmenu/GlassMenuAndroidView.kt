package com.gongshui.timerrootassistant.glassmenu

import android.content.Context
import android.content.res.Configuration
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.RenderNode
import android.os.Build
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import androidx.annotation.RequiresApi
import com.gongshui.timerrootassistant.glassmenu.motion.GlassJelly
import com.gongshui.timerrootassistant.glassmenu.overlay.GlassMenuOverlay
import com.gongshui.timerrootassistant.glassmenu.records.GlassMenuConfigRecord
import com.gongshui.timerrootassistant.glassmenu.records.GlassMenuItemRecord
import com.gongshui.timerrootassistant.glassmenu.records.GlassTriggerConfigRecord
import com.gongshui.timerrootassistant.glassmenu.render.GlassRenderer
import com.gongshui.timerrootassistant.glassmenu.render.GlassSurfaceState
import kotlin.math.abs
import kotlin.math.min

/**
 * The three-dot control, and the anchor the glass menu grows out of.
 *
 * This view is a direct port of rit3zh/expo-glass-custom-menu's trigger.  The
 * trigger's glass is not drawn by the View itself: the overlay samples the
 * window, draws the trigger as a glass surface and owns the menu.  The View
 * only keeps the press state, the three dots and the rectangle the overlay
 * needs.
 */
class GlassMenuAndroidView(context: Context) : View(context) {
    /** Called when a row is chosen. */
    var onItemSelect: ((GlassMenuItemRecord, Int) -> Unit)? = null

    /** Called when the overlay opens or closes the menu. */
    var onMenuOpenChange: ((Boolean) -> Unit)? = null

    private var overlay: GlassMenuOverlay? = null
    private var glassRenderer: Any? = null
    private var contentNode: Any? = null
    private var menuActive = false
    private val density = resources.displayMetrics.density
    internal val jelly = GlassJelly()
    private var pressX = 0f
    private var pressY = 0f
    private var pressTime = 0L
    private var downX = 0f
    private var downY = 0f
    private var moved = false
    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop
    internal val placement = RectF()
    internal var placementAlpha = -1f
    internal var triggerConfig = GlassTriggerConfigRecord()
        set(value) {
            field = value
            overlay?.invalidate()
        }
    internal var config = GlassMenuConfigRecord()
        set(value) {
            field = value
            overlay?.invalidate()
        }

    internal val surfaceState = GlassSurfaceState()
    internal var items: List<GlassMenuItemRecord> = emptyList()
        set(value) {
            field = value
            overlay?.menuSession?.takeIf { it.anchor === this }?.refreshItems()
        }
    internal var glass = true
        set(value) {
            field = value
            refreshDrawing()
        }
    internal var cornerRadius: Float? = null
        set(value) {
            field = value
            overlay?.invalidate()
        }
    internal var colorScheme = "auto"
        set(value) {
            field = value
            overlay?.invalidate()
        }
    internal var menuWidth: Float? = null
    internal var fontFamily: String? = null
    internal var alignment = "auto"

    private val supportsGlass get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

    internal val drawsGlass get() = glass && supportsGlass

    private val overlayDrawsChildren get() = supportsGlass && overlay != null && (glass || menuActive)

    private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG)

    init {
        setWillNotDraw(false)
        isClickable = true
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        val root = rootView as? ViewGroup ?: return
        // The overlay is a child of the app's content, not of the window
        // decor: the decor owns its own layout params and the system bars.
        val host = root.findViewById<ViewGroup>(android.R.id.content) ?: root
        overlay = runCatching {
            GlassMenuOverlay.obtain(host).also { it.register(this) }
        }.getOrNull()
        refreshDrawing()
    }

    override fun onDetachedFromWindow() {
        overlay?.unregister(this)
        overlay = null
        menuActive = false
        if (supportsGlass) releaseGraphics()
        super.onDetachedFromWindow()
    }

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    private fun releaseGraphics() {
        (glassRenderer as? GlassRenderer)?.release()
        glassRenderer = null
        (contentNode as? RenderNode)?.discardDisplayList()
        contentNode = null
    }

    private fun refreshDrawing() {
        invalidate()
        overlay?.invalidate()
    }

    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        if (event.actionMasked == MotionEvent.ACTION_DOWN) {
            pressX = event.x
            pressY = event.y
            downX = event.x
            downY = event.y
            moved = false
            pressTime = SystemClock.uptimeMillis()
        }
        if (event.actionMasked == MotionEvent.ACTION_MOVE) {
            if (abs(event.x - downX) > touchSlop || abs(event.y - downY) > touchSlop) moved = true
        }
        if (drawsGlass) {
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    jelly.down(event.x, event.y)
                    overlay?.requestFrame()
                }
                MotionEvent.ACTION_MOVE -> {
                    jelly.move(event.x, event.y)
                    overlay?.requestFrame()
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    jelly.release()
                    overlay?.requestFrame()
                }
            }
        }
        return super.dispatchTouchEvent(event)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.actionMasked == MotionEvent.ACTION_UP && !moved &&
            SystemClock.uptimeMillis() - pressTime < 900L
        ) {
            open(null, null, null, null)
        }
        return true
    }

    internal fun applyLight(state: GlassSurfaceState, origin: RectF, opacity: Float) {
        val glow = jelly.glowValue * opacity * triggerConfig.shine
        state.pressX = origin.left + jelly.lightPositionX
        state.pressY = origin.top + jelly.lightPositionY
        state.pressRadius = LightRadius * density
        state.poolGain = LightPool * glow
        state.pressLift = LightLift * glow
        state.rimLift = LightRimLift * glow
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        setMeasuredDimension(MeasureSpec.getSize(widthMeasureSpec), MeasureSpec.getSize(heightMeasureSpec))
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) = Unit

    internal fun iconView(slot: Int): View? = null

    override fun dispatchDraw(canvas: Canvas) {
        // While the overlay draws the trigger it draws the recorded content
        // itself; drawing here as well would put a second set of dots on it.
        if (overlayDrawsChildren) return
        drawDots(canvas)
        super.dispatchDraw(canvas)
    }

    private fun drawDots(canvas: Canvas) {
        val dark = isDark()
        if (!supportsGlass || overlay == null) {
            dotPaint.color = if (dark) 0x2EFFFFFF else 0x24000000
            canvas.drawCircle(width / 2f, height / 2f, min(width, height) / 2f, dotPaint)
        }
        dotPaint.color = if (dark) 0xFFF2F2F7.toInt() else 0xFF1C1C1E.toInt()
        val radius = 1.85f * density
        val gap = 5.2f * density
        val centerX = width / 2f
        val centerY = height / 2f
        for (index in -1..1) {
            canvas.drawCircle(centerX + index * gap, centerY, radius, dotPaint)
        }
    }

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    internal fun recordContent(): RenderNode {
        val node = contentNode as? RenderNode ?: RenderNode("GlassMenu.trigger").also { contentNode = it }
        node.setPosition(0, 0, width, height)
        node.setPivotX(0f)
        node.setPivotY(0f)
        node.setScaleX(1f)
        node.setScaleY(1f)
        node.setTranslationX(0f)
        node.setTranslationY(0f)
        node.setRenderEffect(null)
        val recording = node.beginRecording(width, height)
        drawDots(recording)
        super.dispatchDraw(recording)
        node.endRecording()
        return node
    }

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    internal fun renderer(pixelDensity: Float): GlassRenderer =
        glassRenderer as? GlassRenderer
            ?: GlassRenderer(pixelDensity, pixelDensity * FieldStep).also { glassRenderer = it }

    internal fun isDark(): Boolean = when (colorScheme) {
        "dark" -> true
        "light" -> false
        else -> resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
    }

    internal fun cornerRadiusPx(bounds: RectF): Float {
        val capsule = min(bounds.width(), bounds.height()) / 2f
        return min(cornerRadius?.times(density) ?: capsule, capsule)
    }

    internal fun effectiveAlpha(): Float {
        var result = 1f
        var current: View? = this
        while (current != null) {
            result *= current.alpha
            current = current.parent as? View
        }
        return result
    }

    fun open(x: Double?, y: Double?, width: Double?, height: Double?) {
        val target = overlay ?: return
        if (items.isEmpty() || this.width == 0 || this.height == 0) return
        if (menuActive && target.menuSession?.expanded == true) return
        val pressed = if (followsPress) pressedRect(target) else null
        val through = pressed ?: if (x != null && y != null && width != null && height != null) {
            RectF(
                (x * density).toFloat(), (y * density).toFloat(),
                ((x + width) * density).toFloat(), ((y + height) * density).toFloat(),
            )
        } else null
        menuActive = true
        target.open(this, through)
        invalidate()
    }

    internal val followsPress get() = triggerConfig.morphOrigin == MorphFromPress

    private fun pressedRect(target: GlassMenuOverlay): RectF? {
        if (SystemClock.uptimeMillis() - pressTime > PressMemory) return null
        val bounds = RectF()
        target.anchorRect(this, bounds)
        val half = min(bounds.height() / 2f, PressRadius * density)
        val centerX = (bounds.left + pressX).coerceIn(bounds.left + half, bounds.right - half)
        val centerY = (bounds.top + pressY).coerceIn(bounds.top + half, bounds.bottom - half)
        return RectF(centerX - half, centerY - half, centerX + half, centerY + half)
    }

    fun close() {
        overlay?.takeIf { it.menuSession?.anchor === this }?.requestClose()
    }

    internal fun notifySelect(item: GlassMenuItemRecord, index: Int) {
        onItemSelect?.invoke(item, index)
    }

    internal fun notifyOpenChange(open: Boolean) {
        onMenuOpenChange?.invoke(open)
    }

    internal fun onSessionFinished() {
        menuActive = false
        invalidate()
    }

    private companion object {
        const val FieldStep = 4f
        const val PressMemory = 1000L
        const val MorphFromPress = "press"
        const val PressRadius = 22f
        const val LightRadius = 38f
        const val LightLift = .055f
        const val LightPool = .07f
        const val LightRimLift = .3f
    }
}
