package com.example.personalgoaltracker

import android.content.Context
import android.util.AttributeSet
import android.widget.EditText
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout

/**
 * TextInputEditText that keeps its wrapping TextInputLayout in sync, so Activities can keep
 * toggling `field.visibility` exactly as they did with a plain EditText.
 */
class PgtTextField : TextInputEditText {
    constructor(context: Context) : super(context)
    constructor(context: Context, attrs: AttributeSet?) : super(context, attrs)
    constructor(context: Context, attrs: AttributeSet?, defStyleAttr: Int) : super(context, attrs, defStyleAttr)

    override fun setVisibility(visibility: Int) {
        super.setVisibility(visibility)
        inputLayout()?.visibility = visibility
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        inputLayout()?.visibility = visibility
    }
}

/** Nearest TextInputLayout ancestor (the EditText sits inside an inner FrameLayout). */
fun EditText.inputLayout(): TextInputLayout? {
    var p = parent
    while (p != null) { if (p is TextInputLayout) return p; p = p.parent }
    return null
}

/** Sets the floating label when wrapped in a TextInputLayout, otherwise the plain hint. */
fun EditText.setFieldHint(text: CharSequence) {
    val layout = inputLayout()
    if (layout != null && layout.isHintEnabled) layout.hint = text else hint = text
}
