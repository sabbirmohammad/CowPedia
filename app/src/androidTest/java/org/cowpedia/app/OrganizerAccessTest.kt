package org.cowpedia.app

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.cowpedia.app.data.gemini.OrganizerAccessStore
import org.junit.Assert.*
import org.junit.Test

class OrganizerAccessTest {
    @Test fun encryptsAccessAndBindsItToTheServer() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = OrganizerAccessStore(context)
        val endpoint = "https://cowpedia.example/v1/organize-observations"
        val code = "test-access-code-with-no-production-value"
        try {
            assertTrue(store.remember(endpoint, code))
            assertEquals(code, OrganizerAccessStore(context).read(endpoint))
            assertNull(store.read("https://other.example/v1/organize-observations"))
            assertFalse(context.getSharedPreferences("organizerAccess", Context.MODE_PRIVATE)
                .getString("code", "").orEmpty().contains(code))
        } finally {
            store.forget(endpoint)
        }
        assertNull(store.read(endpoint))
    }
}
