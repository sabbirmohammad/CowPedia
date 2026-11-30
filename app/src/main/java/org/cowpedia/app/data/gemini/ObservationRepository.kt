package org.cowpedia.app.data.gemini

import java.io.IOException
import java.net.HttpURLConnection
import java.net.URI
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

internal val observationCategories = listOf("timing", "eating", "movement", "behavior", "other")

internal fun serverEndpoint(value: String, allowLoopback: Boolean): URI? {
    val uri = runCatching { URI(value.trim()) }.getOrNull() ?: return null
    if (uri.host == null || uri.rawUserInfo != null || uri.rawQuery != null || uri.rawFragment != null ||
        uri.rawPath !in listOf("", "/") || (uri.port != -1 && uri.port !in 1..65535)) return null
    if (!uri.scheme.equals("https", ignoreCase = true) &&
        !(allowLoopback && uri.scheme == "http" && uri.host == "127.0.0.1")) return null
    return uri.resolve("/v1/organize-observations")
}

internal data class OrganizedLine(val text: String, val category: String)
internal enum class OrganizerFailure { AUTHORIZATION, BUSY, SERVICE, NETWORK, TEMPORARY }

internal class OrganizerError(val failure: OrganizerFailure) : IOException()

internal interface ObservationRepository {
    suspend fun organize(endpoint: URI, token: String, lines: List<String>): List<OrganizedLine>
}

internal class HttpObservationRepository : ObservationRepository {

    override suspend fun organize(endpoint: URI, token: String, lines: List<String>): List<OrganizedLine> =
        withContext(Dispatchers.IO) {
            val connection = (endpoint.toURL().openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                instanceFollowRedirects = false
                connectTimeout = 8000
                readTimeout = 25000
                doOutput = true
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("Authorization", "Bearer $token")
            }
            try {
                val body = JSONObject().put("lines", JSONArray(lines)).toString().toByteArray(Charsets.UTF_8)
                connection.setFixedLengthStreamingMode(body.size)
                connection.outputStream.use { it.write(body) }
                when (connection.responseCode) {
                    200 -> Unit
                    401, 403 -> throw OrganizerError(OrganizerFailure.AUTHORIZATION)
                    429 -> throw OrganizerError(OrganizerFailure.BUSY)
                    503, 504 -> throw OrganizerError(OrganizerFailure.TEMPORARY)
                    else -> throw OrganizerError(OrganizerFailure.SERVICE)
                }
                val response = connection.inputStream.bufferedReader(Charsets.UTF_8).use { reader ->
                    val bodyText = StringBuilder()
                    val buffer = CharArray(1024)
                    while (true) {
                        val count = reader.read(buffer)
                        if (count < 0) break
                        if (bodyText.length + count > 12000) throw OrganizerError(OrganizerFailure.SERVICE)
                        bodyText.append(buffer, 0, count)
                    }
                    bodyText.toString()
                }
                val entries = JSONObject(response).getJSONArray("observations")
                if (entries.length() != lines.size) throw OrganizerError(OrganizerFailure.SERVICE)
                lines.mapIndexed { index, original ->
                    val entry = entries.getJSONObject(index)
                    val category = entry.getString("category")
                    if (entry.getString("text") != original || category !in observationCategories) {
                        throw OrganizerError(OrganizerFailure.SERVICE)
                    }
                    OrganizedLine(original, category)
                }
            } catch (failure: org.json.JSONException) {
                throw OrganizerError(OrganizerFailure.SERVICE)
            } finally {
                connection.disconnect()
            }
        }

}
