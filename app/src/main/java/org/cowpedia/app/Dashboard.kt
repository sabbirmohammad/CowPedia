package org.cowpedia.app

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.navigation.compose.*

private val titles = mapOf("home" to R.string.home, "disease" to R.string.disease,
    "medicine" to R.string.medicine, "triage" to R.string.triage,
    "farm" to R.string.farm, "settings" to R.string.settings)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CowPediaApp(farm: FarmViewModel, changeLanguage: (String) -> Unit) {
    val nav = rememberNavController()
    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route ?: "home"
    val open: (String) -> Unit = { nav.navigate(it) { launchSingleTop = true } }
    Scaffold(topBar = {
        TopAppBar(title = { Text(if (route == "home") "CowPedia" else stringResource(titles.getValue(route))) },
            navigationIcon = {
                if (route == "home") Image(painterResource(R.drawable.brand), null,
                    Modifier.padding(horizontal = 12.dp).size(36.dp).clip(RoundedCornerShape(10.dp)))
                else IconButton(onClick = { nav.popBackStack() }) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back))
                }
            }, actions = {
                if (route == "home") IconButton(onClick = { open("settings") }) {
                    Icon(Icons.Default.Settings, stringResource(R.string.settings))
                }
            })
    }) { padding ->
        NavHost(nav, "home", Modifier.padding(padding).fillMaxSize()) {
            composable("home") { Dashboard(open) }
            composable("disease") { Library(true) }
            composable("medicine") { Library(false) }
            composable("triage") { Triage() }
            composable("farm") { FarmRecords(farm) }
            composable("settings") { Settings(changeLanguage) }
        }
    }
}

@Composable
fun Page(content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp), content = content)
}

@Composable
private fun Dashboard(open: (String) -> Unit) {
    Page {
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp))
            .background(Color(0xFF104F46)).padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(painterResource(R.drawable.pulse), null, tint = Color(0xFFB3E8BD))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.offline), color = Color(0xFFD1EFD7), style = MaterialTheme.typography.labelLarge)
            }
            Text(stringResource(R.string.hero), style = MaterialTheme.typography.headlineMedium, color = Color.White)
            Text(stringResource(R.string.herodesc), color = Color(0xFFE3F1EA))
            FilledTonalButton(onClick = { open("triage") }, colors = ButtonDefaults.filledTonalButtonColors(
                containerColor = Color(0xFFCEEFBC), contentColor = Color(0xFF163C31))) {
                Text(stringResource(R.string.start))
            }
        }
        Text(stringResource(R.string.guide), style = MaterialTheme.typography.titleLarge)
        ActionCard(R.string.disease, R.string.diseasedesc, R.drawable.book) { open("disease") }
        ActionCard(R.string.medicine, R.string.meddesc, R.drawable.capsule) { open("medicine") }
        ActionCard(R.string.farm, R.string.farmdesc, R.drawable.journal) { open("farm") }
    }
}

@Composable
fun ActionCard(title: Int, description: Int, icon: Int, onClick: () -> Unit) {
    OutlinedCard(onClick = onClick, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp)) {
        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.primaryContainer) {
                Icon(painterResource(icon), null, Modifier.padding(11.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(stringResource(title), style = MaterialTheme.typography.titleMedium)
                Text(stringResource(description), style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null)
        }
    }
}
