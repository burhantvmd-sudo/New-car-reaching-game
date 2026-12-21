const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const HOST_UID = "host_alice_001";
const GUEST_UID = "guest_bob_002";
const INTRUDER_UID = "intruder_eve_003";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function nowMinus(ms = 1500) {
  return new Date(Date.now() - ms);
}

function makeRoomPayload(overrides = {}) {
  const ts = nowMinus(2000);
  return {
    roomCode: "738521",
    roomType: "private",
    status: "waiting",
    hostUid: HOST_UID,
    hostName: "Alice",
    hostCarId: "ferrari_sf26",
    hostPaintHex: 0xffdc0000,
    hostAccentHex: 0xfff5f7fa,
    trackId: "COASTAL_CITY",
    lapCount: 2,
    memberUids: [HOST_UID],
    createdAt: ts,
    updatedAt: ts,
    ...overrides,
  };
}

function makePosePayload(userId, overrides = {}) {
  return {
    userId,
    carId: "ferrari_sf26",
    paintHex: 0xffdc0000,
    accentHex: 0xfff5f7fa,
    progress: 0.12,
    lateral: -2.5,
    speed: 62.4,
    steering: -0.15,
    nitro: true,
    braking: false,
    lap: 1,
    ready: true,
    finished: false,
    finishTimeMs: 0,
    updatedAt: nowMinus(1000),
    ...overrides,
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
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

test("Unauthenticated users cannot read or write profiles, rooms, or poses", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("users").doc(HOST_UID).get());
  await assertFails(unauth.collection("rooms").doc("738521").set(makeRoomPayload()));
  await assertFails(unauth.collection("rooms").where("status", "==", "waiting").get());
  await assertFails(unauth.collection("rooms").doc("738521").collection("players").doc(HOST_UID).get());
});

test("UserProfile ownership isolation and schema validation", async () => {
  const alice = testEnv.authenticatedContext(HOST_UID).firestore();
  const bob = testEnv.authenticatedContext(GUEST_UID).firestore();
  const ts = nowMinus(2000);

  await assertSucceeds(
    alice.collection("users").doc(HOST_UID).set({
      userId: HOST_UID,
      displayName: "Alice",
      coins: 5000,
      wins: 1,
      races: 2,
      selectedCar: "ferrari_sf26",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Partial update allowed
  await assertSucceeds(
    alice.collection("users").doc(HOST_UID).update({
      coins: 8000,
      wins: 2,
      races: 3,
      updatedAt: nowMinus(500),
    })
  );

  // Cross-user read & write blocked
  await assertFails(bob.collection("users").doc(HOST_UID).get());
  await assertFails(bob.collection("users").doc(HOST_UID).update({ coins: 999999, updatedAt: nowMinus(500) }));

  // Immutable createdAt mutation blocked
  await assertFails(
    alice.collection("users").doc(HOST_UID).update({ createdAt: nowMinus(200), updatedAt: nowMinus(200) })
  );

  // Extra ghost field blocked
  await assertFails(
    alice.collection("users").doc(HOST_UID).set({
      userId: HOST_UID,
      displayName: "Alice",
      coins: 5000,
      wins: 1,
      races: 2,
      selectedCar: "ferrari_sf26",
      isAdmin: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Future timestamp blocked
  await assertFails(
    alice.collection("users").doc(HOST_UID).update({
      coins: 9000,
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

test("Private room create, join, live pose sync, finish, and outsider isolation", async () => {
  const host = testEnv.authenticatedContext(HOST_UID).firestore();
  const guest = testEnv.authenticatedContext(GUEST_UID).firestore();
  const eve = testEnv.authenticatedContext(INTRUDER_UID).firestore();

  // Host creates room
  await assertSucceeds(host.collection("rooms").doc("738521").set(makeRoomPayload()));

  // Invalid car key rejected
  await assertFails(
    host.collection("rooms").doc("999999").set(makeRoomPayload({ roomCode: "999999", hostCarId: "fake_car" }))
  );

  // Host cannot self-join own room
  await assertFails(
    host.collection("rooms").doc("738521").update({
      guestUid: HOST_UID,
      guestName: "Alice2",
      guestCarId: "mustang_gt3",
      guestPaintHex: 0xff0a6bff,
      guestAccentHex: 0xffffc71f,
      memberUids: [HOST_UID, HOST_UID],
      status: "racing",
      updatedAt: nowMinus(500),
    })
  );

  // Real guest joins waiting room
  await assertSucceeds(
    guest.collection("rooms").doc("738521").update({
      guestUid: GUEST_UID,
      guestName: "Bob",
      guestCarId: "mustang_gt3",
      guestPaintHex: 0xff0a6bff,
      guestAccentHex: 0xffffc71f,
      memberUids: [HOST_UID, GUEST_UID],
      status: "racing",
      startAtEpochMs: Date.now() + 3000,
      updatedAt: nowMinus(500),
    })
  );

  // Outsider cannot read racing room
  await assertFails(eve.collection("rooms").doc("738521").get());

  // Both members can write their own pose and read opponent's pose
  await assertSucceeds(
    host.collection("rooms").doc("738521").collection("players").doc(HOST_UID).set(makePosePayload(HOST_UID))
  );
  await assertSucceeds(
    guest.collection("rooms").doc("738521").collection("players").doc(GUEST_UID).set(makePosePayload(GUEST_UID, { carId: "mustang_gt3" }))
  );
  await assertSucceeds(
    host.collection("rooms").doc("738521").collection("players").doc(GUEST_UID).get()
  );
  await assertSucceeds(
    guest.collection("rooms").doc("738521").collection("players").doc(HOST_UID).get()
  );

  // Guest cannot spoof host's pose
  await assertFails(
    guest.collection("rooms").doc("738521").collection("players").doc(HOST_UID).update({
      progress: 0.99,
      updatedAt: nowMinus(200),
    })
  );

  // Outsider cannot read player poses or list players
  await assertFails(eve.collection("rooms").doc("738521").collection("players").doc(HOST_UID).get());
  await assertFails(host.collection("rooms").doc("738521").collection("players").get());

  // Host marks race finished -> terminal lock prevents further edits
  await assertSucceeds(
    host.collection("rooms").doc("738521").update({
      status: "finished",
      winnerUid: HOST_UID,
      updatedAt: nowMinus(100),
    })
  );
  await assertFails(
    guest.collection("rooms").doc("738521").update({
      status: "racing",
      updatedAt: nowMinus(50),
    })
  );
});

test("Public matchmaking query alignment: waiting public query allowed, unfiltered list denied", async () => {
  const host = testEnv.authenticatedContext(HOST_UID).firestore();
  const guest = testEnv.authenticatedContext(GUEST_UID).firestore();

  await assertSucceeds(
    host.collection("rooms").doc("pub_100001").set(
      makeRoomPayload({ roomCode: "pub_100001", roomType: "public", status: "waiting" })
    )
  );

  // Matches OnlineMultiplayerManager quick-match query
  await assertSucceeds(
    guest.collection("rooms").where("status", "==", "waiting").where("roomType", "==", "public").limit(5).get()
  );

  // Unfiltered collection scan rejected
  await assertFails(guest.collection("rooms").get());
});
