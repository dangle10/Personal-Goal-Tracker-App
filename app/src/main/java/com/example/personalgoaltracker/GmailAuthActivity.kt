package com.example.personalgoaltracker

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.View
import android.view.WindowManager
import android.widget.*
import androidx.appcompat.app.AppCompatActivity

class GmailAuthActivity : AppCompatActivity() {
    // 0 login, 1 register, 2 forgot password (link in email)
    private var mode = 0
    private var busy = false
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (PgtSession.account(this) != null) { PgtSession.openRoot(this, HomeActivity::class.java); return }
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        setContentView(R.layout.activity_gmail_auth)
        mode = savedInstanceState?.getInt("mode")?.coerceIn(0,2) ?: 0
        val name = findViewById<EditText>(R.id.authName)
        val email = findViewById<EditText>(R.id.authUser)
        val password = findViewById<EditText>(R.id.authPassword)
        val confirm = findViewById<EditText>(R.id.authConfirm)
        val submit = findViewById<Button>(R.id.authSubmit)
        val switch = findViewById<Button>(R.id.authSwitch)
        val forgot = findViewById<Button>(R.id.authForgot)
        val resend = findViewById<Button>(R.id.authResend)
        val offline = findViewById<Button>(R.id.authOffline)
        val message = findViewById<TextView>(R.id.authError)
        val title = findViewById<TextView>(R.id.authTitle)
        val subtitle = findViewById<TextView>(R.id.authSubtitle)
        fun showMessage(s: String, good: Boolean = false) {
            message.setTextColor(Color.parseColor(if(good) "#15803D" else "#B91C1C")); message.text = s
        }
        fun render() {
            name.visibility = if(mode == 1) View.VISIBLE else View.GONE
            password.visibility = if(mode != 2) View.VISIBLE else View.GONE
            confirm.visibility = if(mode == 1) View.VISIBLE else View.GONE
            forgot.visibility = if(mode == 0) View.VISIBLE else View.GONE
            resend.visibility = if(mode == 0) View.VISIBLE else View.GONE
            offline.visibility = if(mode == 0) View.VISIBLE else View.GONE
            title.text = listOf("Đăng nhập Gmail", "Đăng ký tài khoản", "Quên mật khẩu")[mode]
            subtitle.text = listOf("Dùng Gmail và mật khẩu ứng dụng", "Xác minh tài khoản qua đường dẫn gửi đến Gmail", "Nhập Gmail đã đăng ký để nhận đường dẫn đặt lại mật khẩu")[mode]
            submit.text = listOf("Đăng nhập", "Đăng ký và gửi email", "Gửi email đặt lại mật khẩu")[mode]
            switch.text = if(mode == 0) "Chưa có tài khoản? Đăng ký" else "Quay lại đăng nhập"
            resend.text = "Gửi lại email xác minh"
        }
        fun changeMode(next: Int, text: String = "") {
            mode = next; password.text.clear(); confirm.text.clear(); render(); showMessage(text,true)
        }
        fun setBusy(value: Boolean) {
            busy = value
            listOf<View>(name,email,password,confirm,submit,switch,forgot,resend,offline).forEach { it.isEnabled = !value }
            if(value) showMessage("Đang kết nối Firebase…",true)
        }
        fun <T> execute(action: () -> T, success: (T) -> Unit) {
            if(busy) return
            setBusy(true)
            Thread {
                val result = runCatching { action() }
                runOnUiThread {
                    if(isFinishing || isDestroyed) return@runOnUiThread
                    setBusy(false)
                    result.onSuccess(success).onFailure { showMessage(it.message ?: "Không thành công. Thử lại sau.") }
                }
            }.start()
        }
        fun enter(account: PgtAccount) {
            password.text.clear(); confirm.text.clear()
            PgtSession.signIn(this,account); PgtSession.openRoot(this, HomeActivity::class.java)
        }
        render()
        switch.setOnClickListener { changeMode(if(mode == 0) 1 else 0) }
        forgot.setOnClickListener { changeMode(2) }
        offline.setOnClickListener { startActivity(Intent(this,LoginActivity::class.java)) }
        resend.setOnClickListener {
            val u = email.text.toString(); val p = password.text.toString()
            execute({ PgtCloudAuth(applicationContext).resendSignup(u,p) }) { sent ->
                showMessage(if(sent) "Đã yêu cầu gửi lại email xác minh. Mở đường dẫn trong Gmail, kể cả thư rác, rồi đăng nhập." else "Gmail đã xác minh. Bạn có thể đăng nhập ngay.", true)
            }
        }
        submit.setOnClickListener {
            val u = email.text.toString(); val n = name.text.toString(); val p = password.text.toString()
            if(mode == 1 && p != confirm.text.toString()) { confirm.error = "Mật khẩu nhập lại không khớp"; return@setOnClickListener }
            when(mode) {
                0 -> execute({ val identity = PgtCloudAuth(applicationContext).signIn(u,p); PgtAccounts(applicationContext).use { it.cloudAccount(identity) } }, ::enter)
                1 -> execute({ PgtCloudAuth(applicationContext).signUp(u,n,p) }) {
                    changeMode(0,"Đã tạo tài khoản và yêu cầu gửi email xác minh. Mở liên kết trong Gmail rồi quay lại đăng nhập. Kiểm tra cả thư rác.")
                }
                2 -> execute({ PgtCloudAuth(applicationContext).sendRecovery(u) }) {
                    changeMode(0,"Nếu Gmail đã đăng ký, Firebase sẽ gửi đường dẫn đặt lại mật khẩu. Mở thư, đặt mật khẩu mới trên trình duyệt rồi đăng nhập lại.")
                }
            }
        }
    }
    override fun onSaveInstanceState(outState: Bundle) { outState.putInt("mode",mode); super.onSaveInstanceState(outState) }
}
