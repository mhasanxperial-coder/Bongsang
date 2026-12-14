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
const ADMIN_UID = "admin_789";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastDate(offsetMs = 5000) {
  return new Date(Date.now() - offsetMs);
}

function futureDate(offsetMs = 60000) {
  return new Date(Date.now() + offsetMs);
}

function validProjectPayload(ownerId, publicProject = true) {
  const ts = pastDate(10000);
  return {
    ownerId,
    ownerName: "Budi Santoso",
    name: "Gedung Serbaguna BNB",
    location: "Jakarta Selatan",
    clientName: "PT Karya Mandiri",
    picName: "Ir. Andi Wijaya",
    description: "Pembangunan struktur dan finishing 3 lantai",
    publicProject,
    status: "AKTIF",
    overallProgressPercent: 42.5,
    previousWeekPercent: 35.0,
    currentWeekPercent: 7.5,
    latestThursdayCutoff: "2026-12-17",
    latestBillingStatus: "DIAJUKAN",
    createdAt: ts,
    updatedAt: ts,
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

test("Unauthenticated user cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("projects").where("publicProject", "==", true).get());
  await assertFails(unauthDb.collection("projects").doc("proj_1").set(validProjectPayload(ALICE_UID)));
  await assertFails(unauthDb.collection("guest_comments").where("publicProject", "==", true).get());
});

test("User profile isolation and strict schema enforcement", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastDate();

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice Site Manager",
      preferredMode: "USER",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      preferredMode: "GUEST",
      updatedAt: pastDate(1000),
    })
  );

  // Bob cannot read or write Alice's profile
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      displayName: "Hijacked",
      updatedAt: pastDate(1000),
    })
  );
});

test("Project ownership: owner can create/edit/delete, another user cannot edit/delete, guest can read public only", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  // Alice creates a public project and a private project
  await assertSucceeds(aliceDb.collection("projects").doc("proj_pub").set(validProjectPayload(ALICE_UID, true)));
  await assertSucceeds(aliceDb.collection("projects").doc("proj_priv").set(validProjectPayload(ALICE_UID, false)));

  // Reject ghost field or @DocumentId "id" field or future timestamp
  await assertFails(
    aliceDb.collection("projects").doc("proj_bad").set({
      ...validProjectPayload(ALICE_UID, true),
      id: "proj_bad",
    })
  );
  await assertFails(
    aliceDb.collection("projects").doc("proj_future").set({
      ...validProjectPayload(ALICE_UID, true),
      createdAt: futureDate(),
    })
  );

  // Alice updates her own project
  await assertSucceeds(
    aliceDb.collection("projects").doc("proj_pub").update({
      name: "Gedung Serbaguna BNB Tahap 2",
      updatedAt: pastDate(1000),
    })
  );

  // Bob queries public projects (Guest list) -> succeeds
  await assertSucceeds(bobDb.collection("projects").where("publicProject", "==", true).get());

  // Bob queries unfiltered projects -> fails
  await assertFails(bobDb.collection("projects").get());

  // Bob cannot read Alice's private project, nor edit/delete Alice's public project
  await assertFails(bobDb.collection("projects").doc("proj_priv").get());
  await assertFails(
    bobDb.collection("projects").doc("proj_pub").update({
      name: "Hacked",
      updatedAt: pastDate(1000),
    })
  );
  await assertFails(bobDb.collection("projects").doc("proj_pub").delete());
});

test("Subcollections: SPK, Workers, Oknam, Weekly/Monthly Recaps, Billing, Shopdrawing parity and isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastDate(8000);

  await assertSucceeds(aliceDb.collection("projects").doc("proj_1").set(validProjectPayload(ALICE_UID, true)));

  // SPK
  await assertSucceeds(
    aliceDb.collection("projects").doc("proj_1").collection("spks").doc("spk_1").set({
      projectId: "proj_1",
      ownerId: ALICE_UID,
      publicProject: true,
      spkNumber: "SPK-001/BNB/2026",
      title: "Pekerjaan Struktur Lt 1-3",
      contractorName: "CV Bangun Jaya",
      scopeOfWork: "Pondasi, kolom, balok, pelat lantai",
      contractValue: 450000000,
      startDate: "2026-11-01",
      endDate: "2027-02-28",
      status: "AKTIF",
      notes: "Sesuai gambar kerja",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Worker (Penanggung Jawab / Mandor / Pekerja Tukang-Kenek)
  await assertSucceeds(
    aliceDb.collection("projects").doc("proj_1").collection("workers").doc("wrk_1").set({
      projectId: "proj_1",
      ownerId: ALICE_UID,
      publicProject: true,
      name: "Pak Slamet",
      role: "PEKERJA",
      workerStatus: "TUKANG",
      workArea: "Lantai 2",
      activeStatus: "AKTIF",
      notes: "Tukang batu & plesteran",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Oknam Item
  await assertSucceeds(
    aliceDb.collection("projects").doc("proj_1").collection("oknam_items").doc("ok_1").set({
      projectId: "proj_1",
      ownerId: ALICE_UID,
      publicProject: true,
      groupName: "Pekerjaan Dinding",
      itemName: "Pasangan Bata Ringan",
      unit: "m2",
      targetVolume: 250.0,
      previousWeekVolume: 100.0,
      currentWeekVolume: 45.0,
      unitPrice: 135000,
      weightPercent: 15.0,
      thursdayCutoffKey: "2026-12-17",
      monthKey: "2026-12",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Weekly & Monthly Recaps
  await assertSucceeds(
    aliceDb.collection("projects").doc("proj_1").collection("weekly_recaps").doc("w_2026_12_17").set({
      projectId: "proj_1",
      ownerId: ALICE_UID,
      publicProject: true,
      thursdayDate: "2026-12-17",
      weekLabel: "Kamis, 17 Des 2026",
      monthKey: "2026-12",
      previousWeekPercent: 40.0,
      currentWeekPercent: 18.0,
      cumulativePercent: 58.0,
      totalItemsCount: 1,
      totalOpnameValue: 19575000,
      closed: false,
      groupSummaryText: "Pekerjaan Dinding: 58.0%",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("projects").doc("proj_1").collection("monthly_recaps").doc("m_2026_12").set({
      projectId: "proj_1",
      ownerId: ALICE_UID,
      publicProject: true,
      monthKey: "2026-12",
      monthLabel: "Desember 2026",
      monthlyDeltaPercent: 18.0,
      cumulativePercent: 58.0,
      thursdayClosingCount: 1,
      totalOpnameValue: 19575000,
      groupSummaryText: "Pekerjaan Dinding: 58.0%",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Billing
  await assertSucceeds(
    aliceDb.collection("projects").doc("proj_1").collection("billings").doc("bill_1").set({
      projectId: "proj_1",
      ownerId: ALICE_UID,
      publicProject: true,
      billingNumber: "TAG-001/BNB/XII/2026",
      termName: "Termin 1 (Progress 30%)",
      progressPercent: 30.0,
      amount: 135000000,
      submittedDate: "2026-12-10",
      status: "DIAJUKAN",
      notes: "Menunggu verifikasi konsultan",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Shopdrawing with native Maps/Lists for highlighter strokes & text annotations
  await assertSucceeds(
    aliceDb.collection("projects").doc("proj_1").collection("shopdrawings").doc("sd_1").set({
      projectId: "proj_1",
      ownerId: ALICE_UID,
      publicProject: true,
      title: "Denah Kolom Lantai 1",
      fileName: "denah_kolom_lt1.pdf",
      fileType: "PDF",
      localFileUri: "shopdrawings/denah_kolom_lt1.pdf",
      pageCount: 2,
      strokes: [
        {
          colorHex: 0xFFFFEE58,
          widthDp: 18.0,
          isHighlighter: true,
          pageIndex: 0,
          points: [{ x: 0.1, y: 0.2 }, { x: 0.5, y: 0.25 }],
        },
      ],
      textAnnotations: [
        {
          id: "txt_1",
          text: "Revisi as K-1",
          x: 0.35,
          y: 0.45,
          colorHex: 0xFFDC2626,
          fontSizeSp: 14.0,
          pageIndex: 0,
        },
      ],
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Bob (Guest/Other User) can read public subcollections via publicProject == true query
  await assertSucceeds(
    bobDb.collection("projects").doc("proj_1").collection("oknam_items").where("publicProject", "==", true).get()
  );

  // Bob CANNOT create, update, or delete any item in Alice's project
  await assertFails(
    bobDb.collection("projects").doc("proj_1").collection("billings").doc("bill_1").update({
      status: "DISETUJUI",
      updatedAt: pastDate(1000),
    })
  );
  await assertFails(
    bobDb.collection("projects").doc("proj_1").collection("workers").doc("wrk_1").delete()
  );
});

test("Guest comments: guest can post on public project, owner can mark readByOwner, email spoof rejected", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastDate(5000);

  await assertSucceeds(aliceDb.collection("projects").doc("proj_1").set(validProjectPayload(ALICE_UID, true)));

  // Bob posts a guest comment
  await assertSucceeds(
    bobDb.collection("guest_comments").doc("cmt_1").set({
      projectId: "proj_1",
      projectName: "Gedung Serbaguna BNB",
      projectOwnerId: ALICE_UID,
      publicProject: true,
      authorUid: BOB_UID,
      authorName: "Tamu Proyek",
      authorRole: "TAMU",
      message: "Mohon cek ulang ketebalan acian dinding timur.",
      readByOwner: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Alice queries unread comments for her projects -> succeeds
  await assertSucceeds(
    aliceDb.collection("guest_comments").where("projectOwnerId", "==", ALICE_UID).get()
  );

  // Alice marks comment as read
  await assertSucceeds(
    aliceDb.collection("guest_comments").doc("cmt_1").update({
      readByOwner: true,
      updatedAt: pastDate(1000),
    })
  );

  // Bob cannot mark readByOwner on Alice's behalf
  await assertFails(
    bobDb.collection("guest_comments").doc("cmt_1").update({
      readByOwner: false,
      updatedAt: pastDate(1000),
    })
  );

  // Spoofed unverified admin email cannot edit Alice's project
  const spoofAdminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: "bongsang8788@gmail.com",
    email_verified: false,
  }).firestore();
  await assertFails(
    spoofAdminDb.collection("projects").doc("proj_1").update({
      name: "Spoofed Admin",
      updatedAt: pastDate(1000),
    })
  );

  // Verified admin email succeeds
  const realAdminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: "bongsang8788@gmail.com",
    email_verified: true,
  }).firestore();
  await assertSucceeds(
    realAdminDb.collection("projects").doc("proj_1").update({
      name: "Reviewed by Admin",
      updatedAt: pastDate(1000),
    })
  );
});
