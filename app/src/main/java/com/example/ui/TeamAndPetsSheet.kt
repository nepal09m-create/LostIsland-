package com.example.ui

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Pets
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.School
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.CompanionState
import com.example.model.CompanionTask
import com.example.model.GameState
import com.example.model.PetCommand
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TeamAndPetsSheet(
    state: GameState,
    onTalkCompanion: (String) -> Unit,
    onGiftCompanion: (String) -> Unit,
    onToggleSquad: (String) -> Unit,
    onAssignTask: (String, CompanionTask) -> Unit,
    onCollectWork: () -> Unit,
    onTamePet: (String) -> Unit,
    onSetActivePet: (String) -> Unit,
    onRenamePet: (String, String) -> Unit,
    onFeedOrTrainPet: (String, Boolean) -> Unit,
    onChangePetCommand: (String, PetCommand) -> Unit,
    onClose: () -> Unit
) {
    var tab by remember { mutableIntStateOf(0) }
    var renamePetId by remember { mutableStateOf<String?>(null) }
    var renameText by remember { mutableStateOf("") }

    if (renamePetId != null) {
        AlertDialog(
            onDismissRequest = { renamePetId = null },
            title = { Text("Rename Your Pet") },
            text = {
                OutlinedTextField(
                    value = renameText,
                    onValueChange = { renameText = it },
                    label = { Text("Pet Name") },
                    singleLine = true
                )
            },
            confirmButton = {
                Button(onClick = {
                    renamePetId?.let { onRenamePet(it, renameText) }
                    renamePetId = null
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { renamePetId = null }) { Text("Cancel") }
            }
        )
    }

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
                    Icon(if (tab == 0) Icons.Default.Groups else Icons.Default.Pets, contentDescription = null, tint = AmberTorch)
                    Spacer(Modifier.width(8.dp))
                    Text("FRIENDS & COMPANION PETS", style = MaterialTheme.typography.titleLarge, color = SandParchment)
                }
                IconButton(onClick = onClose, modifier = Modifier.testTag("close_team_button")) {
                    Icon(Icons.Default.Close, contentDescription = "Close team panel", tint = SandParchment)
                }
            }

            TabRow(selectedTabIndex = tab, containerColor = LagoonSurface) {
                Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("Survivors (8)") })
                Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("Pets (6)") })
            }

            Spacer(Modifier.height(10.dp))

            if (tab == 0) {
                Button(
                    onClick = onCollectWork,
                    colors = ButtonDefaults.buttonColors(containerColor = JungleEmerald, contentColor = AbyssalDeep),
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Text("Collect Assigned Companion Supplies", fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(10.dp))

                LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.weight(1f)) {
                    items(WorldCatalog.companions, key = { it.id }) { comp ->
                        val cs = state.companions[comp.id] ?: CompanionState()
                        val inSquad = state.activeCompanionIds.contains(comp.id)
                        val homeName = WorldCatalog.islandById(comp.homeIslandId).name
                        Card(
                            colors = CardDefaults.cardColors(containerColor = if (inSquad) LagoonElevated else LagoonSurface),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .then(if (inSquad) Modifier.border(1.5.dp, TealBeacon, RoundedCornerShape(16.dp)) else Modifier)
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(comp.name, style = MaterialTheme.typography.titleLarge, color = SandParchment)
                                        Text("${comp.role} • $homeName", style = MaterialTheme.typography.labelSmall, color = TealBeacon)
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Default.Favorite, contentDescription = null, tint = AmberTorch, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("${cs.friendship}%", style = MaterialTheme.typography.labelLarge, color = AmberTorch)
                                    }
                                }
                                Spacer(Modifier.height(6.dp))
                                LinearProgressIndicator(
                                    progress = { cs.friendship / 100f },
                                    modifier = Modifier.fillMaxWidth().height(6.dp),
                                    color = AmberTorch
                                )
                                Spacer(Modifier.height(6.dp))
                                Text(comp.backstory, style = MaterialTheme.typography.bodyMedium, color = MistMuted)
                                Spacer(Modifier.height(4.dp))
                                Text("Skill — ${comp.abilityName}: ${comp.abilityDesc}", style = MaterialTheme.typography.labelSmall, color = JungleEmerald)

                                Spacer(Modifier.height(10.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                    OutlinedButton(
                                        onClick = { onTalkCompanion(comp.id) },
                                        modifier = Modifier.weight(1f).height(48.dp)
                                    ) {
                                        Icon(Icons.Default.ChatBubble, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Talk")
                                    }
                                    OutlinedButton(
                                        onClick = { onGiftCompanion(comp.id) },
                                        modifier = Modifier.weight(1f).height(48.dp)
                                    ) {
                                        Icon(Icons.Default.CardGiftcard, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Help (2 ${comp.giftResource})")
                                    }
                                }
                                Spacer(Modifier.height(8.dp))
                                Button(
                                    onClick = { onToggleSquad(comp.id) },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (inSquad) TealBeacon else AmberTorch,
                                        contentColor = AbyssalDeep
                                    ),
                                    modifier = Modifier.fillMaxWidth().height(48.dp)
                                ) {
                                    Text(if (inSquad) "IN 3D SQUAD (TAP TO BENCH)" else "RECRUIT TO 3D SQUAD", fontWeight = FontWeight.Bold)
                                }

                                if (cs.recruited) {
                                    Spacer(Modifier.height(8.dp))
                                    Text("Camp Assignment:", style = MaterialTheme.typography.labelSmall, color = MistMuted)
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        listOf(
                                            CompanionTask.GATHER,
                                            CompanionTask.HUNT,
                                            CompanionTask.FARM,
                                            CompanionTask.REPAIR,
                                            CompanionTask.GUARD
                                        ).forEach { task ->
                                            FilterChip(
                                                selected = cs.task == task,
                                                onClick = { onAssignTask(comp.id, task) },
                                                label = { Text(task.label, style = MaterialTheme.typography.labelSmall) }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.weight(1f)) {
                    items(WorldCatalog.pets, key = { it.id }) { pet ->
                        val ps = state.pets[pet.id]
                        val tamed = ps?.tamed == true
                        val isActive = state.activePetId == pet.id
                        val displayName = ps?.customName?.ifBlank { pet.defaultName } ?: pet.defaultName
                        val homeName = WorldCatalog.islandById(pet.homeIslandId).name

                        Card(
                            colors = CardDefaults.cardColors(containerColor = if (isActive) LagoonElevated else LagoonSurface),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .then(if (isActive) Modifier.border(1.5.dp, AmberTorch, RoundedCornerShape(16.dp)) else Modifier)
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("$displayName — ${pet.species}", style = MaterialTheme.typography.titleLarge, color = SandParchment)
                                        Text("Home: $homeName • ${pet.perkName}", style = MaterialTheme.typography.labelSmall, color = TealBeacon)
                                    }
                                    if (tamed) {
                                        IconButton(onClick = {
                                            renameText = displayName
                                            renamePetId = pet.id
                                        }) {
                                            Icon(Icons.Default.Edit, contentDescription = "Rename pet", tint = AmberTorch)
                                        }
                                    }
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(pet.perkDesc, style = MaterialTheme.typography.bodyMedium, color = MistMuted)

                                if (!tamed) {
                                    Spacer(Modifier.height(10.dp))
                                    Button(
                                        onClick = { onTamePet(pet.id) },
                                        colors = ButtonDefaults.buttonColors(containerColor = AmberTorch, contentColor = AbyssalDeep),
                                        modifier = Modifier.fillMaxWidth().height(48.dp)
                                    ) {
                                        Text("Tame & Adopt $displayName", fontWeight = FontWeight.Bold)
                                    }
                                } else {
                                    Spacer(Modifier.height(8.dp))
                                    Text(
                                        "Lv.${ps.level} • Hunger ${ps.hunger}% • Bond Happiness ${ps.happiness}%",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = AmberTorch
                                    )
                                    Spacer(Modifier.height(8.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                        OutlinedButton(
                                            onClick = { onFeedOrTrainPet(pet.id, false) },
                                            modifier = Modifier.weight(1f).height(48.dp)
                                        ) {
                                            Icon(Icons.Default.Restaurant, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Feed (${pet.favoriteFood})")
                                        }
                                        OutlinedButton(
                                            onClick = { onFeedOrTrainPet(pet.id, true) },
                                            modifier = Modifier.weight(1f).height(48.dp)
                                        ) {
                                            Icon(Icons.Default.School, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Train (25 Cr)")
                                        }
                                    }
                                    Spacer(Modifier.height(8.dp))
                                    Button(
                                        onClick = { onSetActivePet(pet.id) },
                                        enabled = !isActive,
                                        colors = ButtonDefaults.buttonColors(containerColor = TealBeacon, contentColor = AbyssalDeep),
                                        modifier = Modifier.fillMaxWidth().height(48.dp)
                                    ) {
                                        Text(if (isActive) "ACTIVE IN 3D WORLD" else "DEPLOY WITH SOLDIER", fontWeight = FontWeight.Bold)
                                    }
                                    if (isActive) {
                                        Spacer(Modifier.height(6.dp))
                                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            PetCommand.entries.forEach { cmd ->
                                                FilterChip(
                                                    selected = ps.command == cmd,
                                                    onClick = { onChangePetCommand(pet.id, cmd) },
                                                    label = { Text(cmd.name, style = MaterialTheme.typography.labelSmall) }
                                                )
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
