const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_123";
const BOB_UID = "bob_456";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

const pastTimestamp = () => new Date(Date.now() - 2000);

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

test("Unauthenticated user cannot read or write preferences", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      selectedModel: "gemini-3.8-flash",
      selectedTheme: "DARK",
      hideArrows: false,
      autoExecuteSensitive: false,
      createdAt: pastTimestamp(),
      updatedAt: pastTimestamp(),
    })
  );
});

test("Authenticated owner can create and update their own preferences and theme", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ref = aliceDb.collection("users").doc(ALICE_UID);
  const created = pastTimestamp();
  await assertSucceeds(
    ref.set({
      userId: ALICE_UID,
      selectedModel: "gemini-3.8-flash",
      selectedTheme: "DARK",
      hideArrows: false,
      autoExecuteSensitive: false,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    ref.update({
      selectedModel: "gemini-3.5-flash-lite",
      selectedTheme: "CLAUDE_LIGHT",
      hideArrows: true,
      updatedAt: pastTimestamp(),
    })
  );
});

test("Rejects unsupported model, invalid theme, or ghost field in preferences", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ts = pastTimestamp();
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      selectedModel: "gemini-invalid-model",
      selectedTheme: "DARK",
      hideArrows: false,
      autoExecuteSensitive: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      selectedModel: "gemini-3.8-flash",
      selectedTheme: "NEON_INVALID",
      hideArrows: false,
      autoExecuteSensitive: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      selectedModel: "gemini-3.8-flash",
      selectedTheme: "LIGHT",
      hideArrows: false,
      autoExecuteSensitive: false,
      isAdmin: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );
});

test("Cross-user access to preferences and runs is denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ts = pastTimestamp();
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      selectedModel: "gemini-3.8-flash",
      selectedTheme: "CLAUDE_LIGHT",
      hideArrows: false,
      autoExecuteSensitive: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("runs").doc("run_1").set({
      userId: ALICE_UID,
      goal: "Scroll down",
      modelUsed: "gemini-3.8-flash",
      status: "DONE",
      stepsSummary: "Scrolled down once",
      createdAt: ts,
    })
  );

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("runs").get()
  );
});
