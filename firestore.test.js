const {
  initializeTestEnvironment,
  assertSucceeds,
  assertFails,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const DATABASE_ID = "ai-studio-android-prospect-3d44993e-e4a6-49ef-ae7c-5b914118cf86";
const [HOST, PORT_STR] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const PORT = parseInt(PORT_STR, 10);

let testEnv;

function validTimestamp() {
  return new Date(Date.now() - 1000);
}

function validUserProfile(uid, overrides = {}) {
  const ts = validTimestamp();
  return {
    uid,
    displayName: "Koffi Jean",
    firstName: "Jean",
    lastName: "Koffi",
    email: `${uid}@example.com`,
    country: "Côte d'Ivoire",
    role: "user",
    active: true,
    createdAt: ts,
    updatedAt: ts,
    ...overrides,
  };
}

function validWorkspaceConfig(uid, overrides = {}) {
  const ts = validTimestamp();
  return {
    userId: uid,
    displayName: "Koffi Jean",
    userCountry: "Côte d'Ivoire",
    currencySymbol: "F",
    commissionRate: 5.0,
    cashbackRate: 2.0,
    priceCoefficient: 1.2,
    withdrawalThreshold: 10000,
    monthlySalesGoal: 300000,
    monthlyRecruitsGoal: 5,
    themeMode: "SYSTEM",
    countries: ["Côte d'Ivoire", "Sénégal"],
    categories: ["Compléments alimentaires", "Soins corporels"],
    createdAt: ts,
    updatedAt: ts,
    ...overrides,
  };
}

function validMember(uid, localId = 1, overrides = {}) {
  const ts = validTimestamp();
  return {
    userId: uid,
    localId,
    name: "Awa Diallo",
    whatsappPhone: "22507010203",
    country: "Côte d'Ivoire",
    status: "NOUVEAU",
    packLevel: "Étudiant",
    registrationDate: 1750000000000,
    notes: "Intéressée par les soins corporels",
    interestType: "PRODUITS",
    lastActivityAt: 1750000000000,
    createdAt: ts,
    updatedAt: ts,
    ...overrides,
  };
}

function validSale(uid, localId = 1, overrides = {}) {
  const ts = validTimestamp();
  return {
    userId: uid,
    localId,
    clientName: "Awa Diallo",
    productName: "Pâte dentifrice",
    quantity: 2,
    partnerUnitPrice: 2500,
    sellingUnitPrice: 3000,
    saleDate: 1750000000000,
    status: "EN_ATTENTE",
    creditedCommission: 0,
    creditedCashback: 0,
    deliveryStatus: "EN_PREPARATION",
    createdAt: ts,
    updatedAt: ts,
    ...overrides,
  };
}

function validFollowUp(uid, localId = 1, overrides = {}) {
  const ts = validTimestamp();
  return {
    userId: uid,
    localId,
    clientName: "Awa Diallo",
    whatsappPhone: "22507010203",
    dueDate: 1750100000000,
    reason: "SUIVI",
    productName: "Pâte dentifrice",
    message: "Bonjour Awa, comment appréciez-vous le produit ?",
    done: false,
    createdAt: ts,
    updatedAt: ts,
    ...overrides,
  };
}

before(async () => {
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      host: HOST,
      port: PORT,
      rules: fs.readFileSync("./firestore.rules", "utf8"),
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

async function seedUsers() {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    const db = context.firestore();
    await db.doc("users/alice").set(validUserProfile("alice", { role: "user", active: true }));
    await db.doc("users/bob").set(validUserProfile("bob", { role: "user", active: true }));
    await db.doc("users/admin1").set(validUserProfile("admin1", { role: "admin", active: true }));
    await db.doc("users/disabledUser").set(validUserProfile("disabledUser", { role: "user", active: false }));
    await db.doc("users/bob/members/m_1").set(validMember("bob", 1));
  });
}

test("unauthenticated users cannot read, list, or write users or subcollections", async () => {
  await seedUsers();
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.doc("users/alice").get());
  await assertFails(unauthDb.collection("users").get());
  await assertFails(unauthDb.doc("users/alice").set(validUserProfile("alice")));
  await assertFails(unauthDb.collection("users/alice/members").get());
  await assertFails(unauthDb.doc("users/alice/members/m_1").set(validMember("alice", 1)));
});

test("self-registration enforces role=='user', active==true, uid==auth.uid, and valid timestamps", async () => {
  const aliceDb = testEnv.authenticatedContext("alice", { email: "alice@example.com" }).firestore();

  // Valid registration succeeds
  await assertSucceeds(aliceDb.doc("users/alice").set(validUserProfile("alice")));

  // Self-escalation to admin fails
  await testEnv.clearFirestore();
  await assertFails(
    aliceDb.doc("users/alice").set(validUserProfile("alice", { role: "admin" }))
  );

  // Creating another user's profile fails
  await assertFails(
    aliceDb.doc("users/bob").set(validUserProfile("bob"))
  );

  // Spoofed uid inside payload fails
  await assertFails(
    aliceDb.doc("users/alice").set(validUserProfile("alice", { uid: "bob" }))
  );

  // Creating inactive profile fails
  await assertFails(
    aliceDb.doc("users/alice").set(validUserProfile("alice", { active: false }))
  );

  // Future timestamp fails
  await assertFails(
    aliceDb.doc("users/alice").set(
      validUserProfile("alice", { createdAt: new Date(Date.now() + 60_000) })
    )
  );

  // Unknown extra field fails
  await assertFails(
    aliceDb.doc("users/alice").set(validUserProfile("alice", { ghostField: "x" }))
  );
});

test("owner can update profile fields but cannot escalate role, change active, or mutate createdAt", async () => {
  await seedUsers();
  const aliceDb = testEnv.authenticatedContext("alice").firestore();

  // Allowed profile update
  await assertSucceeds(
    aliceDb.doc("users/alice").update({
      country: "Sénégal",
      displayName: "Koffi J.",
      updatedAt: validTimestamp(),
    })
  );

  // Role escalation fails
  await assertFails(
    aliceDb.doc("users/alice").update({
      role: "admin",
      updatedAt: validTimestamp(),
    })
  );

  // Disabling/toggling active flag as non-admin fails
  await assertFails(
    aliceDb.doc("users/alice").update({
      active: false,
      updatedAt: validTimestamp(),
    })
  );

  // Tampering createdAt fails
  await assertFails(
    aliceDb.doc("users/alice").update({
      createdAt: new Date(Date.now() - 50000),
      updatedAt: validTimestamp(),
    })
  );

  // Disabled user cannot update own profile
  const disabledDb = testEnv.authenticatedContext("disabledUser").firestore();
  await assertFails(
    disabledDb.doc("users/disabledUser").update({
      country: "Togo",
      updatedAt: validTimestamp(),
    })
  );
});

test("single primary admin can list users and manage activation, but role promotion is immutable", async () => {
  await seedUsers();
  const aliceDb = testEnv.authenticatedContext("alice").firestore();
  const adminDb = testEnv.authenticatedContext("admin1").firestore();

  // Non-admin cannot list users or read bob
  await assertFails(aliceDb.collection("users").get());
  await assertFails(aliceDb.doc("users/bob").get());

  // Admin can list all users
  await assertSucceeds(adminDb.collection("users").get());

  // Admin can disable and re-enable bob
  await assertSucceeds(
    adminDb.doc("users/bob").update({
      active: false,
      updatedAt: validTimestamp(),
    })
  );
  await assertSucceeds(
    adminDb.doc("users/bob").update({
      active: true,
      updatedAt: validTimestamp(),
    })
  );

  // Even admin cannot promote another user to admin from client code (single primary admin invariant)
  await assertFails(
    adminDb.doc("users/bob").update({
      role: "admin",
      updatedAt: validTimestamp(),
    })
  );
});

test("cross-user isolation and disabled-account enforcement on subcollections", async () => {
  await seedUsers();
  const aliceDb = testEnv.authenticatedContext("alice").firestore();
  const disabledDb = testEnv.authenticatedContext("disabledUser").firestore();

  // Alice cannot read, list, or write Bob's members
  await assertFails(aliceDb.doc("users/bob/members/m_1").get());
  await assertFails(aliceDb.collection("users/bob/members").get());
  await assertFails(aliceDb.doc("users/bob/members/m_2").set(validMember("bob", 2)));

  // Disabled user cannot create config or members
  await assertFails(
    disabledDb.doc("users/disabledUser/config/workspace").set(validWorkspaceConfig("disabledUser"))
  );
  await assertFails(
    disabledDb.doc("users/disabledUser/members/m_1").set(validMember("disabledUser", 1))
  );
});

test("active user CRUD, partial updates, sales terminal state lock, and list queries", async () => {
  await seedUsers();
  const aliceDb = testEnv.authenticatedContext("alice").firestore();

  // Workspace config CRUD
  await assertSucceeds(
    aliceDb.doc("users/alice/config/workspace").set(validWorkspaceConfig("alice"))
  );
  await assertSucceeds(
    aliceDb.doc("users/alice/config/workspace").update({
      themeMode: "DARK",
      updatedAt: validTimestamp(),
    })
  );

  // Member create, list, partial update, delete
  await assertSucceeds(aliceDb.doc("users/alice/members/m_1").set(validMember("alice", 1)));
  await assertSucceeds(aliceDb.collection("users/alice/members").get());
  await assertSucceeds(
    aliceDb.doc("users/alice/members/m_1").update({
      status: "CLIENT",
      updatedAt: validTimestamp(),
    })
  );
  // Attempting to tamper localId fails
  await assertFails(
    aliceDb.doc("users/alice/members/m_1").update({
      localId: 99,
      updatedAt: validTimestamp(),
    })
  );

  // FollowUp with `done` (not `isDone`)
  await assertSucceeds(aliceDb.doc("users/alice/followUps/f_1").set(validFollowUp("alice", 1)));
  await assertSucceeds(
    aliceDb.doc("users/alice/followUps/f_1").update({
      done: true,
      completedAt: 1750200000000,
      updatedAt: validTimestamp(),
    })
  );

  // Sale lifecycle and terminal ANNULEE lock
  await assertSucceeds(aliceDb.doc("users/alice/sales/s_1").set(validSale("alice", 1)));
  await assertSucceeds(
    aliceDb.doc("users/alice/sales/s_1").update({
      status: "ANNULEE",
      updatedAt: validTimestamp(),
    })
  );
  // Re-activating an ANNULEE sale fails
  await assertFails(
    aliceDb.doc("users/alice/sales/s_1").update({
      status: "CONFIRMEE",
      updatedAt: validTimestamp(),
    })
  );

  // ActivityLog is immutable after create
  const ts = validTimestamp();
  await assertSucceeds(
    aliceDb.doc("users/alice/activityLogs/a_1").set({
      userId: "alice",
      localId: 1,
      timestamp: 1750000000000,
      title: "Connexion",
      details: "Session ouverte",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertFails(
    aliceDb.doc("users/alice/activityLogs/a_1").update({
      title: "Tampered",
      updatedAt: validTimestamp(),
    })
  );

  // Packs & templates & products & clients & interactions & withdrawals
  await assertSucceeds(
    aliceDb.doc("users/alice/packs/p_silver").set({
      userId: "alice",
      name: "Silver",
      amount: 135000,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    aliceDb.doc("users/alice/templates/tpl_1").set({
      userId: "alice",
      title: "Suivi",
      reason: "SUIVI",
      body: "Bonjour {nom}",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    aliceDb.doc("users/alice/products/pr_1").set({
      userId: "alice",
      localId: 1,
      name: "Savon Bambou",
      category: "Soins corporels",
      partnerPrice: 3000,
      sellingPrice: 3600,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    aliceDb.doc("users/alice/clients/c_1").set({
      userId: "alice",
      localId: 1,
      memberId: 1,
      name: "Awa Diallo",
      whatsappPhone: "22507010203",
      country: "Côte d'Ivoire",
      interestType: "PRODUITS",
      clientCreatedAt: 1750000000000,
      totalOrders: 1,
      totalSpent: 6000,
      notes: "",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    aliceDb.doc("users/alice/interactions/i_1").set({
      userId: "alice",
      localId: 1,
      memberId: 1,
      timestamp: 1750000000000,
      channel: "WHATSAPP",
      summary: "Premier contact",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    aliceDb.doc("users/alice/withdrawals/w_1").set({
      userId: "alice",
      localId: 1,
      amount: 15000,
      requestDate: 1750000000000,
      note: "Mobile Money",
      createdAt: ts,
      updatedAt: ts,
    })
  );
});

test("multi-sector businessSystem and businessSystems work on create/update while enforcing validation and preventing privilege escalation", async () => {
  const charlieDb = testEnv.authenticatedContext("charlie", { email: "charlie@example.com" }).firestore();

  // Registration WITH optional businessSystem and businessSystems succeeds
  await assertSucceeds(
    charlieDb.doc("users/charlie").set(
      validUserProfile("charlie", {
        businessSystem: "Immobilier",
        businessSystems: ["Immobilier", "Services"],
      })
    )
  );

  // Updating businessSystem and businessSystems as owner succeeds
  await assertSucceeds(
    charlieDb.doc("users/charlie").update({
      businessSystem: "Services",
      businessSystems: ["Services", "Longrich"],
      updatedAt: validTimestamp(),
    })
  );

  // Attempting to escalate role alongside a businessSystems update STILL fails
  await assertFails(
    charlieDb.doc("users/charlie").update({
      businessSystem: "Longrich",
      role: "admin",
      updatedAt: validTimestamp(),
    })
  );

  // Invalid type or > 80 chars in businessSystem fails
  await assertFails(
    charlieDb.doc("users/charlie").update({
      businessSystem: 12345,
      updatedAt: validTimestamp(),
    })
  );
  await assertFails(
    charlieDb.doc("users/charlie").update({
      businessSystem: "X".repeat(81),
      updatedAt: validTimestamp(),
    })
  );

  // WorkspaceConfig WITH activeBusinessSystem & businessSystems succeeds and supports partial update
  await assertSucceeds(
    charlieDb.doc("users/charlie/config/workspace").set(
      validWorkspaceConfig("charlie", {
        activeBusinessSystem: "Immobilier",
        businessSystems: ["Immobilier", "Services"],
      })
    )
  );
  await assertSucceeds(
    charlieDb.doc("users/charlie/config/workspace").update({
      activeBusinessSystem: "Services",
      businessSystems: ["Services", "Tasly"],
      updatedAt: validTimestamp(),
    })
  );

  // WorkspaceConfig invalid type for activeBusinessSystem fails
  await assertFails(
    charlieDb.doc("users/charlie/config/workspace").update({
      activeBusinessSystem: { bad: true },
      updatedAt: validTimestamp(),
    })
  );

  // Member WITH businessSystem succeeds and supports update
  await assertSucceeds(
    charlieDb.doc("users/charlie/members/m_10").set(
      validMember("charlie", 10, {
        businessSystem: "Immobilier",
      })
    )
  );
  await assertSucceeds(
    charlieDb.doc("users/charlie/members/m_10").update({
      businessSystem: "Services",
      updatedAt: validTimestamp(),
    })
  );

  // Member with > 80 chars in businessSystem fails
  await assertFails(
    charlieDb.doc("users/charlie/members/m_10").update({
      businessSystem: "S".repeat(81),
      updatedAt: validTimestamp(),
    })
  );
});

test("only verified primary admin email can bootstrap admin role; unverified or other emails are rejected", async () => {
  // Unverified primary email cannot self-assign admin
  const unverifiedAdminDb = testEnv
    .authenticatedContext("primaryAdmin", {
      email: "gnanvidavid@gmail.com",
      email_verified: false,
    })
    .firestore();

  await assertFails(
    unverifiedAdminDb.doc("users/primaryAdmin").set(
      validUserProfile("primaryAdmin", {
        email: "gnanvidavid@gmail.com",
        role: "admin",
      })
    )
  );

  // Unverified primary email creates as user first, cannot self-promote before verifying
  await assertSucceeds(
    unverifiedAdminDb.doc("users/primaryAdmin").set(
      validUserProfile("primaryAdmin", {
        email: "gnanvidavid@gmail.com",
        role: "user",
      })
    )
  );
  await assertFails(
    unverifiedAdminDb.doc("users/primaryAdmin").update({
      role: "admin",
      updatedAt: validTimestamp(),
    })
  );

  // Once email_verified == true, primary admin email CAN elevate own role to admin
  const verifiedAdminDb = testEnv
    .authenticatedContext("primaryAdmin", {
      email: "gnanvidavid@gmail.com",
      email_verified: true,
    })
    .firestore();

  await assertSucceeds(
    verifiedAdminDb.doc("users/primaryAdmin").update({
      role: "admin",
      updatedAt: validTimestamp(),
    })
  );

  // Verified primary admin can also create directly with role=='admin'
  const verifiedAdmin2Db = testEnv
    .authenticatedContext("primaryAdmin2", {
      email: "gnanvidavid@gmail.com",
      email_verified: true,
    })
    .firestore();
  await assertSucceeds(
    verifiedAdmin2Db.doc("users/primaryAdmin2").set(
      validUserProfile("primaryAdmin2", {
        email: "gnanvidavid@gmail.com",
        role: "admin",
      })
    )
  );

  // Other verified email STILL cannot create or update as admin
  const otherVerifiedDb = testEnv
    .authenticatedContext("otherUser", {
      email: "other@example.com",
      email_verified: true,
    })
    .firestore();
  await assertFails(
    otherVerifiedDb.doc("users/otherUser").set(
      validUserProfile("otherUser", {
        email: "other@example.com",
        role: "admin",
      })
    )
  );
  await assertSucceeds(
    otherVerifiedDb.doc("users/otherUser").set(
      validUserProfile("otherUser", {
        email: "other@example.com",
        role: "user",
      })
    )
  );
  await assertFails(
    otherVerifiedDb.doc("users/otherUser").update({
      role: "admin",
      updatedAt: validTimestamp(),
    })
  );

  // Verified primary admin STILL cannot promote another user (otherUser) to admin
  await assertFails(
    verifiedAdminDb.doc("users/otherUser").update({
      role: "admin",
      updatedAt: validTimestamp(),
    })
  );
});


