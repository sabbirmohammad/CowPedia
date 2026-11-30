package org.cowpedia.app

import java.net.InetAddress
import java.net.ServerSocket
import java.net.URI
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.runBlocking
import org.cowpedia.app.data.gemini.HttpObservationRepository
import org.cowpedia.app.data.gemini.OrganizerError
import org.cowpedia.app.data.gemini.OrganizerFailure
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Test

class OrganizerHttpTest {
    @Test fun preservesTheOriginalObservation() = runBlocking {
        val observation = "আজ কম পানি খেয়েছে।"
        val response = """{"observations":[{"text":"$observation","category":"eating"}]}"""
        withResponse(observation, response) { endpoint ->
            val result = HttpObservationRepository().organize(endpoint, "test-access-code", listOf(observation))
            assertEquals(observation, result.single().text)
            assertEquals("eating", result.single().category)
        }
    }

    @Test fun refusesProviderTextThatDiffersFromTheOriginal() = runBlocking {
        val observation = "Walked more slowly."
        val response = """{"observations":[{"text":"Invented text","category":"movement"}]}"""
        withResponse(observation, response) { endpoint ->
            val failure = runCatching {
                HttpObservationRepository().organize(endpoint, "test-access-code", listOf(observation))
            }.exceptionOrNull() as OrganizerError
            assertEquals(OrganizerFailure.SERVICE, failure.failure)
        }
    }

    private suspend fun withResponse(observation: String, json: String, verify: suspend (URI) -> Unit) {
        val executor = Executors.newSingleThreadExecutor()
        try {
            ServerSocket(0, 1, InetAddress.getByName("127.0.0.1")).use { server ->
                server.soTimeout = 8000
                val responder = executor.submit {
                    server.accept().use { socket ->
                        socket.soTimeout = 8000
                        val reader = socket.getInputStream().bufferedReader(Charsets.UTF_8)
                        assertEquals("POST /v1/organize-observations HTTP/1.1", reader.readLine())
                        val headers = generateSequence(reader::readLine).takeWhile { it.isNotEmpty() }.toList()
                        val content = buildString {
                            while (!endsWith("]}")) {
                                val value = reader.read()
                                check(value >= 0 && length < 1024)
                                append(value.toChar())
                            }
                        }
                        assertEquals(observation, JSONObject(content).getJSONArray("lines").getString(0))
                        assertEquals(true, headers.any { it.equals("Authorization: Bearer test-access-code", true) })
                        val payload = json.toByteArray(Charsets.UTF_8)
                        val output = socket.getOutputStream()
                        output.write(("HTTP/1.1 200 OK\r\nContent-Type: application/json\r\n" +
                            "Content-Length: ${payload.size}\r\nConnection: close\r\n\r\n").toByteArray(Charsets.US_ASCII))
                        output.write(payload)
                        output.flush()
                    }
                }
                verify(URI("http://127.0.0.1:${server.localPort}/v1/organize-observations"))
                responder.get(8, TimeUnit.SECONDS)
            }
        } finally {
            executor.shutdownNow()
        }
    }
}
