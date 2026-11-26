package com.livesubtitle.app.subtitle

import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import com.livesubtitle.app.core.SubtitleStyle

/**
 * 悬浮字幕窗。
 * 关键行为：每次新句子到达，先清空旧内容，再显示新句子。
 * 不累积、不堆叠、不拉长。符合用户要求。
 * 支持拖动、大小、颜色、透明度调整。
 */
class SubtitleOverlay(private val context: Context) {
    private val wm = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private var rootView: View? = null
    private var originalText: TextView? = null
    private var translatedText: TextView? = null
    private var params: WindowManager.LayoutParams? = null
    private var style: SubtitleStyle = SubtitleStyle()
    private var shown = false

    fun show(initialStyle: SubtitleStyle) {
        style = initialStyle
        if (shown) {
            applyStyle(initialStyle)
            return
        }
        buildView()
        addView()
        shown = true
    }

    private fun buildView() {
        val density = context.resources.displayMetrics.density
        val padding = (14 * density).toInt()

        originalText = TextView(context).apply {
            textSize = style.textSize - 4f
            setTextColor(adjustAlpha(style.textColor, 0.75f))
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }
        translatedText = TextView(context).apply {
            textSize = style.textSize
            setTextColor(style.textColor)
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = (4 * density).toInt() }
        }

        val container = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(padding, padding, padding, padding)
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                setColor(style.bgColor)
                cornerRadius = style.cornerRadius * density
            }
            addView(originalText)
            addView(translatedText)
        }
        rootView = container

        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }
        params = WindowManager.LayoutParams(
            (style.widthDp * density).toInt(),
            WindowManager.LayoutParams.WRAP_CONTENT,
            type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            y = if (style.positionY >= 0) style.positionY else
                (context.resources.displayMetrics.heightPixels * 0.72f).toInt()
        }

        attachDrag(container)
    }

    private fun attachDrag(view: View) {
        var initialX = 0
        var initialY = 0
        var initialTouchX = 0f
        var initialTouchY = 0f
        view.setOnTouchListener { v, event ->
            val p = params ?: return@setOnTouchListener false
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = p.x; initialY = p.y
                    initialTouchX = event.rawX; initialTouchY = event.rawY
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    p.x = initialX + (event.rawX - initialTouchX).toInt()
                    p.y = initialY + (event.rawY - initialTouchY).toInt()
                    try { wm.updateViewLayout(v, p) } catch (_: Exception) {}
                    true
                }
                else -> false
            }
        }
    }

    private fun addView() {
        val v = rootView ?: return
        val p = params ?: return
        try { wm.addView(v, p) } catch (e: Exception) {
            android.util.Log.e("SubtitleOverlay", "addView failed", e)
        }
    }

    /** 一句一现：清空旧句，显示新句 */
    fun setText(original: String, translated: String, showOriginal: Boolean) {
        originalText?.text = if (showOriginal) original else ""
        originalText?.visibility = if (showOriginal && original.isNotBlank()) View.VISIBLE else View.GONE
        translatedText?.text = translated
    }

    fun setPartial(text: String, showOriginal: Boolean) {
        if (showOriginal) originalText?.text = text
    }

    fun applyStyle(newStyle: SubtitleStyle) {
        style = newStyle
        val density = context.resources.displayMetrics.density
        translatedText?.textSize = newStyle.textSize
        originalText?.textSize = newStyle.textSize - 4f
        translatedText?.setTextColor(newStyle.textColor)
        originalText?.setTextColor(adjustAlpha(newStyle.textColor, 0.75f))
        (rootView?.background as? GradientDrawable)?.let {
            it.setColor(newStyle.bgColor)
            it.cornerRadius = newStyle.cornerRadius * density
        }
        params?.let {
            it.width = (newStyle.widthDp * density).toInt()
            try { wm.updateViewLayout(rootView, it) } catch (_: Exception) {}
        }
    }

    fun hide() {
        if (!shown) return
        try { rootView?.let { wm.removeView(it) } } catch (_: Exception) {}
        rootView = null
        shown = false
    }

    private fun adjustAlpha(color: Int, factor: Float): Int {
        val a = (Color.alpha(color) * factor).toInt()
        return Color.argb(a, Color.red(color), Color.green(color), Color.blue(color))
    }

    fun currentPositionY(): Int = params?.y ?: -1
}
