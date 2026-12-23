package org.fppuck.community.data

import android.content.Context
import android.util.AtomicFile
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.GetCredentialRequest
import androidx.credentials.CustomCredential
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.gms.tasks.Task
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.GoogleAuthProvider
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.io.File
import java.util.UUID
import org.fppuck.community.BuildConfig
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

internal suspend fun <T> Task<T>.resultAwait(): T = suspendCancellableCoroutine { c ->
    addOnSuccessListener { if (c.isActive) c.resume(it) }
    addOnFailureListener { if (c.isActive) c.resumeWithException(it) }
    addOnCanceledListener { c.cancel() }
}

/** [count] is how many times the badge was earned (stars); [seasons] lists Season Veteran seasons. */
data class AccountBadge(val code: String, val title: String, val count: Int = 1, val seasons: List<String> = emptyList())
data class AccountProfile(val accountName: String?)
private val admissionMutex = Mutex()
private val accountTransitionMutex = Mutex()
internal class AccountRequestException(val status: Int, message: String) : IllegalStateException(message)

/** Firebase manages its auth state. This API stores only an admission reference
 * and UID binding in no-backup storage, never a bearer/refresh token or email. */
class AccountRepository(private val context: Context) {
    private val auth get() = FirebaseAuth.getInstance()
    val user get() = auth.currentUser
    private val admissionFile get() = File(context.noBackupFilesDir, "fppuck_account_admission.json")

    private fun clearAdmission() { runCatching { AtomicFile(admissionFile).delete() } }

    private suspend fun storedAdmission(uid: String): JSONObject? = withContext(Dispatchers.IO) {
        runCatching {
            check(admissionFile.length() in 1L..4096L)
            JSONObject(AtomicFile(admissionFile).readFully().toString(Charsets.UTF_8)).takeIf {
                it.getString("uid") == uid && it.getString("sessionId").matches(
                    Regex("[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-4[0-9a-fA-F]{3}-[89abAB][0-9a-fA-F]{3}-[0-9a-fA-F]{12}"))
            }
        }.getOrNull()
    }

    private suspend fun saveAdmission(uid: String, id: String, expires: Long) = withContext(Dispatchers.IO) {
        val atomic = AtomicFile(admissionFile)
        val stream = atomic.startWrite()
        try {
            stream.write(JSONObject().put("uid", uid).put("sessionId", id).put("expiresAt", expires)
                .toString().toByteArray(Charsets.UTF_8))
            atomic.finishWrite(stream)
        } catch (error: Exception) { atomic.failWrite(stream); throw error }
    }

    private suspend fun ensureAdmission(forceNew: Boolean = false): String = admissionMutex.withLock {
        val uid = checkNotNull(user).uid
        val saved = if (forceNew) null else storedAdmission(uid)
        val expiry = saved?.optLong("expiresAt", 0L) ?: 0L
        if (saved != null && expiry > System.currentTimeMillis() + 30000L) return@withLock saved.getString("sessionId")
        // Persist the pending ID before sending it so a failed/retried request is
        // idempotent. It is not sufficient to authenticate without a Google token.
        val id = if (saved != null && expiry == 0L) saved.getString("sessionId") else UUID.randomUUID().toString()
        saveAdmission(uid, id, 0L)
        val result = rawRequest("session", JSONObject().put("sessionId", id), expectedUid = uid)
        check(result.getBoolean("admitted")) { "FPPuck sign-in could not be recorded." }
        val expires = result.getLong("expiresAt")
        check(expires > System.currentTimeMillis() && expires <= System.currentTimeMillis() + 2 * 86400000L)
        check(user?.uid == uid) { "The signed-in account changed. Please retry." }
        saveAdmission(uid, id, expires)
        id
    }

    suspend fun signIn(reauthenticate: Boolean = false) {
        val clientIdResource = context.resources.getIdentifier("default_web_client_id", "string", context.packageName)
        check(clientIdResource != 0) { "Google sign-in is not configured for this build. Contact FPPuck support." }
        val option = GetSignInWithGoogleOption.Builder(context.getString(clientIdResource)).build()
        val response = CredentialManager.create(context).getCredential(context,
            GetCredentialRequest.Builder().addCredentialOption(option).build())
        val credential = response.credential
        check(credential is CustomCredential && credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL)
        val token = GoogleIdTokenCredential.createFrom(credential.data).idToken
        val google = GoogleAuthProvider.getCredential(token, null)
        // Auth listeners can request favorites sync immediately. Keep them behind the
        // explicit admission so one interactive sign-in is not recorded twice.
        accountTransitionMutex.withLock {
            if (reauthenticate) {
                val existing = checkNotNull(user) { "Sign in before deleting an account." }
                existing.reauthenticate(google).resultAwait()
                existing.getIdToken(true).resultAwait()
            } else {
                auth.signInWithCredential(google).resultAwait()
                try { ensureAdmission(forceNew = true) }
                catch (error: Exception) {
                    auth.signOut()
                    clearAdmission()
                    throw error
                }
            }
        }
    }

    suspend fun signOut() = accountTransitionMutex.withLock {
        auth.signOut()
        clearAdmission()
        CredentialManager.create(context).clearCredentialState(ClearCredentialStateRequest())
    }

    private suspend fun request(action: String, payload: JSONObject = JSONObject()): JSONObject {
        if (action == "delete") return rawRequest(action, payload)
        val receipt = ensureAdmission()
        return try { rawRequest(action, payload, receipt) }
        catch (error: AccountRequestException) {
            if (error.status != 403) throw error
            rawRequest(action, payload, ensureAdmission(forceNew = true))
        }
    }

    private suspend fun rawRequest(action: String, payload: JSONObject = JSONObject(), admission: String? = null, expectedUid: String? = null): JSONObject {
        check(BuildConfig.ACCOUNT_API_BASE_URL.isNotBlank()) { "No account server is configured in this build." }
        val current = checkNotNull(user) { "Sign in first." }
        check(expectedUid == null || current.uid == expectedUid) { "The signed-in account changed. Please retry." }
        val token = try { checkNotNull(current.getIdToken(true).resultAwait().token) }
        catch (error: FirebaseAuthInvalidUserException) {
            runCatching { AccountFavoritesStore.forgetAccount(context, current.uid) }
            auth.signOut()
            clearAdmission()
            throw IllegalStateException("Your FPPuck account session has ended. Please sign in again.", error)
        }
        return withContext(Dispatchers.IO) {
            val connection = URL("${BuildConfig.ACCOUNT_API_BASE_URL}/$action")
                .openConnection() as HttpURLConnection
            try {
                connection.requestMethod = "POST"
                connection.instanceFollowRedirects = false
                connection.connectTimeout = 15000
                connection.readTimeout = 60000
                connection.doOutput = true
                connection.setRequestProperty("Authorization", "Bearer $token")
                admission?.let { connection.setRequestProperty("X-FPPuck-Session", it) }
                connection.setRequestProperty("Content-Type", "application/json")
                connection.outputStream.use { it.write(payload.toString().toByteArray(Charsets.UTF_8)) }
                val status = connection.responseCode
                if (status !in 200..299) throw AccountRequestException(status, when (status) {
                        400 -> if (action == "favorites") "Some favorite data could not be synced. Please contact support." else "Choose a valid account name: 3–24 letters, numbers or underscores, starting with a letter. Staff names are reserved."
                        401 -> "Please sign in again."
                        403 -> "A new recorded FPPuck session is required. Please retry."
                        409 -> if (action == "favorites") "Favorites sync conflict or limit reached. Please contact support." else if (action == "username") "That name is unavailable, or this account already has a registered name." else "Account deletion is in progress. Retry Delete account to finish."
                        429 -> if (action == "favorites") "Too many favorite changes. Please retry later." else "Too many new sign-in sessions. Please wait before trying again."
                        else -> "Account service unavailable ($status). Please retry or contact support."
                    })
                val maxResponse = if (action == "favorites") 262144 else 65536
                val bytes = connection.inputStream.use { input ->
                    val output = java.io.ByteArrayOutputStream()
                    val buffer = ByteArray(4096)
                    while (output.size() <= maxResponse) {
                        val count = input.read(buffer, 0, minOf(buffer.size, maxResponse + 1 - output.size()))
                        if (count < 0) break
                        output.write(buffer, 0, count)
                    }
                    output.toByteArray()
                }
                check(bytes.size <= maxResponse) { "Invalid account service response." }
                JSONObject(bytes.toString(Charsets.UTF_8))
            } finally { connection.disconnect() }
        }
    }

    internal suspend fun syncFavorites(expectedUid: String, operations: org.json.JSONArray): JSONObject = accountTransitionMutex.withLock {
        check(user?.uid == expectedUid) { "The signed-in account changed. Please retry." }
        val payload = JSONObject().put("operations", operations)
        val receipt = ensureAdmission()
        try { rawRequest("favorites", payload, receipt, expectedUid) }
        catch (error: AccountRequestException) {
            if (error.status != 403) throw error
            check(user?.uid == expectedUid)
            rawRequest("favorites", payload, ensureAdmission(forceNew = true), expectedUid)
        }
    }

    suspend fun badges(): List<AccountBadge> {
        val items = request("badges").getJSONArray("badges")
        return (0 until items.length()).map { i -> items.getJSONObject(i).let {
            val seasons = it.optJSONArray("seasons")
            AccountBadge(it.getString("code"), it.getString("title"), it.optInt("count", 1).coerceIn(1, 99),
                if (seasons == null) emptyList() else (0 until seasons.length()).map { j -> seasons.getString(j) })
        } }
    }

    suspend fun account(): AccountProfile {
        val response = request("account")
        return AccountProfile(if (response.isNull("accountName")) null else response.getString("accountName"))
    }

    suspend fun registerAccountName(name: String): AccountProfile {
        val response = request("username", JSONObject().put("accountName", name))
        return AccountProfile(response.getString("accountName"))
    }

    suspend fun deleteAccount() {
        val deletingUid = checkNotNull(user).uid
        signIn(reauthenticate = true)
        request("delete")
        AccountFavoritesStore.forgetAccount(context, deletingUid)
        // Clear the account cache only after confirmed server deletion. Guest favorites remain separate.
        signOut()
    }
}
