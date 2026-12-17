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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DirectionsBoat
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.GameState
import com.example.model.TransportState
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
fun ArsenalAndGarageSheet(
    state: GameState,
    onEquipWeapon: (String) -> Unit,
    onCraftOrUpgradeWeapon: (String) -> Unit,
    onUpgradeArmor: () -> Unit,
    onUnlockOrRepairVehicle: (String) -> Unit,
    onBoardVehicle: (String) -> Unit,
    onBuildOrRepairBoat: (String) -> Unit,
    onSailBoat: (String) -> Unit,
    onClose: () -> Unit
) {
    var tab by remember { mutableIntStateOf(0) }

    Surface(
        color = OceanSlate.copy(alpha = 0.97f),
        shape = RoundedCornerShape(24.dp),
        modifier = Modifier
            .fillMaxSize()
            .padding(12.dp)
            .border(1.dp, AmberTorch.copy(alpha = 0.35f), RoundedCornerShape(24.dp))
    ) {
        Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = when (tab) {
                            0 -> Icons.Default.Security
                            1 -> Icons.Default.DirectionsCar
                            else -> Icons.Default.DirectionsBoat
                        },
                        contentDescription = null,
                        tint = AmberTorch
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("ARSENAL, VEHICLES & FLEET", style = MaterialTheme.typography.titleLarge, color = SandParchment)
                }
                IconButton(onClick = onClose, modifier = Modifier.testTag("close_arsenal_button")) {
                    Icon(Icons.Default.Close, contentDescription = "Close arsenal", tint = SandParchment)
                }
            }

            Text(
                "Wood ${state.resources["wood"] ?: 0} • Stone ${state.resources["stone"] ?: 0} • Scrap ${state.resources["scrap"] ?: 0} • Ore ${state.resources["ore"] ?: 0} • Fuel ${state.resources["fuel"] ?: 0} • Relics ${state.resources["relics"] ?: 0}",
                style = MaterialTheme.typography.labelSmall,
                color = TealBeacon
            )

            Spacer(Modifier.height(8.dp))
            TabRow(selectedTabIndex = tab, containerColor = LagoonSurface) {
                Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("Weapons (11)") })
                Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("Vehicles (7)") })
                Tab(selected = tab == 2, onClick = { tab = 2 }, text = { Text("Boats (8)") })
            }
            Spacer(Modifier.height(10.dp))

            when (tab) {
                0 -> {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f)) {
                        item {
                            Card(colors = CardDefaults.cardColors(containerColor = LagoonElevated), shape = RoundedCornerShape(16.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("Tactical Armor & Helmet (Tier ${state.armorTier}/4)", style = MaterialTheme.typography.titleMedium, color = SandParchment)
                                        Text("Reduces incoming damage by ${(state.armorTier * 14).coerceAtMost(55)}%", style = MaterialTheme.typography.labelSmall, color = JungleEmerald)
                                    }
                                    Button(
                                        onClick = onUpgradeArmor,
                                        enabled = state.armorTier < 4,
                                        colors = ButtonDefaults.buttonColors(containerColor = AmberTorch, contentColor = AbyssalDeep),
                                        modifier = Modifier.height(48.dp)
                                    ) {
                                        Text(if (state.armorTier >= 4) "MAX" else "Upgrade", fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }

                        items(WorldCatalog.weapons, key = { it.id }) { w ->
                            val owned = state.unlockedWeapons.contains(w.id)
                            val equipped = state.equippedWeaponId == w.id
                            val lv = state.weaponLevels[w.id] ?: 1
                            val dmg = (w.baseDamage * (1f + (lv - 1) * 0.22f)).toInt()
                            Card(
                                colors = CardDefaults.cardColors(containerColor = if (equipped) LagoonElevated else LagoonSurface),
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .then(if (equipped) Modifier.border(1.5.dp, AmberTorch, RoundedCornerShape(16.dp)) else Modifier)
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text("${w.name}${if (owned) " Lv.$lv" else ""}", style = MaterialTheme.typography.titleMedium, color = SandParchment)
                                        Text("${w.category.name} • DMG $dmg", style = MaterialTheme.typography.labelLarge, color = AmberTorch)
                                    }
                                    Spacer(Modifier.height(4.dp))
                                    Text(w.description, style = MaterialTheme.typography.bodyMedium, color = MistMuted)
                                    Spacer(Modifier.height(4.dp))
                                    val costText = if (owned) "Upgrade: 4 scrap, 3 ore" else "Craft: ${w.craftCost.entries.joinToString(", ") { "${it.value} ${it.key}" }}"
                                    Text(costText, style = MaterialTheme.typography.labelSmall, color = TealBeacon)
                                    Spacer(Modifier.height(8.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                        if (owned) {
                                            OutlinedButton(
                                                onClick = { onEquipWeapon(w.id) },
                                                enabled = !equipped,
                                                modifier = Modifier.weight(1f).height(48.dp)
                                            ) {
                                                Text(if (equipped) "EQUIPPED" else "EQUIP")
                                            }
                                        }
                                        Button(
                                            onClick = { onCraftOrUpgradeWeapon(w.id) },
                                            colors = ButtonDefaults.buttonColors(containerColor = AmberTorch, contentColor = AbyssalDeep),
                                            modifier = Modifier.weight(1f).height(48.dp)
                                        ) {
                                            Text(if (owned) "UPGRADE" else "CRAFT & EQUIP", fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                1 -> {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f)) {
                        items(WorldCatalog.vehicles, key = { it.id }) { v ->
                            val owned = state.unlockedVehicles.contains(v.id)
                            val st = state.vehicleStatus[v.id] ?: TransportState(100, 100, owned)
                            Card(colors = CardDefaults.cardColors(containerColor = LagoonSurface), shape = RoundedCornerShape(16.dp)) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text(v.name, style = MaterialTheme.typography.titleMedium, color = SandParchment)
                                        Text("${v.kind} • SPD ${v.maxSpeed.toInt()}", style = MaterialTheme.typography.labelLarge, color = AmberTorch)
                                    }
                                    Text(v.description, style = MaterialTheme.typography.bodyMedium, color = MistMuted)
                                    Text(
                                        if (owned) "Engine: ${st.condition}% • Fuel: ${st.fuel}% (Repair: 4 scrap, 2 fuel)"
                                        else "Salvage & Repair: ${v.repairCost.entries.joinToString(", ") { "${it.value} ${it.key}" }}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TealBeacon
                                    )
                                    Spacer(Modifier.height(8.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                        OutlinedButton(
                                            onClick = { onUnlockOrRepairVehicle(v.id) },
                                            modifier = Modifier.weight(1f).height(48.dp)
                                        ) {
                                            Icon(Icons.Default.Build, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text(if (owned) "Repair/Fuel" else "Restore")
                                        }
                                        if (owned) {
                                            Button(
                                                onClick = { onBoardVehicle(v.id) },
                                                colors = ButtonDefaults.buttonColors(containerColor = TealBeacon, contentColor = AbyssalDeep),
                                                modifier = Modifier.weight(1f).height(48.dp)
                                            ) {
                                                Text(if (v.kind == "AIR") "FLY NOW" else "DRIVE NOW", fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                else -> {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f)) {
                        items(WorldCatalog.boats, key = { it.id }) { b ->
                            val owned = state.unlockedBoats.contains(b.id)
                            val active = state.activeBoatId == b.id
                            val st = state.boatStatus[b.id] ?: TransportState(b.maxHull, 100, owned)
                            Card(
                                colors = CardDefaults.cardColors(containerColor = if (active) LagoonElevated else LagoonSurface),
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .then(if (active) Modifier.border(1.5.dp, TealBeacon, RoundedCornerShape(16.dp)) else Modifier)
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text(b.name, style = MaterialTheme.typography.titleMedium, color = SandParchment)
                                        Text("${b.speedKnots.toInt()} KTS • HULL ${b.maxHull}", style = MaterialTheme.typography.labelLarge, color = AmberTorch)
                                    }
                                    Text(b.description, style = MaterialTheme.typography.bodyMedium, color = MistMuted)
                                    Text(
                                        if (owned) "Hull ${st.condition}% • Storm Resist ${(b.stormResistance * 100).toInt()}%"
                                        else "Build: ${b.buildCost.entries.joinToString(", ") { "${it.value} ${it.key}" }}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TealBeacon
                                    )
                                    Spacer(Modifier.height(8.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                        OutlinedButton(
                                            onClick = { onBuildOrRepairBoat(b.id) },
                                            modifier = Modifier.weight(1f).height(48.dp)
                                        ) {
                                            Text(if (owned) "Repair/Refuel" else "Build Vessel")
                                        }
                                        if (owned) {
                                            Button(
                                                onClick = { onSailBoat(b.id) },
                                                colors = ButtonDefaults.buttonColors(containerColor = TealBeacon, contentColor = AbyssalDeep),
                                                modifier = Modifier.weight(1f).height(48.dp)
                                            ) {
                                                Text("SAIL IN 3D", fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
