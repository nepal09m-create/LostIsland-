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
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Public
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.ExpeditionLobby
import com.example.model.GameState
import com.example.model.MissionCatalog
import com.example.model.MissionType
import com.example.model.SaveSlot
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
import com.example.viewmodel.CloudUiState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MissionsAndCoopSheet(
    state: GameState,
    currentUserId: String,
    saveSlotsState: CloudUiState<List<SaveSlot>>,
    openExpeditionsState: CloudUiState<List<ExpeditionLobby>>,
    myExpeditionsState: CloudUiState<List<ExpeditionLobby>>,
    onTrackMission: (String) -> Unit,
    onCreateCoopLobby: (String) -> Unit,
    onJoinCoopLobby: (ExpeditionLobby) -> Unit,
    onToggleReady: (ExpeditionLobby) -> Unit,
    onLaunchCoopLobby: (ExpeditionLobby) -> Unit,
    onDeleteCoopLobby: (String) -> Unit,
    onSaveCurrent: () -> Unit,
    onCreateNewSave: (String) -> Unit,
    onLoadSave: (SaveSlot) -> Unit,
    onDeleteSave: (String) -> Unit,
    onSignOut: () -> Unit,
    onClose: () -> Unit
) {
    var tab by remember { mutableIntStateOf(0) }
    var missionFilter by remember { mutableIntStateOf(0) } // 0=Story, 1=This Island, 2=All (108)
    var newSaveName by remember { mutableStateOf("") }
    var lobbyTitleInput by remember { mutableStateOf("") }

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
                            0 -> Icons.AutoMirrored.Filled.Assignment
                            1 -> Icons.Default.Public
                            else -> Icons.Default.CloudUpload
                        },
                        contentDescription = null,
                        tint = AmberTorch
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("MISSIONS, CO-OP & CLOUD", style = MaterialTheme.typography.titleLarge, color = SandParchment)
                }
                IconButton(onClick = onClose, modifier = Modifier.testTag("close_missions_button")) {
                    Icon(Icons.Default.Close, contentDescription = "Close missions panel", tint = SandParchment)
                }
            }

            TabRow(selectedTabIndex = tab, containerColor = LagoonSurface) {
                Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("Missions (${state.completedMissions.size}/${MissionCatalog.allMissions.size})") })
                Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("Co-Op Squad") })
                Tab(selected = tab == 2, onClick = { tab = 2 }, text = { Text("Cloud Saves") })
            }

            Spacer(Modifier.height(10.dp))

            when (tab) {
                0 -> {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = missionFilter == 0, onClick = { missionFilter = 0 }, label = { Text("Story & Rescues") })
                        FilterChip(selected = missionFilter == 1, onClick = { missionFilter = 1 }, label = { Text("Current Island") })
                        FilterChip(selected = missionFilter == 2, onClick = { missionFilter = 2 }, label = { Text("All (${MissionCatalog.allMissions.size})") })
                    }
                    Spacer(Modifier.height(8.dp))

                    val filtered = remember(missionFilter, state.islandId) {
                        when (missionFilter) {
                            0 -> MissionCatalog.allMissions.filter {
                                it.type == MissionType.STORY || it.type == MissionType.RESCUE || it.type == MissionType.FRIENDSHIP
                            }
                            1 -> MissionCatalog.allMissions.filter { it.islandId == state.islandId }
                            else -> MissionCatalog.allMissions
                        }
                    }

                    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f)) {
                        items(filtered, key = { it.id }) { m ->
                            val done = state.completedMissions.contains(m.id)
                            val active = state.activeMissionId == m.id
                            val islandName = WorldCatalog.islandById(m.islandId).name
                            Card(
                                colors = CardDefaults.cardColors(containerColor = if (active) LagoonElevated else LagoonSurface),
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .then(if (active) Modifier.border(1.5.dp, AmberTorch, RoundedCornerShape(16.dp)) else Modifier)
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Text(m.title, style = MaterialTheme.typography.titleMedium, color = SandParchment, modifier = Modifier.weight(1f))
                                        if (done) {
                                            Icon(Icons.Default.CheckCircle, contentDescription = "Completed", tint = JungleEmerald, modifier = Modifier.size(20.dp))
                                        } else {
                                            Text(m.type.label, style = MaterialTheme.typography.labelSmall, color = TealBeacon)
                                        }
                                    }
                                    Text("Island: $islandName • Reward: +${m.rewardCoins} Cr, +${m.rewardXp} XP", style = MaterialTheme.typography.labelSmall, color = AmberTorch)
                                    Spacer(Modifier.height(4.dp))
                                    Text(m.description, style = MaterialTheme.typography.bodyMedium, color = MistMuted)
                                    if (m.unlockReward.isNotBlank()) {
                                        Text("Unlock: ${m.unlockReward}", style = MaterialTheme.typography.labelSmall, color = JungleEmerald)
                                    }
                                    if (!done) {
                                        Spacer(Modifier.height(8.dp))
                                        Button(
                                            onClick = { onTrackMission(m.id) },
                                            enabled = !active,
                                            colors = ButtonDefaults.buttonColors(containerColor = AmberTorch, contentColor = AbyssalDeep),
                                            modifier = Modifier.fillMaxWidth().height(48.dp)
                                        ) {
                                            Text(if (active) "TRACKED (${state.activeMissionProgress}/${m.targetCount})" else "TRACK MISSION", fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                1 -> {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f)) {
                        item {
                            Card(colors = CardDefaults.cardColors(containerColor = LagoonElevated), shape = RoundedCornerShape(16.dp)) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Text("HOST MULTIPLAYER EXPEDITION", style = MaterialTheme.typography.titleMedium, color = AmberTorch)
                                    Spacer(Modifier.height(6.dp))
                                    OutlinedTextField(
                                        value = lobbyTitleInput,
                                        onValueChange = { lobbyTitleInput = it },
                                        label = { Text("Mission Title (optional)") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    Spacer(Modifier.height(8.dp))
                                    Button(
                                        onClick = {
                                            onCreateCoopLobby(lobbyTitleInput)
                                            lobbyTitleInput = ""
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = TealBeacon, contentColor = AbyssalDeep),
                                        modifier = Modifier.fillMaxWidth().height(48.dp)
                                    ) {
                                        Text("Create Co-Op Squad Lobby", fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }

                        item {
                            Text("MY SQUAD EXPEDITIONS", style = MaterialTheme.typography.labelLarge, color = TealBeacon)
                        }
                        when (myExpeditionsState) {
                            CloudUiState.Loading -> item { CircularProgressIndicator(color = AmberTorch) }
                            is CloudUiState.Error -> item { Text(myExpeditionsState.message, color = DangerCoral) }
                            is CloudUiState.Success -> {
                                if (myExpeditionsState.data.isEmpty()) {
                                    item { Text("No active squad lobbies yet. Host or join below!", style = MaterialTheme.typography.bodyMedium, color = MistMuted) }
                                } else {
                                    items(myExpeditionsState.data, key = { "my_${it.id}" }) { lobby ->
                                        ExpeditionLobbyCard(
                                            lobby = lobby,
                                            currentUserId = currentUserId,
                                            onJoin = { onJoinCoopLobby(lobby) },
                                            onToggleReady = { onToggleReady(lobby) },
                                            onLaunch = { onLaunchCoopLobby(lobby) },
                                            onDelete = { onDeleteCoopLobby(lobby.id) }
                                        )
                                    }
                                }
                            }
                        }

                        item {
                            Spacer(Modifier.height(4.dp))
                            Text("OPEN WAITING LOBBIES", style = MaterialTheme.typography.labelLarge, color = AmberTorch)
                        }
                        when (openExpeditionsState) {
                            CloudUiState.Loading -> item { CircularProgressIndicator(color = AmberTorch) }
                            is CloudUiState.Error -> item { Text(openExpeditionsState.message, color = DangerCoral) }
                            is CloudUiState.Success -> {
                                val others = openExpeditionsState.data.filter { currentUserId !in it.memberUids }
                                if (others.isEmpty()) {
                                    item { Text("No other open squad lobbies right now.", style = MaterialTheme.typography.bodyMedium, color = MistMuted) }
                                } else {
                                    items(others, key = { "open_${it.id}" }) { lobby ->
                                        ExpeditionLobbyCard(
                                            lobby = lobby,
                                            currentUserId = currentUserId,
                                            onJoin = { onJoinCoopLobby(lobby) },
                                            onToggleReady = { onToggleReady(lobby) },
                                            onLaunch = { onLaunchCoopLobby(lobby) },
                                            onDelete = { onDeleteCoopLobby(lobby.id) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                else -> {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f)) {
                        item {
                            Button(
                                onClick = onSaveCurrent,
                                colors = ButtonDefaults.buttonColors(containerColor = AmberTorch, contentColor = AbyssalDeep),
                                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("save_cloud_button")
                            ) {
                                Icon(Icons.Default.CloudUpload, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text("Save Current Progress to Cloud", fontWeight = FontWeight.Bold)
                            }
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                OutlinedTextField(
                                    value = newSaveName,
                                    onValueChange = { newSaveName = it },
                                    label = { Text("New Slot Name") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                Button(
                                    onClick = {
                                        onCreateNewSave(newSaveName.ifBlank { "Day ${state.dayCount} Camp" })
                                        newSaveName = ""
                                    },
                                    modifier = Modifier.height(52.dp)
                                ) {
                                    Text("New Slot")
                                }
                            }
                        }

                        when (saveSlotsState) {
                            CloudUiState.Loading -> item { CircularProgressIndicator(color = AmberTorch) }
                            is CloudUiState.Error -> item { Text(saveSlotsState.message, color = DangerCoral) }
                            is CloudUiState.Success -> {
                                if (saveSlotsState.data.isEmpty()) {
                                    item { Text("No cloud saves yet. Tap Save Current Progress above!", style = MaterialTheme.typography.bodyMedium, color = MistMuted) }
                                } else {
                                    items(saveSlotsState.data, key = { it.id }) { slot ->
                                        Card(colors = CardDefaults.cardColors(containerColor = LagoonSurface), shape = RoundedCornerShape(16.dp)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth().padding(14.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(slot.slotName, style = MaterialTheme.typography.titleMedium, color = SandParchment)
                                                    Text(
                                                        "${WorldCatalog.islandById(slot.islandId).name} • Day ${slot.dayCount} • Lv.${slot.level}",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = TealBeacon
                                                    )
                                                }
                                                Button(onClick = { onLoadSave(slot) }, modifier = Modifier.height(48.dp)) {
                                                    Text("Load")
                                                }
                                                IconButton(onClick = { onDeleteSave(slot.id) }) {
                                                    Icon(Icons.Default.Delete, contentDescription = "Delete save slot", tint = DangerCoral)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        item {
                            Spacer(Modifier.height(12.dp))
                            OutlinedButton(
                                onClick = onSignOut,
                                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("sign_out_button")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, tint = DangerCoral)
                                Spacer(Modifier.width(8.dp))
                                Text(stringResource(R.string.sign_out), color = DangerCoral, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ExpeditionLobbyCard(
    lobby: ExpeditionLobby,
    currentUserId: String,
    onJoin: () -> Unit,
    onToggleReady: () -> Unit,
    onLaunch: () -> Unit,
    onDelete: () -> Unit
) {
    val isMember = currentUserId in lobby.memberUids
    val isHost = currentUserId == lobby.hostUid
    val isReady = currentUserId in lobby.readyUids
    val islandName = WorldCatalog.islandById(lobby.islandId).name

    Card(colors = CardDefaults.cardColors(containerColor = LagoonSurface), shape = RoundedCornerShape(16.dp)) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("${lobby.missionTitle} [${lobby.roomCode}]", style = MaterialTheme.typography.titleMedium, color = SandParchment)
                    Text("Host: ${lobby.hostName} • $islandName • ${lobby.memberUids.size}/4 Squad", style = MaterialTheme.typography.labelSmall, color = TealBeacon)
                }
                if (isHost) {
                    IconButton(onClick = onDelete) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete lobby", tint = DangerCoral)
                    }
                }
            }
            Text(
                "Members: ${lobby.memberNames.values.joinToString(", ")} (${lobby.readyUids.size} ready)",
                style = MaterialTheme.typography.bodyMedium,
                color = MistMuted
            )
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                if (!isMember) {
                    Button(
                        onClick = onJoin,
                        enabled = lobby.status == "waiting" && lobby.memberUids.size < 4,
                        colors = ButtonDefaults.buttonColors(containerColor = AmberTorch, contentColor = AbyssalDeep),
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Text("JOIN SQUAD", fontWeight = FontWeight.Bold)
                    }
                } else {
                    OutlinedButton(
                        onClick = onToggleReady,
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Text(if (isReady) "READY ✓" else "MARK READY")
                    }
                    if (isHost) {
                        Button(
                            onClick = onLaunch,
                            colors = ButtonDefaults.buttonColors(containerColor = JungleEmerald, contentColor = AbyssalDeep),
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) {
                            Text("DEPLOY SQUAD", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}
