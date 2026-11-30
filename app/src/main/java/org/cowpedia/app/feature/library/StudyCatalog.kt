package org.cowpedia.app.feature.library

import android.content.Context
import java.net.URI
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

internal data class StudyText(
    val overview: String,
    val signs: List<String>,
    val care: String,
    val medicine: String,
    val takeaway: String
)

internal data class StudyLesson(val name: String, val bn: StudyText, val en: StudyText)

internal data class StudyProfile(
    val id: Int,
    val title: String,
    val aliases: String,
    val chapter: Int,
    val page: Int,
    val lastPage: Int,
    val treatmentPage: Int,
    val illustrationPage: Int,
    val sources: List<URI>,
    val lesson: StudyLesson?
) {
    val code get() = "CAT-" + id.toString().padStart(3, '0')

    fun matches(terms: List<String>, chapterName: String): Boolean {
        if (terms.isEmpty()) return true
        val searchText = listOfNotNull(title, aliases, code, chapterName, lesson?.name,
            lesson?.bn?.signs?.joinToString(" "), lesson?.en?.signs?.joinToString(" ")).joinToString(" ")
        return terms.all { searchText.contains(it, ignoreCase = true) }
    }

    fun name(bengali: Boolean): String = if (bengali) lesson?.name ?: title else title
}

internal suspend fun loadStudyCatalog(context: Context): List<StudyProfile> = withContext(Dispatchers.IO) {
    val catalog = JSONArray(readAsset(context, "catalog.json"))
    val lessons = JSONObject(readAsset(context, "lessons.json"))
    List(catalog.length()) { i ->
        val entry = catalog.getJSONObject(i)
        val id = entry.getInt("id")
        val lesson = lessons.optJSONObject(id.toString())?.let {
            StudyLesson(it.getString("name"), readStudyText(it.getJSONObject("bn")), readStudyText(it.getJSONObject("en")))
        }
        val sources = entry.getJSONArray("sources")
        StudyProfile(id, entry.getString("title"), entry.getString("bn"), entry.getInt("chapter"),
            entry.getInt("page"), entry.getInt("end"), entry.getInt("treatment"), entry.getInt("visual"),
            List(sources.length()) { sources.getString(it) }.mapNotNull {
                runCatching { URI(it) }.getOrNull()?.takeIf { uri ->
                    uri.scheme == "https" && uri.host != null && uri.userInfo == null
                }
            }, lesson)
    }
}

private fun readAsset(context: Context, filename: String): String =
    context.assets.open("study/$filename").bufferedReader().use { it.readText() }

private fun readStudyText(entry: JSONObject): StudyText {
    val signs = entry.getJSONArray("signs")
    return StudyText(entry.getString("overview"), List(signs.length()) { signs.getString(it) },
        entry.getString("care"), entry.getString("medicine"), entry.getString("takeaway"))
}
