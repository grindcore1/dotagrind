package ru.student.dota.grind.ui

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.text.InputFilter
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import kotlin.math.roundToInt

internal object Ui {
    val ink = Color.rgb(235, 241, 238)
    val quiet = Color.rgb(166, 183, 180)
    val background = Color.rgb(16, 20, 22)
    val sheet = Color.rgb(25, 34, 36)
    val stroke = Color.rgb(60, 77, 78)
    val lime = Color.rgb(189, 235, 117)
    val coral = Color.rgb(255, 155, 141)
    val aqua = Color.rgb(131, 215, 216)

    fun dp(context: Context, value: Int) = (value * context.resources.displayMetrics.density).roundToInt()

    fun column(context: Context) = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }

    fun row(context: Context) = LinearLayout(context).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
    }

    fun text(context: Context, value: String, size: Int, color: Int = ink, bold: Boolean = false) =
        TextView(context).apply {
            text = value
            textSize = size.toFloat()
            setTextColor(color)
            if (bold) setTypeface(Typeface.DEFAULT, Typeface.BOLD)
        }

    fun portrait(context: Context, artwork: Artwork, source: String, fallback: String,
                 size: Int, backup: String = ""): Pair<FrameLayout, ImageView> {
        val pixels = dp(context, size)
        val container = FrameLayout(context).apply {
            layoutParams = LinearLayout.LayoutParams(pixels, pixels)
            background = panel(context, Ui.background, 8, stroke)
            clipToOutline = true
        }
        val placeholder = text(context, fallback.trim().take(2).uppercase(), 13, quiet, true).apply {
            gravity = Gravity.CENTER
        }
        container.addView(placeholder, FrameLayout.LayoutParams(-1, -1))
        val view = ImageView(context).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }
        container.addView(view, FrameLayout.LayoutParams(-1, -1))
        artwork.show(view, source, backup)
        return container to view
    }

    fun number(value: Int?): String = value?.let {
        java.text.NumberFormat.getIntegerInstance(java.util.Locale.forLanguageTag("ru")).format(it)
    } ?: "—"

    fun percent(value: Double?): String = value?.let {
        String.format(java.util.Locale.forLanguageTag("ru"), "%.1f%%", it)
    } ?: "—"

    fun button(context: Context, title: String, primary: Boolean = false) = Button(context).apply {
        text = title
        isAllCaps = false
        gravity = Gravity.CENTER
        textSize = 14f
        setTypeface(Typeface.DEFAULT, Typeface.BOLD)
        setTextColor(if (primary) Ui.background else ink)
        minimumWidth = 0
        minWidth = 0
        minHeight = dp(context, 48)
        stateListAnimator = null
        background = RippleDrawable(
            ColorStateList.valueOf(0x24FFFFFF),
            panel(context, if (primary) lime else sheet, 12),
            null,
        )
        padding(this, 12, 8)
    }

    fun input(context: Context, hintText: String, numeric: Boolean = false, live: Boolean = false) =
        EditText(context).apply {
            inputType = if (numeric) InputType.TYPE_CLASS_NUMBER else InputType.TYPE_CLASS_TEXT
            setSingleLine(true)
            hint = hintText
            setTextColor(ink)
            setHintTextColor(quiet)
            textSize = 15f
            minHeight = dp(context, 50)
            filters = arrayOf(InputFilter.LengthFilter(if (numeric) 19 else 64))
            if (!live) imeOptions = EditorInfo.IME_ACTION_SEARCH
            background = panel(context, Ui.background, 12, stroke)
            padding(this, 14, 8)
        }

    fun panel(context: Context, color: Int = sheet, radius: Int = 16, border: Int = 0) =
        GradientDrawable().apply {
            setColor(color)
            cornerRadius = dp(context, radius).toFloat()
            if (border != 0) setStroke(dp(context, 1), border)
        }

    fun padding(view: View, horizontal: Int, vertical: Int) {
        val x = dp(view.context, horizontal)
        val y = dp(view.context, vertical)
        view.setPadding(x, y, x, y)
    }

    fun add(parent: LinearLayout, view: View, margin: Int = 0) {
        val params = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        params.topMargin = dp(parent.context, margin)
        parent.addView(view, params)
    }

    fun weight(parent: LinearLayout, view: View, firstMargin: Int = 0, value: Float = 1f) {
        val params = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, value)
        params.marginStart = dp(parent.context, firstMargin)
        parent.addView(view, params)
    }

    fun addRight(row: LinearLayout, view: View) {
        val params = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        params.marginStart = dp(row.context, 7)
        row.addView(view, params)
    }

    fun card(context: Context) = column(context).also {
        it.background = panel(context)
        padding(it, 15, 13)
    }
}
