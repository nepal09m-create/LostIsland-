package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.automirrored.filled.DirectionsRun
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.HomeWork
import androidx.compose.material.icons.filled.Pets
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.engine.EntityKind
import com.example.engine.TravelMode
import com.example.engine.WorldGLView
import com.example.model.MissionCatalog
import com.example.model.WeatherType
import com.example.model.WorldCatalog
import com.example.ui.theme.AbyssalDeep
import com.example.ui.theme.AmberTorch
import com.example.ui.theme.DangerCoral
import com.example.ui.theme.FrostCyan
import com.example.ui.theme.JungleEmerald
import com.example.ui.theme.LagoonElevated
import com.example.ui.theme.LagoonSurface
import com.example.ui.theme.MistMuted
import com.example.ui.theme.OceanSlate
import com.example.ui.theme.SandParchment
import com.example.ui.theme.TealBeacon
import com.example.viewmodel.ActiveModal
import com.example.viewmodel.GameViewModel
import kotlinx.coroutines.delay
import kotlin.math.hypot
import kotlin.math.roundToInt

@Composable
fun GameHudScreen(viewModel: GameViewModel) {
    val state by viewModel.gameState.collectAsStateWithLifecycle()
    val activeModal by viewModel.activeModal.collectAsStateWithLifecycle()
    val nearestPrompt by viewModel.nearestPrompt.collectAsStateWithLifecycle()
    val toastMsg by viewModel.toastMessage.collectAsStateWithLifecycle()
    val saveStatus by viewModel.saveStatus.collectAsStateWithLifecycle()
    val dialogueState by viewModel.dialogueState.collectAsStateWithLifecycle()
    val voyageOutcome by viewModel.voyageOutcome.collectAsStateWithLifecycle()
    val saveSlotsState by viewModel.saveSlots.collectAsStateWithLifecycle()
    val openExpeditions by viewModel.openExpeditions.collectAsStateWithLifecycle()
    val myExpeditions by viewModel.myExpeditions.collectAsStateWithLifecycle()

    val scope = rememberCoroutineScope()

    val island = WorldCatalog.islandById(state.islandId)
    val weapon = WorldCatalog.weaponById(state.equippedWeaponId)
    val activeMission = MissionCatalog.missionById(state.activeMissionId)

    LaunchedEffect(toastMsg) {
        if (toastMsg != null) {
            delay(3000L)
            viewModel.dismissToast()
        }
    }

    if (activeModal != ActiveModal.NONE) {
        BackHandler { viewModel.closeModal() }
    }

    Box(modifier = Modifier.fillMaxSize().background(AbyssalDeep)) {
        // 1. Live 3D Open-World Viewport
        WorldGLView(
            simulation = viewModel.simulation,
            stateProvider = { viewModel.gameState.value },
            onTickEvents = { dt, events -> viewModel.onWorldTick(dt, events) },
            modifier = Modifier.fillMaxSize()
        )

        // 2. Dynamic Weather Atmospheric Overlay (Rain / Storm / Ash)
        if (state.weather != WeatherType.CLEAR) {
            WeatherOverlay(weather = state.weather, simTime = viewModel.simulation.simTimeSec)
        }

        // 3. Survival HUD Overlay
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // TOP HUD CLUSTER
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    // Left: Island, Time, Weather & Vitals
                    Surface(
                        color = AbyssalDeep.copy(alpha = 0.78f),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f).padding(end = 8.dp)
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            val hr = state.timeOfDay.toInt()
                            val min = ((state.timeOfDay - hr) * 60).toInt()
                            val timeStr = "${hr.toString().padStart(2, '0')}:${min.toString().padStart(2, '0')}"
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "${island.name} • Lv.${state.level}",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = SandParchment,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = "D${state.dayCount} $timeStr",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = AmberTorch
                                )
                            }
                            Text(
                                text = "${state.weather.label} • ${state.coins} Cr • $saveStatus",
                                style = MaterialTheme.typography.labelSmall,
                                color = TealBeacon
                            )
                            Spacer(Modifier.height(6.dp))
                            VitalBar("HP", state.health / state.maxHealth, DangerCoral)
                            Spacer(Modifier.height(3.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Box(Modifier.weight(1f)) { VitalBar("FD", state.hunger / 100f, AmberTorch) }
                                Box(Modifier.weight(1f)) { VitalBar("H2O", state.thirst / 100f, FrostCyan) }
                                Box(Modifier.weight(1f)) { VitalBar("STM", state.stamina / 100f, JungleEmerald) }
                            }
                            if (viewModel.simulation.travelMode == TravelMode.DIVING) {
                                Spacer(Modifier.height(3.dp))
                                VitalBar("O2", state.oxygen / 100f, TealBeacon)
                            }
                        }
                    }

                    // Right: Tactical Minimap Radar
                    TacticalMinimap(
                        simulation = viewModel.simulation,
                        modifier = Modifier.size(92.dp)
                    )
                }

                // Active Mission Pill + Quick Supplies
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = OceanSlate.copy(alpha = 0.82f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .clickable { viewModel.openModal(ActiveModal.MISSIONS_AND_COOP) }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Assignment, contentDescription = null, tint = AmberTorch, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "${activeMission.title} (${state.activeMissionProgress}/${activeMission.targetCount})",
                                style = MaterialTheme.typography.labelSmall,
                                color = SandParchment,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Spacer(Modifier.width(6.dp))

                    // Quick eat/drink/heal chips
                    QuickSupplyButton("Berry ${state.resources["berries"] ?: 0}") { viewModel.consumeSurvivalSupply("berries") }
                    Spacer(Modifier.width(4.dp))
                    QuickSupplyButton("H2O ${state.resources["water"] ?: 0}") { viewModel.consumeSurvivalSupply("water") }
                }
            }

            // Toast Notification Banner
            AnimatedVisibility(visible = toastMsg != null, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                Surface(
                    color = LagoonElevated.copy(alpha = 0.94f),
                    shape = RoundedCornerShape(99.dp),
                    modifier = Modifier.border(1.dp, AmberTorch, RoundedCornerShape(99.dp))
                ) {
                    Text(
                        text = toastMsg ?: "",
                        style = MaterialTheme.typography.labelLarge,
                        color = SandParchment,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                    )
                }
            }

            // BOTTOM CONTROLS + NAVIGATION BAR
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                // Virtual Thumbstick (Left) + Action Cluster (Right)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        VirtualThumbstick(
                            onMove = { x, y ->
                                viewModel.simulation.inputMoveX = x
                                viewModel.simulation.inputMoveY = y
                            }
                        )
                        Spacer(Modifier.height(6.dp))
                        var sprint by remember { mutableStateOf(false) }
                        Surface(
                            color = if (sprint) AmberTorch else AbyssalDeep.copy(alpha = 0.78f),
                            shape = RoundedCornerShape(99.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .clickable {
                                    sprint = !sprint
                                    viewModel.simulation.sprinting = sprint
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Filled.DirectionsRun,
                                    contentDescription = "Toggle sprint",
                                    tint = if (sprint) AbyssalDeep else SandParchment,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    if (sprint) "SPRINT ON" else "SPRINT",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (sprint) AbyssalDeep else SandParchment
                                )
                            }
                        }
                    }

                    // Right Action Cluster
                    Column(
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // Pet & Weapon quick pills
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            val activePet = state.pets[state.activePetId]
                            if (activePet?.tamed == true) {
                                Surface(
                                    color = LagoonSurface.copy(alpha = 0.9f),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .clickable { viewModel.cyclePetCommand() }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(Icons.Default.Pets, contentDescription = "Cycle pet command", tint = TealBeacon, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("${activePet.customName}: ${activePet.command.name}", style = MaterialTheme.typography.labelSmall, color = SandParchment)
                                    }
                                }
                            }

                            Surface(
                                color = LagoonSurface.copy(alpha = 0.9f),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .height(48.dp)
                                    .clickable { viewModel.cycleWeapon() }
                                    .testTag("swap_weapon_button")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Default.Bolt, contentDescription = "Switch weapon", tint = AmberTorch, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(weapon.name, style = MaterialTheme.typography.labelSmall, color = SandParchment)
                                }
                            }
                        }

                        // Interact + Attack buttons
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val interactLabel = when {
                                viewModel.simulation.travelMode != TravelMode.ON_FOOT -> "Dismount"
                                nearestPrompt != null -> nearestPrompt!!.label
                                else -> "Interact"
                            }
                            Button(
                                onClick = { viewModel.interactWithNearest() },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (nearestPrompt != null || viewModel.simulation.travelMode != TravelMode.ON_FOOT) TealBeacon else LagoonSurface.copy(alpha = 0.85f),
                                    contentColor = if (nearestPrompt != null || viewModel.simulation.travelMode != TravelMode.ON_FOOT) AbyssalDeep else SandParchment
                                ),
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .height(54.dp)
                                    .testTag("interact_button")
                            ) {
                                Icon(Icons.Default.TouchApp, contentDescription = "Interact", modifier = Modifier.size(20.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(interactLabel, style = MaterialTheme.typography.labelLarge, maxLines = 1)
                            }

                            Surface(
                                color = DangerCoral,
                                shape = CircleShape,
                                modifier = Modifier
                                    .size(66.dp)
                                    .border(2.dp, AmberTorch, CircleShape)
                                    .clip(CircleShape)
                                    .clickable { viewModel.attackPressed() }
                                    .testTag("attack_button")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        Icons.Default.GpsFixed,
                                        contentDescription = "Attack or Fire weapon",
                                        tint = SandParchment,
                                        modifier = Modifier.size(30.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Bottom 5-Tab Frontier Dock
                Surface(
                    color = OceanSlate.copy(alpha = 0.92f),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .windowInsetsPadding(WindowInsets.navigationBars)
                        .border(1.dp, TealBeacon.copy(alpha = 0.3f), RoundedCornerShape(18.dp))
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        HudNavTab(Icons.Default.Explore, "Islands", activeModal == ActiveModal.WORLD_MAP) {
                            viewModel.openModal(ActiveModal.WORLD_MAP)
                        }
                        HudNavTab(Icons.Default.Groups, "Friends", activeModal == ActiveModal.TEAM_AND_PETS) {
                            viewModel.openModal(ActiveModal.TEAM_AND_PETS)
                        }
                        HudNavTab(Icons.Default.Build, "Gear", activeModal == ActiveModal.ARSENAL_AND_GARAGE) {
                            viewModel.openModal(ActiveModal.ARSENAL_AND_GARAGE)
                        }
                        HudNavTab(Icons.Default.HomeWork, "Base", activeModal == ActiveModal.BASE_CAMP) {
                            viewModel.openModal(ActiveModal.BASE_CAMP)
                        }
                        HudNavTab(Icons.Default.CloudDone, "Missions", activeModal == ActiveModal.MISSIONS_AND_COOP) {
                            viewModel.openModal(ActiveModal.MISSIONS_AND_COOP)
                        }
                    }
                }
            }
        }

        // 4. Modals
        when (activeModal) {
            ActiveModal.WORLD_MAP -> WorldMapSheet(
                state = state,
                onTravelToIsland = { targetId -> viewModel.runOceanVoyage(targetId, "TRAVEL") },
                onOceanActivity = { act -> viewModel.runOceanVoyage(state.islandId, act) },
                onSailIn3D = { boatId -> viewModel.sailBoatIn3D(boatId) },
                onClose = { viewModel.closeModal() }
            )
            ActiveModal.TEAM_AND_PETS -> TeamAndPetsSheet(
                state = state,
                onTalkCompanion = { compId -> viewModel.openCompanionDialogue(compId) },
                onGiftCompanion = { viewModel.giftCompanion(it) },
                onToggleSquad = { viewModel.toggleCompanionSquad(it) },
                onAssignTask = { id, task -> viewModel.assignCompanionTask(id, task) },
                onCollectWork = { viewModel.collectCompanionWork() },
                onTamePet = { viewModel.tamePet(it) },
                onSetActivePet = { viewModel.setActivePet(it) },
                onRenamePet = { id, name -> viewModel.renamePet(id, name) },
                onFeedOrTrainPet = { id, train -> viewModel.feedOrTrainPet(id, train) },
                onChangePetCommand = { id, cmd -> viewModel.setPetCommand(id, cmd) },
                onClose = { viewModel.closeModal() }
            )
            ActiveModal.ARSENAL_AND_GARAGE -> ArsenalAndGarageSheet(
                state = state,
                onEquipWeapon = { id -> viewModel.equipWeapon(id) },
                onCraftOrUpgradeWeapon = { viewModel.craftOrUpgradeWeapon(it) },
                onUpgradeArmor = { viewModel.upgradeArmor() },
                onUnlockOrRepairVehicle = { viewModel.unlockOrRepairVehicle(it) },
                onBoardVehicle = { viewModel.boardVehicle(it) },
                onBuildOrRepairBoat = { viewModel.buildOrRepairBoat(it) },
                onSailBoat = { viewModel.sailBoatIn3D(it) },
                onClose = { viewModel.closeModal() }
            )
            ActiveModal.BASE_CAMP -> BaseCampSheet(
                state = state,
                onBuildOrUpgrade = { viewModel.buildOrUpgradeStructure(it) },
                onHarvestFarm = { viewModel.harvestBaseFarm() },
                onClose = { viewModel.closeModal() }
            )
            ActiveModal.MISSIONS_AND_COOP -> MissionsAndCoopSheet(
                state = state,
                currentUserId = viewModel.currentUserId,
                saveSlotsState = saveSlotsState,
                openExpeditionsState = openExpeditions,
                myExpeditionsState = myExpeditions,
                onTrackMission = { viewModel.selectActiveMission(it) },
                onCreateCoopLobby = { viewModel.createCoopExpedition(it) },
                onJoinCoopLobby = { viewModel.joinCoopExpedition(it) },
                onToggleReady = { viewModel.toggleCoopReady(it) },
                onLaunchCoopLobby = { viewModel.launchCoopExpedition(it) },
                onDeleteCoopLobby = { viewModel.deleteCoopExpedition(it) },
                onSaveCurrent = { viewModel.saveCurrentToCloud(silent = false) },
                onCreateNewSave = { viewModel.createNewSaveSlot(it) },
                onLoadSave = { viewModel.loadSaveSlot(it) },
                onDeleteSave = { viewModel.deleteSaveSlot(it) },
                onSignOut = {
                    signOutUser(scope)
                },
                onClose = { viewModel.closeModal() }
            )
            ActiveModal.NPC_DIALOGUE -> {
                val dlg = dialogueState
                val comp = dlg?.let { WorldCatalog.companionById(it.companionId) } ?: WorldCatalog.companions.first()
                val line = comp.dialogueLines[(dlg?.lineIndex ?: 0) % comp.dialogueLines.size]
                AlertDialog(
                    onDismissRequest = { viewModel.closeModal() },
                    title = { Text("${comp.name} — ${comp.role}") },
                    text = {
                        Column {
                            Text("\"$line\"", style = MaterialTheme.typography.bodyLarge)
                            Spacer(Modifier.height(8.dp))
                            Text("Ability: ${comp.abilityName} (${comp.abilityDesc})", style = MaterialTheme.typography.labelSmall, color = TealBeacon)
                        }
                    },
                    confirmButton = {
                        Button(onClick = { viewModel.toggleCompanionSquad(comp.id); viewModel.closeModal() }) {
                            Text("Recruit / Squad")
                        }
                    },
                    dismissButton = {
                        Row {
                            TextButton(onClick = { viewModel.advanceDialogue() }) { Text("Talk More") }
                            TextButton(onClick = { viewModel.closeModal() }) { Text("Leave") }
                        }
                    }
                )
            }
            ActiveModal.VOYAGE_EVENT -> {
                val vo = voyageOutcome
                if (vo != null) {
                    AlertDialog(
                        onDismissRequest = { viewModel.closeModal() },
                        title = { Text(vo.title) },
                        text = {
                            Column {
                                Text(vo.summary, style = MaterialTheme.typography.bodyMedium)
                                Spacer(Modifier.height(8.dp))
                                Text(vo.rewardText, style = MaterialTheme.typography.titleMedium, color = JungleEmerald)
                            }
                        },
                        confirmButton = {
                            Button(onClick = { viewModel.closeModal() }) { Text("Continue") }
                        }
                    )
                }
            }
            ActiveModal.NONE -> Unit
        }
    }
}

@Composable
private fun VitalBar(label: String, fraction: Float, barColor: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MistMuted, modifier = Modifier.width(26.dp))
        LinearProgressIndicator(
            progress = { fraction.coerceIn(0f, 1f) },
            color = barColor,
            trackColor = LagoonSurface,
            modifier = Modifier.weight(1f).height(6.dp).clip(RoundedCornerShape(3.dp))
        )
    }
}

@Composable
private fun QuickSupplyButton(label: String, onClick: () -> Unit) {
    Surface(
        color = AbyssalDeep.copy(alpha = 0.82f),
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier
            .height(48.dp)
            .clickable(onClick = onClick)
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 10.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = JungleEmerald)
        }
    }
}

@Composable
private fun HudNavTab(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier
            .height(52.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) AmberTorch.copy(alpha = 0.2f) else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp)
    ) {
        Icon(icon, contentDescription = label, tint = if (selected) AmberTorch else SandParchment, modifier = Modifier.size(20.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = if (selected) AmberTorch else MistMuted)
    }
}

@Composable
private fun VirtualThumbstick(onMove: (Float, Float) -> Unit) {
    var knobOffset by remember { mutableStateOf(Offset.Zero) }
    val maxRadius = 46f

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(116.dp)
            .clip(CircleShape)
            .background(AbyssalDeep.copy(alpha = 0.55f))
            .border(1.5.dp, TealBeacon.copy(alpha = 0.55f), CircleShape)
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragEnd = {
                        knobOffset = Offset.Zero
                        onMove(0f, 0f)
                    },
                    onDragCancel = {
                        knobOffset = Offset.Zero
                        onMove(0f, 0f)
                    }
                ) { change, dragAmount ->
                    change.consume()
                    val next = knobOffset + dragAmount
                    val dist = hypot(next.x, next.y)
                    knobOffset = if (dist > maxRadius) {
                        Offset(next.x / dist * maxRadius, next.y / dist * maxRadius)
                    } else next
                    onMove(knobOffset.x / maxRadius, -knobOffset.y / maxRadius)
                }
            }
    ) {
        Box(
            modifier = Modifier
                .offset { IntOffset(knobOffset.x.roundToInt(), knobOffset.y.roundToInt()) }
                .size(46.dp)
                .clip(CircleShape)
                .background(AmberTorch.copy(alpha = 0.85f))
                .border(2.dp, SandParchment, CircleShape)
        )
    }
}

@Composable
private fun TacticalMinimap(simulation: com.example.engine.WorldSimulation, modifier: Modifier = Modifier) {
    Surface(
        color = AbyssalDeep.copy(alpha = 0.82f),
        shape = CircleShape,
        modifier = modifier.border(1.5.dp, TealBeacon.copy(alpha = 0.7f), CircleShape)
    ) {
        Canvas(modifier = Modifier.fillMaxSize().padding(6.dp)) {
            val cx = size.width / 2f
            val cy = size.height / 2f
            val scale = size.width / 100f

            // Island boundary circle
            drawCircle(
                color = TealBeacon.copy(alpha = 0.25f),
                radius = 34f * scale,
                center = Offset(cx, cy)
            )

            synchronized(simulation.lock) {
                for (ent in simulation.entities) {
                    if (!ent.active) continue
                    val dx = (ent.x - simulation.playerX) * scale
                    val dz = (ent.z - simulation.playerZ) * scale
                    if (hypot(dx, dz) > cx - 4f) continue
                    val dotColor = when (ent.kind) {
                        EntityKind.ENEMY -> DangerCoral
                        EntityKind.NPC_SURVIVOR, EntityKind.WILD_PET -> AmberTorch
                        EntityKind.DOCKED_BOAT, EntityKind.PARKED_VEHICLE -> FrostCyan
                        EntityKind.BUNKER, EntityKind.SHIPWRECK -> Color(0xFFFACC15)
                        else -> JungleEmerald.copy(alpha = 0.55f)
                    }
                    drawCircle(color = dotColor, radius = if (ent.kind == EntityKind.ENEMY) 4.2f else 2.6f, center = Offset(cx + dx, cy + dz))
                }
            }

            // Player center marker
            drawCircle(color = SandParchment, radius = 4.5f, center = Offset(cx, cy))
        }
    }
}

@Composable
private fun WeatherOverlay(weather: WeatherType, simTime: Float) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        if (size.width <= 1f || size.height <= 1f) return@Canvas
        if (weather == WeatherType.RAIN || weather == WeatherType.STORM) {
            val count = if (weather == WeatherType.STORM) 55 else 28
            val col = FrostCyan.copy(alpha = if (weather == WeatherType.STORM) 0.35f else 0.22f)
            for (i in 0 until count) {
                val x = ((i * 73 + simTime * 180f) % size.width)
                val y = ((i * 137 + simTime * 900f) % size.height)
                drawLine(col, Offset(x, y), Offset(x - 10f, y + 26f), strokeWidth = 2f)
            }
        } else if (weather == WeatherType.ASH) {
            val col = AmberTorch.copy(alpha = 0.32f)
            for (i in 0 until 26) {
                val x = ((i * 97 + simTime * 70f) % size.width)
                val y = ((i * 151 + simTime * 110f) % size.height)
                drawCircle(col, radius = 3f, center = Offset(x, y))
            }
        }
    }
}
