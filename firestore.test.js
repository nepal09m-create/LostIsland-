const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_survivor_1";
const BOB_UID = "bob_survivor_2";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validSavePayload(uid, now = new Date(Date.now() - 2000)) {
  return {
    userId: uid,
    slotName: "Main Expedition",
    islandId: "emerald_jungle",
    dayCount: 1,
    timeOfDay: 9.5,
    weather: "CLEAR",
    health: 100,
    hunger: 92,
    thirst: 88,
    stamina: 100,
    level: 1,
    xp: 0,
    coins: 50,
    equippedWeaponId: "survival_knife",
    activePetId: "dog_koda",
    activeVehicleId: "",
    activeBoatId: "wooden_raft",
    activeCompanionIds: ["elena_vance"],
    unlockedIslands: ["emerald_jungle"],
    unlockedWeapons: ["survival_knife", "recurve_bow"],
    unlockedVehicles: [],
    unlockedBoats: ["wooden_raft"],
    completedMissions: [],
    resources: { wood: 12, stone: 6, herbs: 3 },
    weaponLevels: { survival_knife: 1, recurve_bow: 1 },
    vehicleStatus: {},
    boatStatus: { wooden_raft: { hull: 100, fuel: 100, repaired: true } },
    companions: { elena_vance: { friendship: 35, recruited: true, task: "SCOUT" } },
    pets: { dog_koda: { name: "Koda", tamed: true, hunger: 90, happiness: 95, level: 1, command: "FOLLOW" } },
    buildings: { shelter: 1 },
    activeMissionId: "m_001",
    activeMissionProgress: 1,
    createdAt: now,
    updatedAt: now,
  };
}

function validExpeditionPayload(hostUid, now = new Date(Date.now() - 2000)) {
  return {
    hostUid,
    hostName: "Cmdr. Alice",
    roomCode: "ISLE-742",
    islandId: "emerald_jungle",
    missionTitle: "Rescue Missing Explorer",
    status: "waiting",
    memberUids: [hostUid],
    memberNames: { [hostUid]: "Cmdr. Alice" },
    readyUids: [hostUid],
    createdAt: now,
    updatedAt: now,
  };
}

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: emulatorHost,
      port: emulatorPort,
    },
  });
});

after(async () => {
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

test("Unauthenticated user cannot read or write save slots or expeditions", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("saves").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("saves").doc("slot_1").set(validSavePayload(ALICE_UID))
  );
  await assertFails(unauthDb.collection("expeditions").where("status", "==", "waiting").get());
});

test("Owner can create, read, list, and partially update own save slot", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ref = aliceDb.collection("users").doc(ALICE_UID).collection("saves").doc("slot_1");

  await assertSucceeds(ref.set(validSavePayload(ALICE_UID)));
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("saves").get());
  await assertSucceeds(
    ref.update({
      dayCount: 2,
      health: 95,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject immutable createdAt mutation and ghost field injection
  await assertFails(
    ref.update({
      createdAt: new Date(Date.now() - 100),
      updatedAt: new Date(Date.now() - 100),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("saves").doc("slot_2").set({
      ...validSavePayload(ALICE_UID),
      id: "slot_2",
    })
  );
});

test("Cross-user access to another player's save slot is denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("saves").doc("slot_1").set(validSavePayload(ALICE_UID))
  );
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("saves").doc("slot_1").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("saves").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("saves").doc("slot_1").update({
      dayCount: 99,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Expedition lobby creation, filtered queries, join, ready toggle, and terminal locking", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const lobbyRef = aliceDb.collection("expeditions").doc("exp_1");

  await assertSucceeds(lobbyRef.set(validExpeditionPayload(ALICE_UID)));

  // Filtered queries succeed; unfiltered list fails
  await assertSucceeds(aliceDb.collection("expeditions").where("status", "==", "waiting").get());
  await assertSucceeds(aliceDb.collection("expeditions").where("memberUids", "array-contains", ALICE_UID).get());
  await assertFails(bobDb.collection("expeditions").get());

  // Bob joins waiting lobby
  const bobLobbyRef = bobDb.collection("expeditions").doc("exp_1");
  await assertSucceeds(
    bobLobbyRef.update({
      memberUids: [ALICE_UID, BOB_UID],
      memberNames: { [ALICE_UID]: "Cmdr. Alice", [BOB_UID]: "Ranger Bob" },
      updatedAt: new Date(Date.now() - 400),
    })
  );

  // Bob cannot start or complete the lobby (host-only)
  await assertFails(
    bobLobbyRef.update({
      status: "active",
      updatedAt: new Date(Date.now() - 300),
    })
  );

  // Host starts and completes expedition; terminal state locks further updates
  await assertSucceeds(
    lobbyRef.update({
      status: "active",
      updatedAt: new Date(Date.now() - 250),
    })
  );
  await assertSucceeds(
    lobbyRef.update({
      status: "completed",
      updatedAt: new Date(Date.now() - 200),
    })
  );
  await assertFails(
    lobbyRef.update({
      missionTitle: "Tampered",
      updatedAt: new Date(Date.now() - 100),
    })
  );
});
