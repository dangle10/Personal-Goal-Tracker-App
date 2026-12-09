package com.example.personalgoaltracker

import android.app.Activity
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import android.util.Base64
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Locale
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

data class PgtAccount(val id: Long, val username: String, val name: String, val cloud: Boolean = false)

class PgtAccounts(context: Context) : SQLiteOpenHelper(context.applicationContext, "pgt_accounts.db", null, 3) {
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE accounts(id INTEGER PRIMARY KEY AUTOINCREMENT, username TEXT NOT NULL UNIQUE, name TEXT NOT NULL, salt TEXT NOT NULL, password_hash TEXT NOT NULL, iterations INTEGER NOT NULL, recovery_hash TEXT, remote_email TEXT)")
    }
    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) db.execSQL("ALTER TABLE accounts ADD COLUMN recovery_hash TEXT")
        if (oldVersion < 3) db.execSQL("ALTER TABLE accounts ADD COLUMN remote_email TEXT")
    }
    companion object {
        fun newRecoveryCode(): String = ByteArray(16).also { SecureRandom().nextBytes(it) }
            .joinToString("") { "%02X".format(Locale.ROOT, it.toInt() and 255) }.chunked(4).joinToString("-")
    }
    private fun recoveryDigest(code: String): String {
        val normalized = code.filterNot { it == '-' || it.isWhitespace() }.uppercase(Locale.ROOT)
        require(normalized.matches(Regex("[0-9A-F]{32}"))) { "Mã khôi phục không hợp lệ" }
        return encode(MessageDigest.getInstance("SHA-256").digest(("PGT-recovery-v1:" + normalized).toByteArray(Charsets.UTF_8)))
    }
    fun issueRecovery(account: PgtAccount, password: String): String {
        require(login(account.username, password)?.id == account.id) { "Mật khẩu hiện tại không đúng" }
        val code = newRecoveryCode()
        check(writableDatabase.update("accounts", ContentValues().apply { put("recovery_hash", recoveryDigest(code)) }, "id=?", arrayOf(account.id.toString())) == 1)
        return code
    }
    fun resetPassword(user: String, code: String, next: String): String {
        require(next.length in 8..128) { "Mật khẩu mới cần 8–128 ký tự" }
        val digest = recoveryDigest(code)
        val fresh = newRecoveryCode()
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val rounds = 310_000
        val values = ContentValues().apply {
            put("salt", encode(salt)); put("password_hash", encode(hash(next, salt, rounds))); put("iterations", rounds)
            put("recovery_hash", recoveryDigest(fresh))
        }
        require(writableDatabase.update("accounts", values, "username=? AND recovery_hash=? AND remote_email IS NULL", arrayOf(normalize(user), digest)) == 1) {
            "Tên tài khoản hoặc mã khôi phục không đúng. Tài khoản cũ phải tạo mã trong Cài đặt trước."
        }
        return fresh
    }
    private fun normalize(user: String) = user.trim().lowercase(Locale.ROOT)
    private fun hash(password: String, salt: ByteArray, iterations: Int): ByteArray {
        val spec = PBEKeySpec(password.toCharArray(), salt, iterations, 256)
        return try { SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded } finally { spec.clearPassword() }
    }
    private fun encode(bytes: ByteArray) = Base64.encodeToString(bytes, Base64.NO_WRAP)
    private fun decode(value: String) = Base64.decode(value, Base64.NO_WRAP)
    fun register(user: String, name: String, password: String, recoveryCode: String): PgtAccount {
        val username = normalize(user)
        require(username.matches(Regex("[a-z0-9._-]{3,40}"))) { "Tên tài khoản 3–40 ký tự: a-z, 0-9, dấu chấm, gạch dưới hoặc gạch ngang" }
        require(name.trim().length in 1..60) { "Nhập tên hiển thị (tối đa 60 ký tự)" }
        require(password.length in 8..128) { "Mật khẩu cần ít nhất 8 ký tự" }
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val rounds = 310_000
        val values = ContentValues().apply {
            put("username", username); put("name", name.trim()); put("salt", encode(salt))
            put("password_hash", encode(hash(password,salt,rounds))); put("iterations", rounds); put("recovery_hash", recoveryDigest(recoveryCode))
        }
        val id = try { writableDatabase.insertOrThrow("accounts", null, values) } catch (e: android.database.sqlite.SQLiteConstraintException) { throw IllegalArgumentException("Tên tài khoản đã tồn tại") }
        return PgtAccount(id, username, name.trim())
    }
    fun login(user: String, password: String): PgtAccount? {
        val username = normalize(user)
        return readableDatabase.rawQuery("SELECT id,username,name,salt,password_hash,iterations FROM accounts WHERE username=? AND remote_email IS NULL", arrayOf(username)).use { c ->
            if (!c.moveToFirst()) { hash(password, ByteArray(16), 310_000); null }
            else if (MessageDigest.isEqual(decode(c.getString(4)), hash(password,decode(c.getString(3)),c.getInt(5)))) PgtAccount(c.getLong(0),c.getString(1),c.getString(2)) else null
        }
    }
    // A remote UID is stable even when the email changes. Namespace it by project.
    // No cloud password or auth token is stored in SQLite.
    internal fun cloudAccount(identity: CloudIdentity): PgtAccount {
        val key = "cloud:${identity.project}:${identity.uid}"
        val db = writableDatabase
        db.beginTransaction()
        try {
            val existing = db.rawQuery("SELECT id FROM accounts WHERE username=? AND remote_email IS NOT NULL", arrayOf(key)).use { c -> if (c.moveToFirst()) c.getLong(0) else null }
            val values = ContentValues().apply { put("name", identity.name); put("remote_email", identity.email) }
            val id = if (existing != null) {
                db.update("accounts", values, "id=?", arrayOf(existing.toString())); existing
            } else {
                values.put("username", key); values.put("salt", ""); values.put("password_hash", ""); values.put("iterations", 0)
                db.insertOrThrow("accounts", null, values)
            }
            db.setTransactionSuccessful()
            return PgtAccount(id, identity.email, identity.name, true)
        } finally { db.endTransaction() }
    }
    internal fun isSupportedSession(id: Long): Boolean = readableDatabase.rawQuery(
        "SELECT username,remote_email FROM accounts WHERE id=?",arrayOf(id.toString())
    ).use { c -> c.moveToFirst() && (c.isNull(1) || c.getString(0).startsWith("cloud:firebase-")) }
    fun byId(id: Long): PgtAccount? = readableDatabase.rawQuery("SELECT id,username,name,remote_email FROM accounts WHERE id=?",arrayOf(id.toString())).use { c ->
        if(c.moveToFirst()) PgtAccount(c.getLong(0), if(c.isNull(3)) c.getString(1) else c.getString(3),c.getString(2),!c.isNull(3)) else null
    }
    fun changePassword(account: PgtAccount, old: String, next: String) {
        require(next.length in 8..128) { "Mật khẩu mới cần ít nhất 8 ký tự" }
        require(login(account.username,old)?.id==account.id) { "Mật khẩu hiện tại không đúng" }
        val salt=ByteArray(16).also { SecureRandom().nextBytes(it) }; val rounds=310_000
        writableDatabase.update("accounts",ContentValues().apply { put("salt",encode(salt));put("password_hash",encode(hash(next,salt,rounds)));put("iterations",rounds) },"id=?",arrayOf(account.id.toString()))
    }
}

object PgtSession {
    private fun prefs(c: Context) = c.getSharedPreferences("pgt_session",Context.MODE_PRIVATE)
    fun id(c:Context):Long = prefs(c).getLong("account_id",0)
    fun account(c:Context):PgtAccount? = id(c).takeIf{it>0}?.let { PgtAccounts(c).use { db -> if (db.isSupportedSession(it)) db.byId(it) else null } }
    fun signIn(c:Context, a:PgtAccount) { PgtReminder.stop(c); prefs(c).edit().putLong("account_id",a.id).commit() }
    fun signOut(c:Context) { PgtReminder.stop(c); prefs(c).edit().clear().commit() }
    fun openRoot(a:Activity,destination:Class<*>) { a.startActivity(Intent(a,destination).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)); a.finish() }
    fun ensure(a:Activity):Boolean { if(account(a)!=null)return true; signOut(a); openRoot(a,GmailAuthActivity::class.java);return false }
    fun settings(c:Context) = c.getSharedPreferences("pgt_settings_${id(c)}",Context.MODE_PRIVATE)
}
