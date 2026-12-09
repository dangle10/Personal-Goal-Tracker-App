package com.example.personalgoaltracker

import android.content.Context
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AlertDialog

object RecoveryUi {
    fun show(context: Context, code: String, done: () -> Unit = {}) {
        val box = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(PgtForms.dp(context, 24), PgtForms.dp(context, 8), PgtForms.dp(context, 24), PgtForms.dp(context, 8))
            addView(PgtForms.label(context, "Lưu mã này ở nơi an toàn bên ngoài ứng dụng. Mã chỉ hiển thị lần này và có thể dùng để đặt lại mật khẩu. Mã cũ (nếu có) đã hết hiệu lực."))
            addView(TextView(context).apply {
                text = code.split("-").chunked(4).joinToString("\n") { it.joinToString("-") }
                textSize = 19f; typeface = android.graphics.Typeface.MONOSPACE
                setTextColor(0xFF1D4ED8.toInt()); setTextIsSelectable(true)
                setPadding(0, PgtForms.dp(context,16), 0, PgtForms.dp(context,16))
            })
        }
        val d = AlertDialog.Builder(context).setTitle("Mã khôi phục của bạn").setView(box)
            .setCancelable(false).setPositiveButton("Tôi đã lưu mã") { _, _ -> done() }.create()
        d.window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        d.show()
        d.window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
    }
}
