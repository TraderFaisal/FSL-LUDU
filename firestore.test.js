import { test, describe, before, after, beforeEach } from "node:test";
import assert from "node:assert/strict";
import fs from "node:fs";
import { createRequire } from "node:module";

const require = createRequire(import.meta.url);
function loadMod(pkg) {
  const resolved = require.resolve(pkg, {
    paths: [
      process.cwd(),
      "/usr/local/lib/node_modules",
      "/usr/local/lib/node_modules/@firebase/rules-unit-testing/node_modules",
    ],
  });
  return require(resolved);
}

const {
  initializeTestEnvironment,
  assertSucceeds,
  assertFails,
} = loadMod("@firebase/rules-unit-testing");
const {
  doc,
  getDoc,
  getDocs,
  setDoc,
  updateDoc,
  deleteDoc,
  collection,
  query,
  where,
  serverTimestamp,
} = loadMod("firebase/firestore");

const PROJECT_ID = "gen-lang-client-0008832187";
const DATABASE_ID = "ai-studio-android-fslludo-ef01f86a-8fd7-4572-9ac9-e1bbcb0ec524";
const SUPER_ADMIN_EMAIL = "faisalahmed.help@gmail.com";

let testEnv;

describe("FSL Ludo Firestore Security Rules", () => {
  before(async () => {
    const [host, portStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
    testEnv = await initializeTestEnvironment({
      projectId: PROJECT_ID,
      firestore: {
        host,
        port: Number(portStr),
        rules: fs.readFileSync("firestore.rules", "utf8"),
      },
    });
  });

  after(async () => {
    if (testEnv) await testEnv.cleanup();
  });

  beforeEach(async () => {
    await testEnv.clearFirestore();
  });

  function userDb(uid, token = {}) {
    return testEnv.authenticatedContext(uid, token).firestore(DATABASE_ID);
  }

  function unauthDb() {
    return testEnv.unauthenticatedContext().firestore(DATABASE_ID);
  }

  test("unauthenticated users cannot read or write any collection", async () => {
    const db = unauthDb();
    await assertFails(getDoc(doc(db, "users", "u1")));
    await assertFails(getDoc(doc(db, "app_settings", "global")));
    await assertFails(setDoc(doc(db, "users", "u1"), { uid: "u1" }));
  });

  test("regular user can create and update own profile without escalating role", async () => {
    const db = userDb("user1", { email: "player@example.com", email_verified: true });
    await assertSucceeds(
      setDoc(doc(db, "users", "user1"), {
        uid: "user1",
        displayName: "Player One",
        email: "player@example.com",
        photoUrl: "",
        role: "USER",
        accountStatus: "ACTIVE",
        level: 1,
        xp: 0,
        coins: 1000,
        gems: 20,
        suspiciousFlags: 0,
        rateLimitedUntilMs: 0,
        createdAt: serverTimestamp(),
      })
    );

    await assertSucceeds(
      updateDoc(doc(db, "users", "user1"), {
        displayName: "Player Updated",
        coins: 1200,
      })
    );

    // Self-escalation to ADMIN must fail
    await assertFails(
      updateDoc(doc(db, "users", "user1"), {
        role: "ADMIN",
      })
    );

    // Cross-user read/list must fail for normal user
    const db2 = userDb("user2", { email: "other@example.com", email_verified: true });
    await assertFails(getDoc(doc(db2, "users", "user1")));
    await assertFails(getDocs(collection(db2, "users")));
  });

  test("super admin email verified can provision RBAC roles and update app_settings", async () => {
    const superDb = userDb("super1", {
      email: SUPER_ADMIN_EMAIL,
      email_verified: true,
    });

    await assertSucceeds(
      setDoc(doc(superDb, "admins", "admin2"), {
        uid: "admin2",
        email: "mod@example.com",
        displayName: "Admin Two",
        role: "ADMIN",
        mfaEnabled: false,
        grantedByUid: "super1",
        createdAt: serverTimestamp(),
      })
    );

    await assertSucceeds(
      setDoc(doc(superDb, "app_settings", "global"), {
        maintenanceMode: false,
        maintenanceMessage: "",
        aiEnabled: true,
        aiModel: "gemini-4-hydrogen",
        aiFallbackModel: "gemini-3.5-flash-lite",
        aiSystemInstruction: "Helpful Ludo Coach",
        aiDailyUserQuota: 30,
        aiRateLimitPerMinute: 6,
        adsEnabled: true,
        maxPlayersAllowed: 6,
        updatedByUid: "super1",
        createdAt: serverTimestamp(),
      })
    );

    // Unverified super admin email claim MUST fail
    const spoofDb = userDb("spoof1", {
      email: SUPER_ADMIN_EMAIL,
      email_verified: false,
    });
    await assertFails(
      setDoc(doc(spoofDb, "app_settings", "global"), {
        maintenanceMode: true,
        aiEnabled: false,
        aiModel: "gemini-4-hydrogen",
        aiDailyUserQuota: 10,
        aiRateLimitPerMinute: 2,
        adsEnabled: false,
        maxPlayersAllowed: 4,
        updatedByUid: "spoof1",
        createdAt: serverTimestamp(),
      })
    );
  });

  test("support tickets, ai_usage, and immutable audit logs enforce strict ownership", async () => {
    const u1Db = userDb("u1", { email: "u1@example.com", email_verified: true });
    const u2Db = userDb("u2", { email: "u2@example.com", email_verified: true });
    const superDb = userDb("super1", { email: SUPER_ADMIN_EMAIL, email_verified: true });

    await assertSucceeds(
      setDoc(doc(u1Db, "support_tickets", "t1"), {
        userUid: "u1",
        userEmail: "u1@example.com",
        userName: "U1",
        subject: "Dice question",
        message: "How does Quick Blitz work?",
        status: "OPEN",
        createdAt: serverTimestamp(),
      })
    );

    await assertFails(getDoc(doc(u2Db, "support_tickets", "t1")));
    await assertSucceeds(getDocs(query(collection(u1Db, "support_tickets"), where("userUid", "==", "u1"))));
    await assertSucceeds(updateDoc(doc(superDb, "support_tickets", "t1"), { status: "RESOLVED" }));

    await assertSucceeds(
      setDoc(doc(u1Db, "ai_usage", "usage1"), {
        userUid: "u1",
        feature: "PLAYER_CHAT",
        model: "gemini-4-hydrogen",
        status: "SUCCESS",
        latencyMs: 320,
        tokenEstimate: 120,
        createdAt: serverTimestamp(),
      })
    );
    await assertFails(deleteDoc(doc(u1Db, "ai_usage", "usage1")));

    await assertSucceeds(
      setDoc(doc(superDb, "admin_activity_logs", "log1"), {
        actorUid: "super1",
        actorEmail: SUPER_ADMIN_EMAIL,
        actorRole: "SUPER_ADMIN",
        action: "UPDATE_SETTINGS",
        details: "Enabled maintenance mode",
        authorized: true,
        rateLimited: false,
        createdAt: serverTimestamp(),
      })
    );
    // Audit logs cannot be deleted or tampered with even by super admin
    await assertFails(deleteDoc(doc(superDb, "admin_activity_logs", "log1")));
  });

  test("rooms enforce PRIVATE_TESTING isolation, matches and reports restrict cross-user tampering", async () => {
    const u1Db = userDb("u1", { email: "u1@example.com", email_verified: true });
    const u2Db = userDb("u2", { email: "u2@example.com", email_verified: true });
    const superDb = userDb("super1", { email: SUPER_ADMIN_EMAIL, email_verified: true });

    // Regular user CANNOT create PRIVATE_TESTING sandbox room
    await assertFails(
      setDoc(doc(u1Db, "rooms", "priv1"), {
        roomId: "priv1",
        displayCode: "TEST01",
        hostUid: "u1",
        mode: "PASS_AND_PLAY",
        variant: "CLASSIC",
        environment: "PRIVATE_TESTING",
        status: "ACTIVE",
        maxPlayers: 4,
        teamMode: false,
        createdAt: serverTimestamp(),
      })
    );

    // Super admin CAN create PRIVATE_TESTING room, regular user CANNOT read it
    await assertSucceeds(
      setDoc(doc(superDb, "rooms", "priv1"), {
        roomId: "priv1",
        displayCode: "TEST01",
        hostUid: "super1",
        mode: "PASS_AND_PLAY",
        variant: "CLASSIC",
        environment: "PRIVATE_TESTING",
        status: "ACTIVE",
        maxPlayers: 4,
        teamMode: false,
        createdAt: serverTimestamp(),
      })
    );
    await assertFails(getDoc(doc(u1Db, "rooms", "priv1")));

    // Regular user can create public/local room
    await assertSucceeds(
      setDoc(doc(u1Db, "rooms", "pub1"), {
        roomId: "pub1",
        displayCode: "PUB101",
        hostUid: "u1",
        mode: "ONLINE_MULTIPLAYER",
        variant: "CLASSIC",
        environment: "PUBLIC_COMPETITIVE",
        status: "ACTIVE",
        maxPlayers: 4,
        teamMode: false,
        createdAt: serverTimestamp(),
      })
    );

    // Matches: owner can create and read own match, cannot read another user's match
    await assertSucceeds(
      setDoc(doc(u1Db, "matches", "m1"), {
        ownerUid: "u1",
        mode: "Classic 4P",
        rank: 1,
        coinsEarned: 250,
        xpEarned: 60,
        tokensCaptured: 3,
        reported: false,
        createdAt: serverTimestamp(),
      })
    );
    await assertFails(getDoc(doc(u2Db, "matches", "m1")));
    await assertSucceeds(getDoc(doc(superDb, "matches", "m1")));

    // Payment orders: user creates PENDING only, cannot self-approve; admin approves
    await assertFails(
      setDoc(doc(u1Db, "payment_orders", "ord_cheat"), {
        id: "ord_cheat",
        userId: "u1",
        packageId: "pkg_1",
        transactionId: "TRX12345",
        amountBdt: 100,
        status: "APPROVED",
        createdAt: serverTimestamp(),
      })
    );
    await assertSucceeds(
      setDoc(doc(u1Db, "payment_orders", "ord1"), {
        id: "ord1",
        userId: "u1",
        packageId: "pkg_1",
        transactionId: "TRX99999",
        amountBdt: 100,
        status: "PENDING",
        createdAt: serverTimestamp(),
      })
    );
    await assertFails(updateDoc(doc(u1Db, "payment_orders", "ord1"), { status: "APPROVED" }));
    await assertSucceeds(updateDoc(doc(superDb, "payment_orders", "ord1"), { status: "APPROVED" }));

    // Reports & login activity immutability
    await assertSucceeds(
      setDoc(doc(u1Db, "user_reports", "rep1"), {
        reporterUid: "u1",
        targetUid: "u2",
        reason: "Stalling",
        details: "Timeout abuse",
        status: "OPEN",
        createdAt: serverTimestamp(),
      })
    );
    await assertFails(getDoc(doc(u2Db, "user_reports", "rep1")));
    await assertSucceeds(updateDoc(doc(superDb, "user_reports", "rep1"), { status: "REVIEWED" }));

    await assertSucceeds(
      setDoc(doc(u1Db, "login_activity", "la1"), {
        uid: "u1",
        email: "u1@example.com",
        eventType: "GOOGLE_SIGN_IN",
        suspicious: false,
        createdAt: serverTimestamp(),
      })
    );
    await assertFails(deleteDoc(doc(superDb, "login_activity", "la1")));
  });

  test("suspicious_events allow signed-in telemetry creation, moderator review only, and block unauthorized reads/deletes", async () => {
    const u1Db = userDb("u1", { email: "u1@example.com", email_verified: true });
    const u2Db = userDb("u2", { email: "u2@example.com", email_verified: true });
    const superDb = userDb("super1", { email: SUPER_ADMIN_EMAIL, email_verified: true });

    // User cannot bypass PENDING_REVIEW on creation
    await assertFails(
      setDoc(doc(u1Db, "suspicious_events", "ac_bad"), {
        eventId: "ac_bad",
        roomId: "FLR-111",
        matchSessionId: "SES-111",
        playerId: "u1",
        playerName: "Player1",
        reportedByUid: "u1",
        eventType: "MODIFIED_PAYLOAD",
        severityWeight: 30,
        details: "Client dice attempt",
        reviewStatus: "CONFIRMED_ABUSE",
        createdAt: serverTimestamp(),
      })
    );

    await assertSucceeds(
      setDoc(doc(u1Db, "suspicious_events", "ac_1"), {
        eventId: "ac_1",
        roomId: "FLR-111",
        matchSessionId: "SES-111",
        playerId: "u1",
        playerName: "Player1",
        reportedByUid: "u1",
        eventType: "MODIFIED_PAYLOAD",
        severityWeight: 30,
        details: "Client dice attempt",
        reviewStatus: "PENDING_REVIEW",
        createdAt: serverTimestamp(),
      })
    );

    // Regular users cannot read or review suspicious events
    await assertFails(getDoc(doc(u1Db, "suspicious_events", "ac_1")));
    await assertFails(getDocs(collection(u2Db, "suspicious_events")));
    await assertFails(updateDoc(doc(u1Db, "suspicious_events", "ac_1"), { reviewStatus: "DISMISSED" }));

    // Admin/Super Admin can read & manually review, but never delete
    await assertSucceeds(getDoc(doc(superDb, "suspicious_events", "ac_1")));
    await assertSucceeds(
      updateDoc(doc(superDb, "suspicious_events", "ac_1"), {
        reviewStatus: "CONFIRMED_ABUSE",
        reviewedByUid: "super1",
        reviewNote: "Verified tampered payload",
        updatedAt: serverTimestamp(),
      })
    );
    await assertFails(deleteDoc(doc(superDb, "suspicious_events", "ac_1")));
  });

  test("store products, price history, ad_settings, and owner_actions enforce RBAC and immutability", async () => {
    const u1Db = userDb("u1", { email: "u1@example.com", email_verified: true });
    const superDb = userDb("super1", { email: SUPER_ADMIN_EMAIL, email_verified: true });

    // Regular user cannot create store products
    await assertFails(
      setDoc(doc(u1Db, "products", "prod_1"), {
        id: "prod_1",
        name: "VIP Crown",
        category: "VIP",
        currentPrice: 200,
        salePrice: 150,
        discountPercent: 25,
        minAllowedPrice: 50,
        maxAllowedPrice: 1000,
        isActive: true,
        availability: "ACTIVE",
        createdAt: serverTimestamp(),
      })
    );

    // Super admin creates store product with valid bounds
    await assertSucceeds(
      setDoc(doc(superDb, "products", "prod_1"), {
        id: "prod_1",
        name: "VIP Crown",
        category: "VIP",
        currentPrice: 200,
        salePrice: 150,
        discountPercent: 25,
        minAllowedPrice: 50,
        maxAllowedPrice: 1000,
        isActive: true,
        availability: "ACTIVE",
        createdAt: serverTimestamp(),
      })
    );

    // Regular user can read store products
    await assertSucceeds(getDoc(doc(u1Db, "products", "prod_1")));

    // Out-of-bounds price must fail even for super admin
    await assertFails(
      updateDoc(doc(superDb, "products", "prod_1"), {
        currentPrice: 25,
      })
    );

    // Immutable price history: admin creates, nobody can read as regular user or update/delete
    await assertSucceeds(
      setDoc(doc(superDb, "product_price_history", "ph_1"), {
        id: "ph_1",
        productId: "prod_1",
        productName: "VIP Crown",
        previousPrice: 200,
        newPrice: 250,
        changedByUid: "super1",
        reason: "Seasonal adjustment",
        createdAt: serverTimestamp(),
      })
    );
    await assertFails(getDoc(doc(u1Db, "product_price_history", "ph_1")));
    await assertFails(deleteDoc(doc(superDb, "product_price_history", "ph_1")));

    // Monetag ad_settings: regular user can read, only admin can write
    await assertFails(
      setDoc(doc(u1Db, "ad_settings", "monetag_HOME"), {
        id: "monetag_HOME",
        provider: "MONETAG",
        placement: "HOME",
        enabled: true,
        zoneId: "123456",
        directLinkUrl: "https://example.com",
        cooldownSeconds: 120,
        maxPerSession: 4,
        testMode: true,
        updatedByUid: "u1",
        createdAt: serverTimestamp(),
      })
    );
    await assertSucceeds(
      setDoc(doc(superDb, "ad_settings", "monetag_HOME"), {
        id: "monetag_HOME",
        provider: "MONETAG",
        placement: "HOME",
        enabled: true,
        zoneId: "123456",
        directLinkUrl: "https://example.com",
        cooldownSeconds: 120,
        maxPerSession: 4,
        testMode: true,
        updatedByUid: "super1",
        createdAt: serverTimestamp(),
      })
    );
    await assertSucceeds(getDoc(doc(u1Db, "ad_settings", "monetag_HOME")));

    // Immutable owner_actions
    await assertSucceeds(
      setDoc(doc(superDb, "owner_actions", "oa_1"), {
        id: "oa_1",
        ownerUid: "super1",
        ownerEmail: SUPER_ADMIN_EMAIL,
        action: "SET_NEXT_DICE",
        targetType: "DICE",
        targetId: "room_1",
        roomId: "room_1",
        details: "Queued 6 in testing room",
        createdAt: serverTimestamp(),
      })
    );
    await assertFails(getDoc(doc(u1Db, "owner_actions", "oa_1")));
    await assertFails(deleteDoc(doc(superDb, "owner_actions", "oa_1")));
  });
});
