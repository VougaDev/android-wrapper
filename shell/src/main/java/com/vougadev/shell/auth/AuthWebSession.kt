package com.vougadev.shell.auth

import com.vougadev.shell.net.SessionCookies
import com.vougadev.shell.web.AppOrigin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException

/**
 * THE ACCOUNT SERVICE'S PAGES OPEN SIGNED IN. Its session in the WebView lasts two weeks; the app stays signed in for
 * months. Before the WebView opens one of its pages without a session there, the app hands the account service its
 * refresh token (`POST /account/app-session/`: never to the site's server, which sees access tokens) and puts the
 * answer's cookies in the WebView's jar for the account service. The token is not spent: it keeps working for the app.
 */
class AuthWebSession(
    private val auth: AppOrigin,
    private val clientId: String,
    private val userAgent: () -> String,
    private val http: OkHttpClient,
) {
    /** The `Set-Cookie` lines of the account service's new session, or null (refused, out of reach). */
    suspend fun open(refreshToken: String): List<String>? = withContext(Dispatchers.IO) {
        try {
            http.newCall(request(auth, clientId, refreshToken, userAgent())).execute().use { read(it.code, it.headers("Set-Cookie")) }
        } catch (_: IOException) {
            null
        }
    }

    companion object {
        const val PATH = "/account/app-session/"

        /** A form POST with the app's own client id; no cookie (the token is the whole proof). */
        fun request(auth: AppOrigin, clientId: String, refreshToken: String, userAgent: String): Request = Request.Builder()
            .url(auth.baseUrl + PATH)
            .header("User-Agent", userAgent)
            .post(FormBody.Builder().add("client_id", clientId).add("refresh_token", refreshToken).build())
            .build()

        fun read(status: Int, setCookies: List<String>): List<String>? =
            setCookies.takeIf { status == 204 && it.any { line -> SessionCookies.isSignedIn(line.substringBefore(';')) } }
    }
}
