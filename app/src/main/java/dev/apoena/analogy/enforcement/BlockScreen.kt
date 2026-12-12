package dev.apoena.analogy.enforcement

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.util.TypedValue
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.WindowManager
import dev.apoena.analogy.R
import android.widget.Button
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
        setBackgroundColor(Color.parseColor("#12100E"))
        setPadding(dp(32), dp(32), dp(32), dp(32))
        isFocusableInTouchMode = true
        isClickable = true

        addView(ImageView(context).apply {
            setImageResource(R.drawable.ic_leaf)
            layoutParams = LinearLayout.LayoutParams(dp(72), dp(72))
                .apply { bottomMargin = dp(28) }
        })
        addView(text("Out of time", 34f, Color.parseColor("#F5F1EA")))
        addView(text("Scan the tag to keep going.", 17f, Color.parseColor("#9A928A")).apply {
            (layoutParams as LinearLayout.LayoutParams).topMargin = dp(12)
        })
        addView(Button(context).apply {
            this.text = "Go home"
            setOnClickListener { onGoHome() }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ).apply { topMargin = dp(40) }
        })

        setOnKeyListener { _, keyCode, _ -> keyCode == KeyEvent.KEYCODE_BACK }
        requestFocus()
    }

    private fun text(value: String, sizeSp: Float, color: Int) = TextView(context).apply {
        this.text = value
        setTextColor(color)
        setTextSize(TypedValue.COMPLEX_UNIT_SP, sizeSp)
        gravity = Gravity.CENTER
        layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT,
            LinearLayout.LayoutParams.WRAP_CONTENT,
        )
    }

    private fun dp(value: Int): Int =
        (value * context.resources.displayMetrics.density).toInt()

    companion object {
        /** False when the system refused the action, which it does during some transitions. */
        fun goHome(service: AccessibilityService): Boolean =
            service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_HOME)
    }
}
