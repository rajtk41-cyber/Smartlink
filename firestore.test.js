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

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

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

function pastDate(msAgo = 5000) {
  return new Date(Date.now() - msAgo);
}

test("Unauthenticated users are denied across all collections", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("users").doc(ALICE_UID).get());
  await assertFails(unauth.collection("users").doc(ALICE_UID).collection("workflows").get());
  await assertFails(unauth.collection("users").doc(ALICE_UID).collection("campaigns").get());
  await assertFails(unauth.collection("users").doc(ALICE_UID).collection("vpnProfiles").get());
  await assertFails(unauth.collection("users").doc(ALICE_UID).collection("activityLogs").get());
});

test("UserProfile: owner create/update/get succeeds, cross-user and ghost field fail", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = pastDate();

  const profilePayload = {
    userId: ALICE_UID,
    displayName: "Alice Tester",
    email: "alice@example.com",
    themeMode: "DARK",
    defaultTabs: 3,
    refreshIntervalSec: 30,
    scrollIntervalSec: 10,
    lowMemoryThresholdMb: 256,
    keepAlive: true,
    autoResume: false,
    selectedDeviceId: "pixel_8",
    createdAt: now,
    updatedAt: now,
  };

  await assertSucceeds(alice.collection("users").doc(ALICE_UID).set(profilePayload));
  await assertSucceeds(alice.collection("users").doc(ALICE_UID).get());
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).update({
      defaultTabs: 5,
      updatedAt: pastDate(1000),
    })
  );

  // Reject cross-user PII read
  await assertFails(bob.collection("users").doc(ALICE_UID).get());
  await assertFails(bob.collection("users").doc(ALICE_UID).update({ defaultTabs: 2, updatedAt: pastDate(1000) }));

  // Reject immutable createdAt tamper
  await assertFails(
    alice.collection("users").doc(ALICE_UID).update({
      createdAt: pastDate(500),
      updatedAt: pastDate(500),
    })
  );

  // Reject ghost field
  await assertFails(
    alice.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: pastDate(500),
    })
  );

  // Reject future timestamp
  await assertFails(
    alice.collection("users").doc(ALICE_UID).update({
      defaultTabs: 4,
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

test("Workflows: valid create, update, list, delete; reject bad enum/extra id/cross-user", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = pastDate();

  const wfRef = alice.collection("users").doc(ALICE_UID).collection("workflows").doc("wf_1");
  await assertSucceeds(
    wfRef.set({
      userId: ALICE_UID,
      name: "Homepage QA",
      mode: "SCROLL_REFRESH",
      targetUrls: ["https://example.com"],
      steps: ["Open URL", "Wait 5s", "Scroll down 300px", "Check console errors"],
      tabCount: 2,
      refreshIntervalSec: 30,
      scrollIntervalSec: 10,
      sessionDurationSec: 60,
      scheduleLabel: "Manual",
      status: "IDLE",
      humanTiming: true,
      lowMemoryPause: true,
      deviceProfileId: "samsung_galaxy",
      runsCount: 0,
      scrollsCount: 0,
      refreshesCount: 0,
      errorCount: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(wfRef.update({ status: "RUNNING", runsCount: 1, updatedAt: pastDate(500) }));
  await assertSucceeds(alice.collection("users").doc(ALICE_UID).collection("workflows").get());
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("workflows").get());
  await assertFails(
    alice.collection("users").doc(ALICE_UID).collection("workflows").doc("wf_bad").set({
      id: "wf_bad",
      userId: ALICE_UID,
      name: "Bad",
      mode: "SCROLL_REFRESH",
      targetUrls: [],
      steps: [],
      tabCount: 1,
      refreshIntervalSec: 30,
      scrollIntervalSec: 10,
      sessionDurationSec: 60,
      scheduleLabel: "Manual",
      status: "IDLE",
      humanTiming: true,
      lowMemoryPause: true,
      deviceProfileId: "samsung_galaxy",
      runsCount: 0,
      scrollsCount: 0,
      refreshesCount: 0,
      errorCount: 0,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(wfRef.delete());
});

test("Campaigns, VpnProfiles, and ActivityLogs respect ownership and validation", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = pastDate();

  const campRef = alice.collection("users").doc(ALICE_UID).collection("campaigns").doc("camp_1");
  await assertSucceeds(
    campRef.set({
      userId: ALICE_UID,
      provider: "ADSTERRA",
      campaignName: "Main Smartlink QA",
      baseUrl: "https://example.com/offer",
      trackingUrl: "https://example.com/offer?utm_source=smartlink",
      utmSource: "smartlink",
      countryCode: "US",
      status: "ACTIVE",
      verifiedVisitors: 0,
      validClicks: 0,
      verifiedEarningsUsd: 0.0,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(campRef.update({ verifiedVisitors: 12, validClicks: 3, verifiedEarningsUsd: 1.45, updatedAt: pastDate(500) }));
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("campaigns").doc("camp_1").get());

  const vpnRef = alice.collection("users").doc(ALICE_UID).collection("vpnProfiles").doc("vpn_1");
  await assertSucceeds(
    vpnRef.set({
      userId: ALICE_UID,
      label: "Paris WG",
      engine: "WIREGUARD",
      countryCode: "FR",
      countryName: "France",
      endpoint: "vpn.example.com",
      port: 51820,
      autoConnect: false,
      autoFailover: true,
      maxLatencyMs: 3500,
      lastLatencyMs: 0,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("vpnProfiles").get());

  const logRef = alice.collection("users").doc(ALICE_UID).collection("activityLogs").doc("log_1");
  await assertSucceeds(
    logRef.set({
      userId: ALICE_UID,
      category: "POPUP",
      tabLabel: "T1",
      url: "https://example.com",
      message: "Popup window blocked during QA test",
      pageTitle: "Example Domain",
      httpStatus: 200,
      loadTimeMs: 420,
      popupDetected: true,
      brokenPage: false,
      createdAt: now,
    })
  );
  // Activity logs are append-only (no update)
  await assertFails(logRef.update({ message: "Tampered" }));
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("activityLogs").get());
  await assertSucceeds(logRef.delete());
});
