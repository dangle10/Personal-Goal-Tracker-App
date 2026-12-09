package com.example.personalgoaltracker

import android.content.Context
import android.util.Patterns
import com.google.android.gms.tasks.Tasks
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.UserProfileChangeRequest
import java.util.Locale
import java.util.concurrent.ExecutionException

internal data class CloudIdentity(val project: String, val uid: String, val email: String, val name: String)

/** Firebase is used only for online identity operations. The existing SQLite session
 * permits offline use on this device after verified sign-in; it is not a cloud token. */
internal class PgtCloudAuth(context: Context) {
    private val app = FirebaseApp.getApps(context.applicationContext).firstOrNull { it.name == FirebaseApp.DEFAULT_APP_NAME }
        ?: error("Chưa cấu hình Firebase. Thêm app/google-services.json rồi Sync và chạy lại.")
    private val auth = FirebaseAuth.getInstance(app)
    private val project = "firebase-" + (app.options.projectId ?: error("Firebase Project ID không hợp lệ"))
    companion object { private val lock = Any() }

    private fun gmail(value: String): String = value.trim().lowercase(Locale.ROOT).also {
        require(Patterns.EMAIL_ADDRESS.matcher(it).matches() && it.endsWith("@gmail.com")) { "Nhập địa chỉ Gmail hợp lệ" }
    }
    private fun password(value: String) { require(value.length in 8..128) { "Mật khẩu ứng dụng cần 8–128 ký tự" } }
    private fun currentPassword(value: String) { require(value.isNotBlank()) { "Nhập mật khẩu ứng dụng" } }
    private fun failure(t: Throwable): Throwable {
        val e = if (t is ExecutionException) t.cause ?: t else t
        return when (e) {
            is FirebaseNetworkException -> IllegalStateException("Không kết nối được Firebase. Kiểm tra Internet.")
            is FirebaseTooManyRequestsException -> IllegalStateException("Quá nhiều yêu cầu. Hãy thử lại sau.")
            is FirebaseAuthException -> IllegalStateException(when(e.errorCode) {
                "ERROR_EMAIL_ALREADY_IN_USE" -> "Gmail đã được đăng ký. Hãy đăng nhập hoặc gửi lại email xác minh."
                "ERROR_INVALID_EMAIL" -> "Địa chỉ Gmail không hợp lệ."
                "ERROR_WEAK_PASSWORD" -> "Mật khẩu chưa đáp ứng chính sách bảo mật."
                "ERROR_OPERATION_NOT_ALLOWED" -> "Chưa bật Email/Password trong Firebase Authentication."
                "ERROR_USER_DISABLED" -> "Tài khoản không thể đăng nhập."
                "ERROR_WRONG_PASSWORD", "ERROR_USER_NOT_FOUND", "ERROR_INVALID_CREDENTIAL", "ERROR_INVALID_LOGIN_CREDENTIALS" -> "Gmail hoặc mật khẩu không đúng."
                "ERROR_REQUIRES_RECENT_LOGIN" -> "Cần xác thực lại bằng mật khẩu hiện tại."
                else -> "Firebase không xử lý được yêu cầu (${e.errorCode}). Kiểm tra cấu hình và thử lại."
            })
            is IllegalArgumentException, is IllegalStateException -> e
            else -> IllegalStateException("Không thể thực hiện xác thực. Kiểm tra kết nối và cấu hình Firebase.")
        }
    }
    private fun <T> operation(action: () -> T): T = synchronized(lock) {
        auth.signOut()
        try { auth.setLanguageCode("vi"); action() }
        catch(e: Exception) { throw failure(e) }
        finally { auth.signOut() }
    }
    private fun signedUser(email: String, p: String): FirebaseUser {
        currentPassword(p)
        val result = Tasks.await(auth.signInWithEmailAndPassword(gmail(email), p))
        val u = result.user ?: error("Không có tài khoản xác thực")
        Tasks.await(u.reload())
        return auth.currentUser ?: error("Không có tài khoản xác thực")
    }
    private fun identity(u: FirebaseUser): CloudIdentity {
        check(u.isEmailVerified) { "Gmail chưa được xác minh. Mở email xác nhận rồi đăng nhập lại. Nếu chưa nhận được thư, chọn Gửi lại email xác minh." }
        val email = gmail(u.email ?: error("Tài khoản không có Gmail"))
        val name = u.displayName.orEmpty().trim().take(60).ifBlank { email.substringBefore('@') }
        return CloudIdentity(project, u.uid, email, name)
    }
    fun signUp(email: String, name: String, p: String) = operation {
        val address = gmail(email); password(p)
        require(name.trim().length in 1..60) { "Nhập tên hiển thị (1–60 ký tự)" }
        val u = Tasks.await(auth.createUserWithEmailAndPassword(address,p)).user ?: error("Không tạo được tài khoản")
        try {
            Tasks.await(u.updateProfile(UserProfileChangeRequest.Builder().setDisplayName(name.trim()).build()))
            Tasks.await(u.sendEmailVerification())
        } catch (e: Exception) {
            throw IllegalStateException("Tài khoản đã được tạo nhưng chưa hoàn tất gửi email xác minh. Quay lại đăng nhập, nhập Gmail và mật khẩu rồi chọn Gửi lại email xác minh. ${failure(e).message}")
        }
        Unit
    }
    fun resendSignup(email: String, p: String): Boolean = operation {
        val u = signedUser(email,p)
        if (u.isEmailVerified) false else { Tasks.await(u.sendEmailVerification()); true }
    }
    fun signIn(email: String, p: String): CloudIdentity = operation { identity(signedUser(email,p)) }
    fun sendRecovery(email: String) = operation {
        val address = gmail(email)
        try { Tasks.await(auth.sendPasswordResetEmail(address)) }
        catch (e: ExecutionException) {
            // Avoid exposing whether an address exists when enumeration protection is off.
            val cause = e.cause as? FirebaseAuthException
            if (cause?.errorCode != "ERROR_USER_NOT_FOUND") throw e
        }
        Unit
    }
    fun changePassword(email: String, old: String, next: String) = operation {
        password(next)
        val u = signedUser(email,old); identity(u)
        Tasks.await(u.updatePassword(next)); Unit
    }
}
