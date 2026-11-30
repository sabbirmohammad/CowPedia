package org.cowpedia.app.navigation

import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.*
import org.cowpedia.app.R
import org.cowpedia.app.data.settings.Appearance
import org.cowpedia.app.feature.farm.FarmRecords
import org.cowpedia.app.feature.farm.FarmViewModel
import org.cowpedia.app.feature.home.Dashboard
import org.cowpedia.app.feature.library.Library
import org.cowpedia.app.feature.settings.Settings
import org.cowpedia.app.feature.triage.Triage
import org.cowpedia.app.ui.ActionCard
import org.cowpedia.app.ui.Page

private val titles = mapOf(
    "home" to R.string.home, "library" to R.string.guide, "disease" to R.string.disease,
    "medicine" to R.string.medicine, "triage" to R.string.triage,
    "farm" to R.string.farm, "settings" to R.string.settings
)
private val destinations = listOf("home" to R.string.home_tab, "library" to R.string.library_tab, "farm" to R.string.farm_tab)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CowPediaApp(
    farm: FarmViewModel,
    viewModels: ViewModelProvider.Factory,
    appearance: Appearance,
    changeAppearance: (Appearance) -> Unit,
    changeLanguage: (String) -> Unit
) {
    val back = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
    val nav = rememberNavController()
    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route ?: "home"
    val open: (String) -> Unit = { nav.navigate(it) { launchSingleTop = true } }
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        if (route == "home") "CowPedia" else stringResource(titles.getValue(route)),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                navigationIcon = {
                    if (route == "home") {
                        Image(painterResource(R.drawable.brand), null,
                            Modifier.padding(start = 20.dp, end = 10.dp).size(36.dp).clip(RoundedCornerShape(12.dp)))
                    } else {
                        IconButton(onClick = { back?.onBackPressed() }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back))
                        }
                    }
                },
                actions = {
                    if (route == "home") IconButton(onClick = { open("settings") }) {
                        Icon(Icons.Default.Settings, stringResource(R.string.settings))
                    }
                }
            )
        },
        bottomBar = {
            if (route == "home" || route == "library" || route == "farm") {
                Column {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest) {
                        destinations.forEach { (tab, label) ->
                            NavigationBarItem(
                                selected = route == tab,
                                onClick = {
                                    nav.navigate(tab) {
                                        popUpTo("home")
                                        launchSingleTop = true
                                    }
                                },
                                icon = {
                                    when (tab) {
                                        "home" -> Icon(Icons.Default.Home, null)
                                        "library" -> Icon(painterResource(R.drawable.book), null)
                                        else -> Icon(painterResource(R.drawable.journal), null)
                                    }
                                },
                                label = { Text(stringResource(label)) }
                            )
                        }
                    }
                }
            }
        }
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.TopCenter) {
            NavHost(nav, "home", Modifier.widthIn(max = 720.dp).fillMaxSize()) {
                composable("home") {
                    Dashboard(openTriage = { open("triage") }, openFarm = { open("farm") }) {
                        ReferenceCards(open)
                    }
                }
                composable("library") {
                    Page {
                        ReferenceCards(open)
                    }
                }
                composable("disease") { Library(true) }
                composable("medicine") { Library(false) }
                composable("triage") { Triage(viewModel(factory = viewModels)) }
                composable("farm") { FarmRecords(farm) }
                composable("settings") { Settings(appearance, changeAppearance, changeLanguage) }
            }
        }
    }
}

@Composable
private fun ReferenceCards(open: (String) -> Unit) {
    ActionCard(R.string.disease, R.string.diseasedesc, R.drawable.book) { open("disease") }
    ActionCard(R.string.medicine, R.string.meddesc, R.drawable.capsule,
        tone = MaterialTheme.colorScheme.tertiaryContainer,
        ink = MaterialTheme.colorScheme.onTertiaryContainer) { open("medicine") }
}
