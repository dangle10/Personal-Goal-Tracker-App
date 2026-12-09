package com.example.personalgoaltracker

import android.os.Bundle
import android.view.View
import android.view.WindowManager
import android.widget.*
import androidx.appcompat.app.AppCompatActivity

class LoginActivity : AppCompatActivity() {
    private var mode = 0 // 0 login, 1 register, 2 recovery
    private var busy = false
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (PgtSession.account(this) != null) { PgtSession.openRoot(this, HomeActivity::class.java); return }
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        setContentView(R.layout.activity_login)
        mode = savedInstanceState?.getInt("mode") ?: 0
        val name = findViewById<EditText>(R.id.authName)
        val user = findViewById<EditText>(R.id.authUser)
        val password = findViewById<EditText>(R.id.authPassword)
        val confirm = findViewById<EditText>(R.id.authConfirm)
        val recovery = findViewById<EditText>(R.id.authRecovery)
        val submit = findViewById<Button>(R.id.authSubmit)
        val switch = findViewById<Button>(R.id.authSwitch)
        val forgot = findViewById<Button>(R.id.authForgot)
        val error = findViewById<TextView>(R.id.authError)
        fun render() {
            name.visibility = if(mode == 1) View.VISIBLE else View.GONE
            confirm.visibility = if(mode != 0) View.VISIBLE else View.GONE
            recovery.visibility = if(mode == 2) View.VISIBLE else View.GONE
            forgot.visibility = if(mode == 0) View.VISIBLE else View.GONE
            findViewById<TextView>(R.id.authTitle).text = when(mode) { 1 -> "Tạo tài khoản"; 2 -> "Quên mật khẩu"; else -> "Chào mừng trở lại" }
            findViewById<TextView>(R.id.authSubtitle).text = when(mode) { 1 -> "Bắt đầu hành trình của bạn"; 2 -> "Dùng mã khôi phục đã lưu để đặt mật khẩu mới"; else -> "Đăng nhập để tiếp tục mục tiêu của bạn" }
            password.setFieldHint(if(mode == 2) "Mật khẩu mới" else "Mật khẩu")
            submit.text = when(mode) { 1 -> "Tạo tài khoản"; 2 -> "Đặt lại mật khẩu"; else -> "Đăng nhập" }
            switch.text = if(mode == 0) "Chưa có tài khoản? Đăng ký" else "Quay lại đăng nhập"
            error.text = ""
        }
        fun changeMode(next: Int) { mode = next; password.text.clear(); confirm.text.clear(); recovery.text.clear(); render() }
        render()
        switch.setOnClickListener { changeMode(if(mode == 0) 1 else 0) }
        forgot.setOnClickListener { changeMode(2) }
        submit.setOnClickListener {
            if(busy) return@setOnClickListener
            val u = user.text.toString().trim(); val n = name.text.toString().trim(); val p = password.text.toString(); val code = recovery.text.toString(); val action = mode
            if(u.isBlank() || p.isBlank()) { error.text = "Nhập tài khoản và mật khẩu"; return@setOnClickListener }
            if(action != 0 && p != confirm.text.toString()) { error.text = "Mật khẩu nhập lại không khớp"; return@setOnClickListener }
            busy = true; submit.isEnabled = false; switch.isEnabled = false; forgot.isEnabled = false; error.text = "Đang xử lý…"
            Thread {
                val result = runCatching {
                    PgtAccounts(applicationContext).use { db ->
                        when(action) {
                            1 -> { val fresh = PgtAccounts.newRecoveryCode(); Pair(db.register(u,n,p,fresh), fresh) }
                            2 -> Pair(null, db.resetPassword(u,code,p))
                            else -> Pair(db.login(u,p) ?: error("Sai tên tài khoản hoặc mật khẩu"), null)
                        }
                    }
                }
                runOnUiThread {
                    if(isFinishing || isDestroyed) return@runOnUiThread
                    busy = false; submit.isEnabled = true; switch.isEnabled = true; forgot.isEnabled = true
                    result.onSuccess { (account, fresh) ->
                        password.text.clear(); confirm.text.clear(); recovery.text.clear(); error.text = ""
                        if(account != null) {
                            val enter = { PgtSession.signIn(this,account); PgtSession.openRoot(this,HomeActivity::class.java) }
                            if(fresh != null) RecoveryUi.show(this,fresh,enter) else enter()
                        } else {
                            changeMode(0)
                            if(fresh != null) RecoveryUi.show(this,fresh) { error.text = "Đã đặt lại mật khẩu. Hãy đăng nhập." }
                        }
                    }.onFailure { e -> error.text = if(e is IllegalArgumentException || e is IllegalStateException) e.message ?: "Không thành công" else "Không thể mở dữ liệu tài khoản" }
                }
            }.start()
        }
    }
    override fun onSaveInstanceState(outState: Bundle) { outState.putInt("mode",mode); super.onSaveInstanceState(outState) }
}
