package com.example.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Anchor
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DirectionsBoat
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Phishing
import androidx.compose.material.icons.filled.ScubaDiving
import androidx.compose.material.icons.filled.Sos
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.GameState
import com.example.model.TransportState
import com.example.model.WorldCatalog
import com.example.ui.theme.AbyssalDeep
import com.example.ui.theme.AmberTorch
import com.example.ui.theme.DangerCoral
import com.example.ui.theme.JungleEmerald
import com.example.ui.theme.LagoonElevated
import com.example.ui.theme.LagoonSurface
import com.example.ui.theme.MistMuted
import com.example.ui.theme.OceanSlate
import com.example.ui.theme.SandParchment
import com.example.ui.theme.TealBeacon

@Composable
fun WorldMapSheet(
    state: GameState,
    onTravelToIsland: (String) -> Unit,
    onOceanActivity: (String) -> Unit,
    onSailIn3D: (String) -> Unit,
    onClose: () -> Unit
) {
    val activeBoat = WorldCatalog.boatById(state.activeBoatId)
    val boatStatus = state.boatStatus[activeBoat.id] ?: TransportState(activeBoat.maxHull, 100, true)

    Surface(
        color = OceanSlate.copy(alpha = 0.97f),
        shape = RoundedCornerShape(24.dp),
        modifier = Modifier
            .fillMaxSize()
            .padding(12.dp)
            .border(1.dp, TealBeacon.copy(alpha = 0.35f), RoundedCornerShape(24.dp))
    ) {
        Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Explore, contentDescription = null, tint = AmberTorch)
                    Spacer(Modifier.width(8.dp))
                    Column {
                        Text("ARCHIPELAGO & OCEAN CHART", style = MaterialTheme.typography.titleLarge, color = SandParchment)
                        Text(
                            "Vessel: ${activeBoat.name} • Hull ${boatStatus.condition}% • Fuel ${boatStatus.fuel}%",
                            style = MaterialTheme.typography.labelSmall,
                            color = TealBeacon
                        )
                    }
                }
                IconButton(onClick = onClose, modifier = Modifier.testTag("close_map_button")) {
                    Icon(Icons.Default.Close, contentDescription = "Close map", tint = SandParchment)
                }
            }

            Spacer(Modifier.height(10.dp))

            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f)
            ) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(155.dp)
                            .clip(RoundedCornerShape(16.dp))
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.img_world_chart),
                            contentDescription = "Archipelago nautical sea chart",
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )
                        Surface(
                            color = AbyssalDeep.copy(alpha = 0.80f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(10.dp)
                        ) {
                            Text(
                                text = "Credits: ${state.coins} • ${state.weather.label}",
                                style = MaterialTheme.typography.labelLarge,
                                color = AmberTorch,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }

                // Ocean Exploration Quick Actions
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = LagoonSurface),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text("OPEN OCEAN EXPEDITIONS", style = MaterialTheme.typography.titleMedium, color = TealBeacon)
                            Spacer(Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { onOceanActivity("FISHING") },
                                    modifier = Modifier.weight(1f).height(48.dp)
                                ) {
                                    Icon(Icons.Default.Phishing, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Fish", style = MaterialTheme.typography.labelSmall)
                                }
                                OutlinedButton(
                                    onClick = { onOceanActivity("DIVE") },
                                    modifier = Modifier.weight(1f).height(48.dp)
                                ) {
                                    Icon(Icons.Default.ScubaDiving, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Dive", style = MaterialTheme.typography.labelSmall)
                                }
                                OutlinedButton(
                                    onClick = { onOceanActivity("RESCUE") },
                                    modifier = Modifier.weight(1f).height(48.dp)
                                ) {
                                    Icon(Icons.Default.Sos, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Rescue", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            Button(
                                onClick = { onSailIn3D(activeBoat.id) },
                                colors = ButtonDefaults.buttonColors(containerColor = TealBeacon, contentColor = AbyssalDeep),
                                modifier = Modifier.fillMaxWidth().height(48.dp)
                            ) {
                                Icon(Icons.Default.DirectionsBoat, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text("Sail ${activeBoat.name} in 3D Lagoon", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                items(WorldCatalog.islands, key = { it.id }) { island ->
                    val unlocked = state.unlockedIslands.contains(island.id)
                    val isHere = state.islandId == island.id
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = if (isHere) LagoonElevated else LagoonSurface
                        ),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(
                                if (isHere) Modifier.border(1.5.dp, AmberTorch, RoundedCornerShape(16.dp))
                                else Modifier
                            )
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(island.name, style = MaterialTheme.typography.titleLarge, color = SandParchment)
                                    Text(island.subtitle, style = MaterialTheme.typography.labelSmall, color = TealBeacon)
                                }
                                Surface(
                                    color = if (island.hazardLevel == 0) JungleEmerald.copy(alpha = 0.2f)
                                    else if (island.hazardLevel >= 4) DangerCoral.copy(alpha = 0.2f)
                                    else AmberTorch.copy(alpha = 0.2f),
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(
                                        text = if (island.hazardLevel == 0) "SAFE HAVEN" else "HAZARD LV.${island.hazardLevel}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = SandParchment,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }

                            Spacer(Modifier.height(6.dp))
                            Text(island.description, style = MaterialTheme.typography.bodyMedium, color = MistMuted)
                            Spacer(Modifier.height(6.dp))
                            Text(
                                "Resources: ${island.primaryResources.joinToString(", ") { it.replaceFirstChar { c -> c.uppercase() } }}",
                                style = MaterialTheme.typography.labelSmall,
                                color = AmberTorch
                            )
                            Text(
                                "Secret: ${island.secretLore}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = SandParchment.copy(alpha = 0.8f)
                            )

                            Spacer(Modifier.height(10.dp))
                            Button(
                                onClick = { onTravelToIsland(island.id) },
                                enabled = !isHere,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (unlocked) AmberTorch else LagoonElevated,
                                    contentColor = if (unlocked) AbyssalDeep else SandParchment
                                ),
                                modifier = Modifier.fillMaxWidth().height(48.dp)
                            ) {
                                Icon(
                                    imageVector = if (unlocked) Icons.Default.Anchor else Icons.Default.Lock,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = when {
                                        isHere -> "CURRENTLY EXPLORING"
                                        unlocked -> "SAIL TO ${island.name.uppercase()}"
                                        else -> "CHART & SAIL (${island.unlockCostCoins} CREDITS)"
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
