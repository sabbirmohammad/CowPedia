package org.cowpedia.app

import org.cowpedia.app.data.gemini.serverEndpoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class OrganizerEndpointTest {
    @Test fun releaseRequiresHttps() {
        assertEquals(
            "https://cowpedia.example/v1/organize-observations",
            serverEndpoint(" https://cowpedia.example/ ", allowLoopback = false).toString()
        )
        assertNull(serverEndpoint("http://127.0.0.1:8787", allowLoopback = false))
        assertNull(serverEndpoint("http://cowpedia.example", allowLoopback = true))
    }

    @Test fun onlyExplicitDebugLoopbackSupportsHttp() {
        assertEquals(
            "http://127.0.0.1:8787/v1/organize-observations",
            serverEndpoint("http://127.0.0.1:8787", allowLoopback = true).toString()
        )
    }

    @Test fun rejectsCredentialsPathsQueriesAndInvalidPorts() {
        for (url in listOf(
            "https://user:password@cowpedia.example",
            "https://cowpedia.example/subpath",
            "https://cowpedia.example?destination=elsewhere",
            "https://cowpedia.example#fragment",
            "https://cowpedia.example:99999"
        )) assertNull(serverEndpoint(url, allowLoopback = true))
    }
}
