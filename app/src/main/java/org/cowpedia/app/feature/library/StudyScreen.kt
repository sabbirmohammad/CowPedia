package org.cowpedia.app.feature.library

import android.content.Context
import android.content.SharedPreferences
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import org.cowpedia.app.R
import org.cowpedia.app.ui.ActionCard
import org.cowpedia.app.ui.InfoPanel
import org.cowpedia.app.ui.Page

private const val savedProfiles = "saved_profiles"
private val searchWhitespace = Regex("\\s+")
private enum class StudyFilter(val label: Int) {
    LESSONS(R.string.lesson_ready), CATALOG(R.string.lesson_catalog), SAVED(R.string.lesson_saved)
}
private enum class LessonSection(val label: Int) {
    OVERVIEW(R.string.overview), SIGNS(R.string.study_signs), CARE(R.string.lesson_care),
    MEDICINES(R.string.study_medicine_doses), VISUALS(R.string.lesson_visuals), SOURCES(R.string.study_sources)
}

@Composable
internal fun StudyScreen(initialChapter: Int = 0, openMedicine: (() -> Unit)? = null) {
    val context = LocalContext.current.applicationContext
    val state by produceState<Result<List<StudyProfile>>?>(null, context) {
        value = try {
            Result.success(loadStudyCatalog(context))
        } catch (failure: java.io.IOException) {
            Result.failure(failure)
        } catch (failure: org.json.JSONException) {
            Result.failure(failure)
        }
    }
    val catalog = state?.getOrNull()
    if (catalog == null) {
        Box(Modifier.fillMaxSize().padding(20.dp), contentAlignment = Alignment.Center) {
            if (state == null) CircularProgressIndicator() else Text(stringResource(R.string.lesson_load_failed))
        }
        return
    }
    val chapters = stringArrayResource(R.array.lesson_chapters)
    val bengali = LocalConfiguration.current.locales[0].language == "bn"
    val preferences = remember(context) { context.getSharedPreferences("study", Context.MODE_PRIVATE) }
    var saved by remember(preferences) { mutableStateOf(preferences.getStringSet(savedProfiles, emptySet()).orEmpty()) }
    DisposableEffect(preferences) {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == savedProfiles) saved = preferences.getStringSet(savedProfiles, emptySet()).orEmpty()
        }
        preferences.registerOnSharedPreferenceChangeListener(listener)
        onDispose { preferences.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    var selected by rememberSaveable { mutableIntStateOf(0) }
    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf(StudyFilter.LESSONS) }
    var chapter by rememberSaveable { mutableIntStateOf(initialChapter) }
    val listState = rememberLazyListState()
    BackHandler(selected != 0) { selected = 0 }
    val profile = catalog.firstOrNull { it.id == selected }
    if (profile != null) {
        key(profile.id) {
            val savedHere = profile.code in saved
            StudyDetails(profile, chapters[profile.chapter - 1], bengali, savedHere) {
                val current = preferences.getStringSet(savedProfiles, emptySet()).orEmpty()
                val updated = if (profile.code in current) current - profile.code else current + profile.code
                preferences.edit().putStringSet(savedProfiles, updated).apply()
                saved = updated
            }
        }
        return
    }
    val ready = catalog.count { it.lesson != null }
    val terms = remember(query) {
        query.trim().map { it.digitToIntOrNull()?.digitToChar() ?: it }
            .joinToString("").split(searchWhitespace).filter(String::isNotBlank)
    }
    val matching = remember(catalog, chapter, terms, chapters.toList()) {
        catalog.filter { (chapter == 0 || it.chapter == chapter) && it.matches(terms, chapters[it.chapter - 1]) }
    }
    val entries = when (filter) {
        StudyFilter.LESSONS -> matching.filter { it.lesson != null }
        StudyFilter.CATALOG -> matching
        StudyFilter.SAVED -> matching.filter { it.code in saved }
    }
    LazyColumn(Modifier.fillMaxSize().imePadding(), state = listState, contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Text(stringResource(R.string.lesson_title), style = MaterialTheme.typography.headlineSmall)
            Text(stringResource(R.string.lesson_counts, ready, catalog.size), style = MaterialTheme.typography.bodyMedium)
        }
        item {
            OutlinedTextField(query, { query = it.take(120) }, Modifier.fillMaxWidth(), singleLine = true,
                leadingIcon = { Icon(Icons.Default.Search, null) },
                trailingIcon = {
                    if (query.isNotEmpty()) IconButton({ query = "" }) {
                        Icon(Icons.Default.Clear, stringResource(R.string.clear_search))
                    }
                }, label = { Text(stringResource(R.string.lesson_search)) })
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StudyFilter.entries.forEach { option ->
                    FilterChip(filter == option, { filter = option }, { Text(stringResource(option.label)) })
                }
            }
            ChapterFilter(chapters, chapter) { chapter = it }
        }
        if (openMedicine != null && query.isBlank() && filter == StudyFilter.LESSONS && chapter == 0) {
            item { ActionCard(R.string.medicine, R.string.meddesc, R.drawable.capsule, onClick = openMedicine) }
        }
        if (entries.isEmpty() && filter == StudyFilter.LESSONS && matching.isNotEmpty()) item {
            InfoPanel(R.string.lesson_no_ready, icon = R.drawable.book)
            OutlinedButton({
                filter = StudyFilter.CATALOG
                listState.requestScrollToItem(0)
            }) { Text(stringResource(R.string.lesson_show_index)) }
        } else if (entries.isEmpty()) item {
            InfoPanel(if (filter == StudyFilter.SAVED && saved.isEmpty()) R.string.lesson_empty_saved else R.string.nomatch,
                icon = R.drawable.book)
        }
        items(entries, key = StudyProfile::id) { entry ->
            ElevatedCard(onClick = { selected = entry.id }, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(entry.name(bengali), style = MaterialTheme.typography.titleMedium)
                    Text("${chapters[entry.chapter - 1]} · ${entry.code}",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (entry.lesson == null) Text(stringResource(R.string.lesson_index_only),
                        color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

@Composable
private fun ChapterFilter(chapters: Array<String>, chapter: Int, select: (Int) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        OutlinedButton({ expanded = true }) {
            Text(if (chapter == 0) stringResource(R.string.lesson_all_chapters) else chapters[chapter - 1])
        }
        DropdownMenu(expanded, { expanded = false }, Modifier.heightIn(max = 360.dp)) {
            DropdownMenuItem({ Text(stringResource(R.string.lesson_all_chapters)) }, {
                select(0)
                expanded = false
            })
            chapters.forEachIndexed { i, name ->
                DropdownMenuItem({ Text(name) }, {
                    select(i + 1)
                    expanded = false
                })
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StudyDetails(profile: StudyProfile, chapter: String, bengali: Boolean, saved: Boolean, toggleSaved: () -> Unit) {
    val lesson = profile.lesson
    val text = if (bengali) lesson?.bn else lesson?.en
    var section by rememberSaveable { mutableStateOf(LessonSection.OVERVIEW) }
    var reveal by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.fillMaxSize()) {
        Column(Modifier.padding(horizontal = 20.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("$chapter · ${profile.code}", style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary)
            Text(profile.name(bengali), style = MaterialTheme.typography.headlineSmall)
            TextButton(onClick = toggleSaved) {
                Text(stringResource(if (saved) R.string.lesson_unsave else R.string.lesson_save))
            }
        }
        if (text != null) FlowRow(Modifier.fillMaxWidth().padding(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp), maxItemsInEachRow = 3) {
            LessonSection.entries.forEach { tab ->
                FilterChip(section == tab, { section = tab }, { Text(stringResource(tab.label)) })
            }
        }
        HorizontalDivider()
        key(section) {
            Page {
                if (text == null) {
                    InfoPanel(R.string.lesson_index_only, R.string.lesson_pending_body, R.drawable.book)
                    StudySources(profile)
                } else when (section) {
                    LessonSection.OVERVIEW -> {
                        LessonPanel(R.string.overview, text.overview)
                        InfoPanel(R.string.lesson_edition, R.string.lesson_clinical_status, R.drawable.book)
                        OutlinedButton({ reveal = !reveal }) {
                            Text(stringResource(if (reveal) R.string.lesson_hide_takeaway else R.string.lesson_show_takeaway))
                        }
                        if (reveal) LessonPanel(R.string.lesson_takeaway, text.takeaway)
                    }
                    LessonSection.SIGNS -> {
                        Text(stringResource(R.string.study_signs), style = MaterialTheme.typography.titleLarge)
                        text.signs.forEach { sign ->
                            Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainerLow,
                                modifier = Modifier.fillMaxWidth()) {
                                Text(sign, Modifier.padding(16.dp), style = MaterialTheme.typography.bodyLarge)
                            }
                        }
                        Text(stringResource(R.string.lesson_observation), style = MaterialTheme.typography.bodySmall)
                    }
                    LessonSection.CARE -> LessonPanel(R.string.lesson_care, text.care)
                    LessonSection.MEDICINES -> {
                        LessonPanel(R.string.study_medicine_doses, text.medicine)
                        InfoPanel(R.string.lesson_dose_status, R.string.study_dose_status, R.drawable.capsule)
                    }
                    LessonSection.VISUALS -> StudyVisuals(profile)
                    LessonSection.SOURCES -> StudySources(profile)
                }
            }
        }
    }
}

@Composable
private fun LessonPanel(heading: Int, body: String) {
    Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(heading), style = MaterialTheme.typography.titleLarge)
            Text(body, style = MaterialTheme.typography.bodyLarge)
        }
    }
}

@Composable
private fun StudyVisuals(profile: StudyProfile) {
    val visual = when (profile.illustrationPage) {
        17 -> R.drawable.study_art_17 to R.string.lesson_art_17
        20 -> R.drawable.study_art_20 to R.string.lesson_art_20
        23 -> R.drawable.study_art_23 to R.string.lesson_art_23
        44 -> R.drawable.study_art_44 to R.string.lesson_art_44
        46 -> R.drawable.study_art_46 to R.string.lesson_art_46
        48 -> R.drawable.study_art_48 to R.string.lesson_art_48
        192 -> R.drawable.study_art_192 to R.string.lesson_art_192
        198 -> R.drawable.study_art_198 to R.string.lesson_art_198
        else -> null
    }
    when {
        visual != null -> {
            val caption = stringResource(visual.second)
            Text(stringResource(R.string.lesson_art_page, profile.illustrationPage),
                style = MaterialTheme.typography.titleMedium)
            Image(painterResource(visual.first), caption, Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)))
            Text(caption, style = MaterialTheme.typography.bodyMedium)
        }
        profile.id == 29 -> {
            val caption = stringResource(R.string.ringworm_photo)
            Image(painterResource(R.drawable.study_ringworm), caption, Modifier.fillMaxWidth())
            Text(caption)
            StudyLink("Uberprutser · Wikimedia Commons", "https://commons.wikimedia.org/wiki/File:Calf_with_ringworm_infection-1.jpg")
            StudyLink("CC BY-SA 4.0", "https://creativecommons.org/licenses/by-sa/4.0/")
        }
        profile.id == 78 -> {
            val caption = stringResource(R.string.study_mastitis_photo)
            Image(painterResource(R.drawable.study_mastitis_cdc), caption,
                Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)))
            Text(caption, style = MaterialTheme.typography.bodyMedium)
            StudyLink("CDC / Dr. William Kaplan · PHIL 24047", "https://wwwn.cdc.gov/PHIL/Details.aspx?pid=24047")
        }
        else -> Text(stringResource(R.string.study_no_photo))
    }
}

@Composable
private fun StudySources(profile: StudyProfile) {
    val pages = if (profile.page == profile.lastPage) profile.page.toString() else "${profile.page}–${profile.lastPage}"
    LessonPanel(R.string.lesson_edition, stringResource(R.string.lesson_source_pages, pages, profile.treatmentPage))
    profile.sources.forEachIndexed { i, uri ->
        StudyLink("${i + 1}. ${uri.host}", uri.toString())
    }
    if (profile.id == 78) StudyLink("Merck Veterinary Manual",
        "https://www.merckvetmanual.com/reproductive-system/mastitis-in-large-animals/mastitis-in-cattle")
    if (profile.id == 58) StudyLink("Merck Veterinary Manual",
        "https://www.merckvetmanual.com/digestive-system/diseases-of-the-ruminant-forestomach/bloat-in-ruminants")
}

@Composable
private fun StudyLink(label: String, url: String) {
    val browser = LocalUriHandler.current
    var failed by remember(url) { mutableStateOf(false) }
    OutlinedButton({
        try {
            browser.openUri(url)
            failed = false
        } catch (_: IllegalArgumentException) {
            failed = true
        }
    }) { Text(label) }
    if (failed) Text(stringResource(R.string.study_link_failed), color = MaterialTheme.colorScheme.error)
}
