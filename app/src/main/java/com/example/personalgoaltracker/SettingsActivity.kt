package com.example.personalgoaltracker

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.*
import androidx.appcompat.app.AlertDialog

class SettingsActivity : PgtUiActivity() {
    private val store by lazy { PgtStore.get(this) }
    override fun onCreate(savedInstanceState:Bundle?) {
        super.onCreate(savedInstanceState); if(!PgtSession.ensure(this))return; setupUi(R.layout.activity_settings)
        val prefs=PgtSession.settings(this)
        val account=PgtSession.account(this)
        findViewById<TextView>(R.id.pgtAccountName).text=account?.let { "${it.name} · ${it.username}" } ?: "Tài khoản offline"
        findViewById<Button>(R.id.pgtLogout).setOnClickListener {
            AlertDialog.Builder(this).setTitle("Đăng xuất?").setMessage("Dữ liệu vẫn được lưu trên thiết bị.").setNegativeButton("Hủy",null).setPositiveButton("Đăng xuất"){_,_->PgtSession.signOut(this);PgtSession.openRoot(this,GmailAuthActivity::class.java)}.show()
        }
        findViewById<Button>(R.id.pgtChangePassword).setOnClickListener { account?.let{changePassword(it)} }
        findViewById<Button>(R.id.pgtRecoveryCode).apply {
            visibility = if (account?.cloud == true) android.view.View.GONE else android.view.View.VISIBLE
            setOnClickListener { account?.let { recoveryCode(it) } }
        }
        fun toggle(id:Int,key:String) {
            val s=findViewById<Switch>(id)
            s.isChecked=prefs.getBoolean(key,true)
            s.setOnCheckedChangeListener { _,value ->
                prefs.edit().putBoolean(key,value).apply()
                if(value) permission()
                PgtReminder.start(this)
            }
        }
        toggle(R.id.pgtRemindTasks,PgtReminder.TASKS)
        toggle(R.id.pgtRemindRisk,PgtReminder.RISK)
        findViewById<Button>(R.id.pgtUiData).setOnClickListener {
            PgtForms.confirm(this,"Xóa vĩnh viễn mọi mục tiêu, công việc, lịch và nhật ký? Hãy sao lưu trước.") {
                store.clear(); PgtReminder.clearSent(this); toast("Đã xóa dữ liệu")
            }
        }
        findViewById<Button>(R.id.pgtUiBackup).setOnClickListener {
            startActivityForResult(Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE); type="application/json"
                putExtra(Intent.EXTRA_TITLE,"pgt-${PgtDates.today()}.json")
            },801)
        }
        findViewById<Button>(R.id.pgtUiRestore).setOnClickListener {
            AlertDialog.Builder(this).setTitle("Khôi phục dữ liệu")
                .setMessage("Bản sao JSON sẽ thay thế toàn bộ dữ liệu hiện tại. Nên sao lưu trước khi tiếp tục.")
                .setNegativeButton("Hủy",null).setPositiveButton("Chọn tệp") { _,_ ->
                    startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                        addCategory(Intent.CATEGORY_OPENABLE); type="*/*"
                    },803)
                }.show()
        }
        if(prefs.getBoolean(PgtReminder.TASKS,true)||prefs.getBoolean(PgtReminder.RISK,true)) permission()
    }
    private fun recoveryCode(account: PgtAccount) {
        val input = EditText(this).apply { hint = "Mật khẩu hiện tại"; inputType = 129; setSingleLine(); isSaveEnabled = false }
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(PgtForms.dp(this@SettingsActivity,24),0,PgtForms.dp(this@SettingsActivity,24),0); addView(input) }
        val dialog = AlertDialog.Builder(this).setTitle("Tạo mã khôi phục")
            .setMessage("Mã cũ sẽ hết hiệu lực. Hãy lưu mã mới ở nơi an toàn.").setView(box)
            .setNegativeButton("Hủy",null).setPositiveButton("Tạo mã",null).create()
        dialog.setOnShowListener {
            val button = dialog.getButton(AlertDialog.BUTTON_POSITIVE)
            button.setOnClickListener {
                val password = input.text.toString(); button.isEnabled = false; dialog.setCancelable(false); dialog.getButton(AlertDialog.BUTTON_NEGATIVE).isEnabled = false
                Thread {
                    val result = runCatching { PgtAccounts(applicationContext).use { it.issueRecovery(account,password) } }
                    runOnUiThread {
                        if(!isFinishing && !isDestroyed) {
                            button.isEnabled = true; dialog.setCancelable(true); dialog.getButton(AlertDialog.BUTTON_NEGATIVE).isEnabled = true
                            result.onSuccess { input.text.clear(); dialog.dismiss(); RecoveryUi.show(this,it) }.onFailure { input.error = it.message ?: "Không thể tạo mã" }
                        }
                    }
                }.start()
            }
        }; dialog.show()
    }
    private fun changePassword(account:PgtAccount) {
        val box=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(24,8,24,8)}
        fun field(label:String)=EditText(this).apply{hint=label;inputType=129;box.addView(this)}
        val old=field("Mật khẩu hiện tại");val next=field("Mật khẩu mới (tối thiểu 8 ký tự)");val confirm=field("Nhập lại mật khẩu mới")
        val d=AlertDialog.Builder(this).setTitle("Đổi mật khẩu").setView(box).setNegativeButton("Hủy",null).setPositiveButton("Lưu",null).create()
        d.setOnShowListener{val button=d.getButton(AlertDialog.BUTTON_POSITIVE);button.setOnClickListener{
            val a=old.text.toString();val b=next.text.toString();if(b!=confirm.text.toString()){confirm.error="Không khớp";return@setOnClickListener}
            button.isEnabled=false
            Thread{val result=runCatching{if(account.cloud) PgtCloudAuth(applicationContext).changePassword(account.username,a,b) else PgtAccounts(applicationContext).use{it.changePassword(account,a,b)}};runOnUiThread{if(!isFinishing&&!isDestroyed){button.isEnabled=true;result.onSuccess{d.dismiss();toast("Đã đổi mật khẩu")}.onFailure{toast(it.message ?: "Không thể đổi mật khẩu")}}}}.start()
        }};d.show()
    }
    private fun toast(s:String)=Toast.makeText(this,s,Toast.LENGTH_LONG).show()
    private fun permission() {
        if(Build.VERSION.SDK_INT>=33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS),802)
    }
    @Deprecated("Compatibility with existing Activity")
    override fun onActivityResult(requestCode:Int,resultCode:Int,data:Intent?) {
        super.onActivityResult(requestCode,resultCode,data)
        if(resultCode!=Activity.RESULT_OK)return
        val uri=data?.data ?: return
        try {
            when(requestCode) {
                801 -> {
                    val output=contentResolver.openOutputStream(uri) ?: error("Không mở được file")
                    output.use { it.write(store.backup().toByteArray(Charsets.UTF_8)) }
                    toast("Đã xuất bản sao JSON")
                }
                803 -> {
                    val input=contentResolver.openInputStream(uri) ?: error("Không mở được file")
                    val json=input.bufferedReader(Charsets.UTF_8).use { reader ->
                        val buffer=CharArray(8192); val result=StringBuilder()
                        while(true) { val n=reader.read(buffer); if(n<0)break; result.append(buffer,0,n); require(result.length<=2_000_000){"Tệp quá lớn"} }
                        result.toString()
                    }
                    store.restore(json); PgtReminder.clearSent(this); toast("Đã khôi phục dữ liệu")
                }
            }
        } catch(e:Exception) { toast("Thao tác thất bại: ${e.message}") }
    }
}
