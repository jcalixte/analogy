package dev.apoena.analogy.enforcement

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.util.TypedValue
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.WindowManager
import dev.apoena.analogy.R
import android.widget.Button
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView

/**
 * The full-screen overlay drawn over a Blocked App once the Balance is spent. It offers exactly
 * one exit — Go home — and swallows the back key, so returning to the Blocked App brings it
 * straight back.
 */
class BlockScreen(
    private val context: Context,
    private val onGoHome: () -> Unit,
) {
    private val windowManager = context.getSystemService(WindowManager::class.java)
    private var view: View? = null

    val isShowing: Boolean get() = view != null

    fun show() {
        if (isShowing) return
        val root = buildView()
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.OPAQUE,
        ).apply {
            layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
        }
        runCatching { windowManager.addView(root, params) }
            .onSuccess { view = root }
    }

    fun hide() {
        val existing = view ?: return
        view = null
        runCatching { windowManager.removeView(existing) }
    }

    private fun buildView(): View = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER
        setBackgroundColor(context.getColor(R.color.analogy_background))
        setPadding(dp(GUTTER), dp(GUTTER), dp(GUTTER), dp(GUTTER))
        isFocusableInTouchMode = true
        isClickable = true

        addView(FrameLayout(context).apply {
            layoutParams = LinearLayout.LayoutParams(dp(DIAL), dp(DIAL))
                .apply { bottomMargin = dp(32) }
            addView(SpentDial(context))
            addView(ImageView(context).apply {
                setImageResource(R.drawable.ic_leaf)
                layoutParams = FrameLayout.LayoutParams(dp(LEAF), dp(LEAF), Gravity.CENTER)
            })
        })
        addView(text("Out of time", 40f, R.color.analogy_ink, face(R.font.fraunces_display)))
        addView(text("Scan the Tag to keep going.", 18f, R.color.analogy_ink_soft, face(R.font.figtree_regular)).apply {
            (layoutParams as LinearLayout.LayoutParams).topMargin = dp(12)
        })
        addView(Button(context).apply {
            this.text = "Go home"
            isAllCaps = false
            typeface = face(R.font.figtree_semibold)
            letterSpacing = 0f
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
            setTextColor(context.getColor(R.color.analogy_on_leaf))
            background = pill()
            stateListAnimator = null
            minHeight = dp(BUTTON_HEIGHT)
            minWidth = dp(BUTTON_MIN_WIDTH)
            setPadding(dp(32), 0, dp(32), 0)
            setOnClickListener { onGoHome() }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ).apply { topMargin = dp(40) }
        })

        setOnKeyListener { _, keyCode, _ -> keyCode == KeyEvent.KEYCODE_BACK }
        requestFocus()
    }

    private fun text(value: String, sizeSp: Float, colorRes: Int, face: Typeface) =
        TextView(context).apply {
            this.text = value
            typeface = face
            setTextColor(context.getColor(colorRes))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, sizeSp)
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            )
        }

    /** The one filled shape on the screen, with a ripple so a press visibly lands. */
    private fun pill(): RippleDrawable {
        val shape = GradientDrawable().apply {
            cornerRadius = dp(BUTTON_HEIGHT) / 2f
            setColor(context.getColor(R.color.analogy_leaf))
        }
        val ripple = ColorStateList.valueOf(context.getColor(R.color.analogy_on_leaf)).withAlpha(RIPPLE_ALPHA)
        return RippleDrawable(ripple, shape, shape)
    }

    // A missing font must never be the reason the Block Screen fails to appear.
    private fun face(fontRes: Int): Typeface =
        runCatching { context.resources.getFont(fontRes) }.getOrDefault(Typeface.DEFAULT)

    private fun dp(value: Int): Int =
        (value * context.resources.displayMetrics.density).toInt()

    /** The main screen's dial with nothing lit: sixty minute ticks, none of them left. */
    private class SpentDial(context: Context) : View(context) {
        private val density = resources.displayMetrics.density
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = context.getColor(R.color.analogy_outline)
            strokeWidth = TICK_STROKE * density
            strokeCap = Paint.Cap.ROUND
        }

        init {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT,
            )
        }

        override fun onDraw(canvas: Canvas) {
            val centerX = width / 2f
            val top = paint.strokeWidth
            repeat(TICKS) {
                canvas.drawLine(centerX, top, centerX, top + TICK_LENGTH * density, paint)
                canvas.rotate(360f / TICKS, centerX, height / 2f)
            }
        }
    }

    companion object {
        /** False when the system refused the action, which it does during some transitions. */
        fun goHome(service: AccessibilityService): Boolean =
            service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_HOME)

        private const val GUTTER = 32
        private const val DIAL = 200
        private const val LEAF = 56
        private const val TICKS = 60
        private const val TICK_LENGTH = 12
        private const val TICK_STROKE = 2f
        private const val BUTTON_HEIGHT = 52
        private const val BUTTON_MIN_WIDTH = 168
        private const val RIPPLE_ALPHA = 60
    }
}
