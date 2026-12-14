package org.example.mirrorchyan_ops.data.auth

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class KeystoreTokenStoreTest {

    @Test
    fun tokenAndProfileRoundTrip() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = KeystoreTokenStore(context)
        store.clear()

        val tokens = AuthTokens("access-synthetic", "refresh-synthetic")
        store.saveTokens(tokens)
        assertEquals(tokens, store.loadTokens())

        val profile = UserProfile(
            username = "tester",
            displayName = "Tester",
            roles = listOf("ops"),
            permissions = listOf(PERMISSION_RECOVER),
        )
        store.saveProfile(profile)
        assertEquals(profile, store.loadProfile())

        store.clear()
        assertNull(store.loadTokens())
        assertNull(store.loadProfile())
    }
}
