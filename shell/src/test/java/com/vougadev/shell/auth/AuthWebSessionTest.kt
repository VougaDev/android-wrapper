package com.vougadev.shell.auth

import com.vougadev.shell.web.AppOrigin
import kotlinx.coroutines.runBlocking
import okhttp3.FormBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** `POST /account/app-session/` at the account service with the app's refresh token, answered with its session cookie. */
class AuthWebSessionTest {

    private val auth = AppOrigin("https://auth.example.org")
    private val session = "sessionid=s3ss; expires=Thu, 29 Oct 2026 10:00:00 GMT; HttpOnly; Max-Age=1209600; Path=/; SameSite=Lax; Secure"

    @Test
    fun theRequestIsAFormPostWithTheAppsClientAndNoCookie() {
        val r = AuthWebSession.request(auth, "client-1", "rt-1", "UA DemoApp/1.0.0 (Android)")
        assertEquals("POST", r.method)
        assertEquals("https://auth.example.org/account/app-session/", r.url.toString())
        val form = r.body as FormBody
        assertEquals(mapOf("client_id" to "client-1", "refresh_token" to "rt-1"), (0 until form.size).associate { form.name(it) to form.value(it) })
        assertEquals("UA DemoApp/1.0.0 (Android)", r.header("User-Agent"))
        assertNull(r.header("Cookie"))
        assertNull(r.header("Authorization"))
    }

    @Test
    fun onlyA204WithTheSessionCookieOpensIt() {
        assertEquals(listOf(session), AuthWebSession.read(204, listOf(session)))
        assertNull(AuthWebSession.read(204, listOf("csrftoken=x; Path=/")))
        assertNull(AuthWebSession.read(401, emptyList()))
        assertNull(AuthWebSession.read(429, emptyList()))
    }

    @Test
    fun theCallReadsTheCookiesAndAMissingNetworkOpensNothing() = runBlocking {
        val server = FakeServer { FakeServer.response(it, 204, headers = listOf("Set-Cookie" to session)) }
        assertEquals(listOf(session), AuthWebSession(auth, "client-1", { "UA" }, server.client).open("rt-1"))
        assertNull(AuthWebSession(auth, "client-1", { "UA" }, FakeServer { null }.client).open("rt-1"))
    }
}
