package org.cowpedia.app.feature.home

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.navigation.compose.*
import org.cowpedia.app.R
import org.cowpedia.app.ui.ActionCard
import org.cowpedia.app.ui.Page

@Composable
internal fun Dashboard(
    openTriage: () -> Unit,
    openFarm: () -> Unit,
    openFarmTools: () -> Unit,
    dueReminders: Int,
    referenceCards: @Composable () -> Unit
) {
    Page {
        Hero(openTriage)
        Text(stringResource(R.string.guide), style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.padding(top = 4.dp))
        referenceCards()
        ActionCard(R.string.farm, R.string.farmdesc, R.drawable.journal, onClick = openFarm)
        ActionCard(R.string.farm_tools, stringResource(R.string.reminders_today, dueReminders), R.drawable.pulse,
            onClick = openFarmTools)
    }
}

@Composable
private fun Hero(openTriage: () -> Unit) {
    Box(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(Color(0xFF123A2D))
    ) {
        Image(painterResource(R.drawable.field_cow), null, Modifier.matchParentSize(),
            contentScale = ContentScale.Crop, alignment = Alignment.CenterEnd)
        Box(Modifier.matchParentSize().background(Brush.horizontalGradient(
            0f to Color(0xFF102E24), 0.48f to Color(0xF5102E24), 1f to Color(0x24102E24)
        )))
        Column(
            Modifier.widthIn(max = 340.dp).padding(22.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(shape = RoundedCornerShape(100.dp), color = Color(0xFF244C3B), contentColor = Color(0xFFDBEFCF)) {
                Row(Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(painterResource(R.drawable.pulse), null, Modifier.size(15.dp))
                    Text(stringResource(R.string.offline), style = MaterialTheme.typography.labelMedium)
                }
            }
            Text(stringResource(R.string.hero), style = MaterialTheme.typography.headlineMedium,
                color = Color.White, modifier = Modifier.widthIn(max = 215.dp))
            Text(stringResource(R.string.herodesc), style = MaterialTheme.typography.bodyMedium,
                color = Color(0xFFE2F1E6), modifier = Modifier.widthIn(max = 205.dp))
            Button(
                onClick = openTriage,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDFF4B9), contentColor = Color(0xFF1A351F))
            ) {
                Text(stringResource(R.string.start))
                Spacer(Modifier.width(4.dp))
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, Modifier.size(18.dp))
            }
        }
    }
}
