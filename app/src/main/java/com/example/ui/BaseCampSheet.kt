package com.example.ui

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Agriculture
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.HomeWork
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.GameState
import com.example.model.WorldCatalog
import com.example.ui.theme.AbyssalDeep
import com.example.ui.theme.AmberTorch
import com.example.ui.theme.JungleEmerald
import com.example.ui.theme.LagoonElevated
import com.example.ui.theme.LagoonSurface
import com.example.ui.theme.MistMuted
import com.example.ui.theme.OceanSlate
import com.example.ui.theme.SandParchment
import com.example.ui.theme.TealBeacon

@Composable
fun BaseCampSheet(
    state: GameState,
    onBuildOrUpgrade: (String) -> Unit,
    onHarvestFarm: () -> Unit,
    onClose: () -> Unit
) {
    val defenseRating = (state.buildings["watchtower"] ?: 0) * 30 + (state.buildings["shelter"] ?: 1) * 15
    val villageCapacity = 2 + (state.buildings["houses"] ?: 0) * 2
    val recruitedCount = state.companions.values.count { it.recruited }

    Surface(
        color = OceanSlate.copy(alpha = 0.97f),
        shape = RoundedCornerShape(24.dp),
        modifier = Modifier
            .fillMaxSize()
            .padding(12.dp)
            .border(1.dp, JungleEmerald.copy(alpha = 0.4f), RoundedCornerShape(24.dp))
    ) {
        Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.HomeWork, contentDescription = null, tint = JungleEmerald)
                    Spacer(Modifier.width(8.dp))
                    Column {
                        Text("SURVIVOR COMMUNITY BASE", style = MaterialTheme.typography.titleLarge, color = SandParchment)
                        Text("Defense: $defenseRating • Villagers: $recruitedCount/$villageCapacity", style = MaterialTheme.typography.labelSmall, color = TealBeacon)
                    }
                }
                IconButton(onClick = onClose, modifier = Modifier.testTag("close_base_button")) {
                    Icon(Icons.Default.Close, contentDescription = "Close base camp", tint = SandParchment)
                }
            }

            Spacer(Modifier.height(8.dp))
            Text(
                "Wood ${state.resources["wood"] ?: 0} • Stone ${state.resources["stone"] ?: 0} • Scrap ${state.resources["scrap"] ?: 0} • Ore ${state.resources["ore"] ?: 0} • Herbs ${state.resources["herbs"] ?: 0}",
                style = MaterialTheme.typography.labelSmall,
                color = AmberTorch
            )
            Spacer(Modifier.height(10.dp))

            Button(
                onClick = onHarvestFarm,
                colors = ButtonDefaults.buttonColors(containerColor = JungleEmerald, contentColor = AbyssalDeep),
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) {
                Icon(Icons.Default.Agriculture, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Harvest Hydroponic Farm & Garden", fontWeight = FontWeight.Bold)
            }

            Spacer(Modifier.height(10.dp))

            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f)) {
                items(WorldCatalog.buildings, key = { it.id }) { b ->
                    val lv = state.buildings[b.id] ?: 0
                    val isMax = lv >= b.maxLevel
                    val scaledCost = b.baseCost.mapValues { (_, amt) -> amt * (lv + 1) }
                    Card(
                        colors = CardDefaults.cardColors(containerColor = if (lv > 0) LagoonElevated else LagoonSurface),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(b.name, style = MaterialTheme.typography.titleMedium, color = SandParchment)
                                Text(if (lv == 0) "NOT BUILT" else "LV.$lv / ${b.maxLevel}", style = MaterialTheme.typography.labelLarge, color = AmberTorch)
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(b.description, style = MaterialTheme.typography.bodyMedium, color = MistMuted)
                            Text("Benefit: ${b.benefitText}", style = MaterialTheme.typography.labelSmall, color = JungleEmerald)
                            if (!isMax) {
                                Text(
                                    "Cost: ${scaledCost.entries.joinToString(", ") { "${it.value} ${it.key}" }}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TealBeacon
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            Button(
                                onClick = { onBuildOrUpgrade(b.id) },
                                enabled = !isMax,
                                colors = ButtonDefaults.buttonColors(containerColor = AmberTorch, contentColor = AbyssalDeep),
                                modifier = Modifier.fillMaxWidth().height(48.dp)
                            ) {
                                Text(
                                    when {
                                        isMax -> "MAX LEVEL BUILT"
                                        lv == 0 -> "CONSTRUCT IN 3D CAMP"
                                        else -> "UPGRADE TO LV.${lv + 1}"
                                    },
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
