const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const MANAGER_UID = "manager_uid_001";
const RESIDENT_UID = "resident_uid_002";
const STRANGER_UID = "stranger_uid_003";
const BUILDING_ID = "bld-nilufar-001";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastDate(msOffset = 5000) {
  return new Date(Date.now() - msOffset);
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

async function seedBuildingAndMember() {
  const created = pastDate(20000);
  await testEnv.withSecurityRulesDisabled(async (context) => {
    const db = context.firestore();
    await db
      .collection("buildings")
      .doc(BUILDING_ID)
      .set({
        ownerId: MANAGER_UID,
        managerUids: [MANAGER_UID],
        memberUids: [MANAGER_UID, RESIDENT_UID],
        name: "مجتمع مسکونی نیلوفر",
        address: "تهران، شریعتی",
        totalUnits: 12,
        totalFloors: 4,
        totalAreaSqm: 1200,
        managerPhone: "09121112233",
        managerName: "مهندس احمدی",
        baseCharge: 850000,
        chargeCalculationType: "BY_AREA",
        ratePerSqm: 7500,
        ratePerPerson: 120000,
        periodStartDate: "1403/07/01",
        periodEndDate: "1403/07/30",
        rules: "رعایت سکوت",
        relaySyncToken: "token-123",
        lastSyncTimestamp: Date.now() - 10000,
        createdAt: created,
        updatedAt: created,
      });
  });
}

test("Unauthenticated user cannot read or write any collection", async () => {
  await seedBuildingAndMember();
  const unauth = testEnv.unauthenticatedContext().firestore();

  await assertFails(unauth.collection("buildings").get());
  await assertFails(unauth.collection("buildings").doc(BUILDING_ID).get());
  await assertFails(
    unauth.collection("buildings").doc("bld-x").set({
      ownerId: MANAGER_UID,
      managerUids: [MANAGER_UID],
      memberUids: [MANAGER_UID],
      name: "Fake",
      totalUnits: 4,
      createdAt: pastDate(),
      updatedAt: pastDate(),
    })
  );
  await assertFails(unauth.collection("managers").doc(MANAGER_UID).get());
  await assertFails(unauth.collection("residents").doc(RESIDENT_UID).get());
});

test("Building lifecycle: valid create/update, query alignment, ghost field & @DocumentId id rejection", async () => {
  const managerDb = testEnv.authenticatedContext(MANAGER_UID).firestore();
  const strangerDb = testEnv.authenticatedContext(STRANGER_UID).firestore();
  const created = pastDate(10000);

  // Reject payload containing `@DocumentId` `"id"` key
  await assertFails(
    managerDb
      .collection("buildings")
      .doc(BUILDING_ID)
      .set({
        id: BUILDING_ID,
        ownerId: MANAGER_UID,
        managerUids: [MANAGER_UID],
        memberUids: [MANAGER_UID],
        name: "برج نیلوفر",
        totalUnits: 12,
        createdAt: created,
        updatedAt: created,
      })
  );

  // Reject future timestamp
  await assertFails(
    managerDb
      .collection("buildings")
      .doc(BUILDING_ID)
      .set({
        ownerId: MANAGER_UID,
        managerUids: [MANAGER_UID],
        memberUids: [MANAGER_UID],
        name: "برج نیلوفر",
        totalUnits: 12,
        createdAt: new Date(Date.now() + 60000),
        updatedAt: created,
      })
  );

  // Valid Kotlin create payload
  await assertSucceeds(
    managerDb
      .collection("buildings")
      .doc(BUILDING_ID)
      .set({
        ownerId: MANAGER_UID,
        managerUids: [MANAGER_UID],
        memberUids: [MANAGER_UID, RESIDENT_UID],
        name: "برج نیلوفر",
        address: "تهران، خیابان سرو",
        totalUnits: 12,
        totalFloors: 4,
        totalAreaSqm: 1200,
        managerPhone: "09121112233",
        managerName: "مهندس احمدی",
        baseCharge: 850000,
        chargeCalculationType: "BY_AREA",
        ratePerSqm: 7500,
        ratePerPerson: 120000,
        periodStartDate: "1403/07/01",
        periodEndDate: "1403/07/30",
        rules: "رعایت آرامش",
        relaySyncToken: "relay-1",
        lastSyncTimestamp: Date.now() - 1000,
        createdAt: created,
        updatedAt: created,
      })
  );

  // Filtered query matching Kotlin observeBuildings()
  await assertSucceeds(
    managerDb
      .collection("buildings")
      .where("memberUids", "array-contains", MANAGER_UID)
      .orderBy("name", "asc")
      .get()
  );

  // Unfiltered query must fail
  await assertFails(managerDb.collection("buildings").get());

  // Partial update succeeds without touching ownerId or createdAt
  await assertSucceeds(
    managerDb
      .collection("buildings")
      .doc(BUILDING_ID)
      .update({
        name: "برج نیلوفر طلایی",
        updatedAt: pastDate(1000),
      })
  );

  // Immutable createdAt mutation fails
  await assertFails(
    managerDb
      .collection("buildings")
      .doc(BUILDING_ID)
      .update({
        createdAt: pastDate(500),
        updatedAt: pastDate(500),
      })
  );

  // Non-member cannot read or update building
  await assertFails(strangerDb.collection("buildings").doc(BUILDING_ID).get());
  await assertFails(
    strangerDb
      .collection("buildings")
      .doc(BUILDING_ID)
      .update({ name: "Hijacked", updatedAt: pastDate(1000) })
  );
});

test("Units, Residents, Expenses, Announcements subcollections enforce parent manager & member isolation", async () => {
  await seedBuildingAndMember();
  const managerDb = testEnv.authenticatedContext(MANAGER_UID).firestore();
  const residentDb = testEnv.authenticatedContext(RESIDENT_UID).firestore();
  const strangerDb = testEnv.authenticatedContext(STRANGER_UID).firestore();
  const created = pastDate(10000);

  // Manager creates unit
  await assertSucceeds(
    managerDb
      .collection("buildings")
      .doc(BUILDING_ID)
      .collection("units")
      .doc("unit-1")
      .set({
        buildingId: BUILDING_ID,
        ownerId: MANAGER_UID,
        managerUids: [MANAGER_UID],
        memberUids: [MANAGER_UID, RESIDENT_UID],
        unitNumber: 1,
        residentName: "علی رضایی",
        residentPhone: "09120001111",
        areaSqm: 95.5,
        personCount: 3,
        floorNumber: 1,
        currentDebt: 0,
        membershipStatus: "Active",
        secretAccessKey: "SEC-01",
        createdBy: MANAGER_UID,
        createdAt: created,
        updatedAt: created,
      })
  );

  // Resident CANNOT create unit
  await assertFails(
    residentDb
      .collection("buildings")
      .doc(BUILDING_ID)
      .collection("units")
      .doc("unit-2")
      .set({
        buildingId: BUILDING_ID,
        ownerId: RESIDENT_UID,
        managerUids: [MANAGER_UID],
        memberUids: [MANAGER_UID, RESIDENT_UID],
        unitNumber: 2,
        residentName: "جعلی",
        areaSqm: 80,
        createdAt: created,
        updatedAt: created,
      })
  );

  // Member query matching observeUnits() succeeds
  await assertSucceeds(
    residentDb
      .collection("buildings")
      .doc(BUILDING_ID)
      .collection("units")
      .where("memberUids", "array-contains", RESIDENT_UID)
      .orderBy("unitNumber", "asc")
      .get()
  );

  // Unfiltered units query fails
  await assertFails(
    residentDb.collection("buildings").doc(BUILDING_ID).collection("units").get()
  );

  // Manager creates expense (private vs public) & announcement & resident cache
  await assertSucceeds(
    managerDb
      .collection("buildings")
      .doc(BUILDING_ID)
      .collection("expenses")
      .doc("exp-1")
      .set({
        buildingId: BUILDING_ID,
        ownerId: MANAGER_UID,
        managerUids: [MANAGER_UID],
        memberUids: [MANAGER_UID, RESIDENT_UID],
        title: "تعمیر آسانسور",
        category: "FACILITIES",
        amount: 2500000,
        isPublicToResidents: true,
        createdAt: created,
        updatedAt: created,
      })
  );

  await assertSucceeds(
    managerDb
      .collection("buildings")
      .doc(BUILDING_ID)
      .collection("announcements")
      .doc("ann-1")
      .set({
        buildingId: BUILDING_ID,
        ownerId: MANAGER_UID,
        managerUids: [MANAGER_UID],
        memberUids: [MANAGER_UID, RESIDENT_UID],
        title: "نظافت مشاعات",
        content: "فردا ساعت ۹ صبح",
        createdAt: created,
        updatedAt: created,
      })
  );

  await assertSucceeds(
    managerDb
      .collection("buildings")
      .doc(BUILDING_ID)
      .collection("residents")
      .doc("res-1")
      .set({
        buildingId: BUILDING_ID,
        ownerId: MANAGER_UID,
        managerUids: [MANAGER_UID],
        memberUids: [MANAGER_UID, RESIDENT_UID],
        unitId: "unit-1",
        unitNumber: 1,
        fullName: "علی رضایی",
        createdAt: created,
        updatedAt: created,
      })
  );

  // Stranger denied on subcollections
  await assertFails(
    strangerDb
      .collection("buildings")
      .doc(BUILDING_ID)
      .collection("units")
      .doc("unit-1")
      .get()
  );
  await assertFails(
    strangerDb
      .collection("buildings")
      .doc(BUILDING_ID)
      .collection("announcements")
      .doc("ann-1")
      .get()
  );
});

test("Payments, Tickets, VisitorLogs enforce tiered updates & terminal state locking", async () => {
  await seedBuildingAndMember();
  const managerDb = testEnv.authenticatedContext(MANAGER_UID).firestore();
  const residentDb = testEnv.authenticatedContext(RESIDENT_UID).firestore();
  const created = pastDate(10000);

  // Resident CANNOT submit a pre-approved payment
  await assertFails(
    residentDb
      .collection("buildings")
      .doc(BUILDING_ID)
      .collection("payments")
      .doc("pay-bad")
      .set({
        buildingId: BUILDING_ID,
        ownerId: MANAGER_UID,
        userId: RESIDENT_UID,
        managerUids: [MANAGER_UID],
        memberUids: [MANAGER_UID, RESIDENT_UID],
        unitId: "unit-1",
        unitNumber: 1,
        amount: 850000,
        status: "Approved",
        createdAt: created,
        updatedAt: created,
      })
  );

  // Resident submits Pending payment
  await assertSucceeds(
    residentDb
      .collection("buildings")
      .doc(BUILDING_ID)
      .collection("payments")
      .doc("pay-1")
      .set({
        buildingId: BUILDING_ID,
        ownerId: MANAGER_UID,
        userId: RESIDENT_UID,
        managerUids: [MANAGER_UID],
        memberUids: [MANAGER_UID, RESIDENT_UID],
        unitId: "unit-1",
        unitNumber: 1,
        amount: 850000,
        status: "Pending",
        trackingNumber: "123456",
        createdAt: created,
        updatedAt: created,
      })
  );

  // Resident cannot approve their own payment
  await assertFails(
    residentDb
      .collection("buildings")
      .doc(BUILDING_ID)
      .collection("payments")
      .doc("pay-1")
      .update({
        status: "Approved",
        updatedAt: pastDate(1000),
      })
  );

  // Manager approves payment
  await assertSucceeds(
    managerDb
      .collection("buildings")
      .doc(BUILDING_ID)
      .collection("payments")
      .doc("pay-1")
      .update({
        status: "Approved",
        managerNote: "تایید شد",
        updatedAt: pastDate(1000),
      })
  );

  // Terminal lock: Resident cannot edit payment once Approved
  await assertFails(
    residentDb
      .collection("buildings")
      .doc(BUILDING_ID)
      .collection("payments")
      .doc("pay-1")
      .update({
        note: "ویرایش پس از تایید",
        updatedAt: pastDate(500),
      })
  );

  // Ticket & Visitor log lifecycle
  await assertSucceeds(
    residentDb
      .collection("buildings")
      .doc(BUILDING_ID)
      .collection("tickets")
      .doc("tkt-1")
      .set({
        buildingId: BUILDING_ID,
        ownerId: MANAGER_UID,
        userId: RESIDENT_UID,
        managerUids: [MANAGER_UID],
        memberUids: [MANAGER_UID, RESIDENT_UID],
        title: "خرابی آیفون",
        unitId: "unit-1",
        unitNumber: 1,
        status: "Submitted",
        createdAt: created,
        updatedAt: created,
      })
  );

  await assertSucceeds(
    managerDb
      .collection("buildings")
      .doc(BUILDING_ID)
      .collection("tickets")
      .doc("tkt-1")
      .update({
        status: "Resolved",
        managerResponse: "برطرف شد",
        updatedAt: pastDate(500),
      })
  );

  await assertSucceeds(
    residentDb
      .collection("buildings")
      .doc(BUILDING_ID)
      .collection("visitor_logs")
      .doc("vis-1")
      .set({
        buildingId: BUILDING_ID,
        ownerId: MANAGER_UID,
        userId: RESIDENT_UID,
        managerUids: [MANAGER_UID],
        memberUids: [MANAGER_UID, RESIDENT_UID],
        unitId: "unit-1",
        unitNumber: 1,
        visitorName: "مهمان شماره ۱",
        status: "EXPECTED",
        createdAt: created,
        updatedAt: created,
      })
  );
});

test("Profiles (/managers, /residents) & Records isolate PII and block role escalation", async () => {
  await seedBuildingAndMember();
  const managerDb = testEnv.authenticatedContext(MANAGER_UID).firestore();
  const residentDb = testEnv.authenticatedContext(RESIDENT_UID).firestore();
  const strangerDb = testEnv.authenticatedContext(STRANGER_UID).firestore();
  const created = pastDate(10000);

  // Manager creates own profile
  await assertSucceeds(
    managerDb.collection("managers").doc(MANAGER_UID).set({
      userId: MANAGER_UID,
      name: "مهندس احمدی",
      phone: "09121112233",
      email: "mgr@example.com",
      buildingId: BUILDING_ID,
      role: "MANAGER",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Stranger cannot read manager profile (PII isolation)
  await assertFails(strangerDb.collection("managers").doc(MANAGER_UID).get());

  // Resident cannot escalate role on resident profile
  await assertFails(
    residentDb.collection("residents").doc(RESIDENT_UID).set({
      userId: RESIDENT_UID,
      name: "هکر",
      buildingId: BUILDING_ID,
      role: "MANAGER",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Resident creates own profile linking building manager
  await assertSucceeds(
    residentDb.collection("residents").doc(RESIDENT_UID).set({
      userId: RESIDENT_UID,
      name: "خانم کریمی",
      phone: "09351112233",
      unitId: "unit-1",
      unitNumber: 1,
      buildingId: BUILDING_ID,
      managerUids: [MANAGER_UID],
      role: "RESIDENT",
      qrAccessCode: "RESIDENT_ACCESS|test",
      qrGeneratedAt: Date.now() - 5000,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Manager can query residents of building via managerUids
  await assertSucceeds(
    managerDb
      .collection("residents")
      .where("buildingId", "==", BUILDING_ID)
      .where("managerUids", "array-contains", MANAGER_UID)
      .get()
  );

  // Stranger cannot read resident profile
  await assertFails(strangerDb.collection("residents").doc(RESIDENT_UID).get());

  // Manager & Resident records
  await assertSucceeds(
    managerDb.collection("manager_records").doc("mrec-1").set({
      recordId: "mrec-1",
      buildingId: BUILDING_ID,
      managerUids: [MANAGER_UID],
      type: "EXPENSE",
      title: "سند مالی",
      amount: 100000,
      createdBy: MANAGER_UID,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    residentDb.collection("resident_records").doc("rrec-1").set({
      recordId: "rrec-1",
      userId: RESIDENT_UID,
      unitId: "unit-1",
      buildingId: BUILDING_ID,
      managerUids: [MANAGER_UID],
      type: "TICKET",
      details: "درخواست بررسی",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Queries aligned with repository
  await assertSucceeds(
    managerDb
      .collection("manager_records")
      .where("buildingId", "==", BUILDING_ID)
      .where("managerUids", "array-contains", MANAGER_UID)
      .orderBy("createdAt", "desc")
      .get()
  );
  await assertSucceeds(
    residentDb
      .collection("resident_records")
      .where("unitId", "==", "unit-1")
      .where("userId", "==", RESIDENT_UID)
      .orderBy("createdAt", "desc")
      .get()
  );
  await assertFails(strangerDb.collection("manager_records").get());
  await assertFails(strangerDb.collection("resident_records").get());
});

test("Repair Orders (/repair_orders) enforce creation bounds, quote approval, dispatch & terminal lock", async () => {
  await seedBuildingAndMember();
  const managerDb = testEnv.authenticatedContext(MANAGER_UID).firestore();
  const residentDb = testEnv.authenticatedContext(RESIDENT_UID).firestore();
  const strangerDb = testEnv.authenticatedContext(STRANGER_UID).firestore();
  const created = pastDate(10000);

  // Resident CANNOT create a pre-paid or already dispatched order
  await assertFails(
    residentDb
      .collection("buildings")
      .doc(BUILDING_ID)
      .collection("repair_orders")
      .doc("ord-bad")
      .set({
        buildingId: BUILDING_ID,
        ownerId: MANAGER_UID,
        userId: RESIDENT_UID,
        managerUids: [MANAGER_UID],
        memberUids: [MANAGER_UID, RESIDENT_UID],
        orderCode: "ORD-9999",
        unitId: "unit-1",
        unitNumber: 1,
        title: "سفارش جعلی تسویه‌شده",
        status: "PAID",
        isPaidFromFund: true,
        createdAt: created,
        updatedAt: created,
      })
  );

  // Resident submits valid REQUESTED order (mirrors Kotlin mapRepairOrderToCreateMap)
  await assertSucceeds(
    residentDb
      .collection("buildings")
      .doc(BUILDING_ID)
      .collection("repair_orders")
      .doc("ord-1")
      .set({
        buildingId: BUILDING_ID,
        ownerId: MANAGER_UID,
        userId: RESIDENT_UID,
        managerUids: [MANAGER_UID],
        memberUids: [MANAGER_UID, RESIDENT_UID],
        orderCode: "ORD-2041",
        unitId: "unit-1",
        unitNumber: 1,
        requestedByName: "علی رضایی",
        requestedByRole: "RESIDENT",
        scope: "COMMON_AREA",
        serviceCategory: "ELEVATOR",
        title: "سرویس درب کابین آسانسور",
        description: "درب طبقه ۲ با تاخیر بسته می‌شود",
        preferredTimeSlot: "صبح (۹ تا ۱۳)",
        urgency: "HIGH",
        status: "REQUESTED",
        estimatedCost: 0,
        finalCost: 0,
        residentRating: 0,
        isPaidFromFund: false,
        createdTimestamp: Date.now() - 10000,
        updatedTimestamp: Date.now() - 10000,
        createdAt: created,
        updatedAt: created,
      })
  );

  // Resident CANNOT tamper with estimatedCost or jump status to DISPATCHED
  await assertFails(
    residentDb
      .collection("buildings")
      .doc(BUILDING_ID)
      .collection("repair_orders")
      .doc("ord-1")
      .update({
        status: "DISPATCHED",
        estimatedCost: 500000,
        updatedAt: pastDate(4000),
      })
  );

  // Manager sets quote (QUOTED)
  await assertSucceeds(
    managerDb
      .collection("buildings")
      .doc(BUILDING_ID)
      .collection("repair_orders")
      .doc("ord-1")
      .update({
        status: "QUOTED",
        vendorCompany: "ایمن‌بالابر پارس",
        estimatedCost: 1800000,
        managerNote: "شامل تنظیم ریل و تعویض سنسور",
        updatedAt: pastDate(3000),
      })
  );

  // Resident approves quote -> APPROVED
  await assertSucceeds(
    residentDb
      .collection("buildings")
      .doc(BUILDING_ID)
      .collection("repair_orders")
      .doc("ord-1")
      .update({
        status: "APPROVED",
        updatedAt: pastDate(2500),
      })
  );

  // Manager dispatches technician, completes, and settles from fund (PAID)
  await assertSucceeds(
    managerDb
      .collection("buildings")
      .doc(BUILDING_ID)
      .collection("repair_orders")
      .doc("ord-1")
      .update({
        status: "DISPATCHED",
        technicianName: "مهندس مرادی",
        technicianPhone: "09120001122",
        scheduledDate: "فردا ساعت ۱۰",
        updatedAt: pastDate(2000),
      })
  );

  await assertSucceeds(
    managerDb
      .collection("buildings")
      .doc(BUILDING_ID)
      .collection("repair_orders")
      .doc("ord-1")
      .update({
        status: "PAID",
        finalCost: 1850000,
        partsSummary: "سنسور چشمی درب",
        expenseId: "exp-ord-1",
        isPaidFromFund: true,
        completedTimestamp: Date.now() - 1000,
        updatedAt: pastDate(1000),
      })
  );

  // Resident can submit 5-star feedback after completion/settlement
  await assertSucceeds(
    residentDb
      .collection("buildings")
      .doc(BUILDING_ID)
      .collection("repair_orders")
      .doc("ord-1")
      .update({
        residentRating: 5,
        residentFeedback: "بسیار منظم و سریع",
        updatedAt: pastDate(500),
      })
  );

  // Resident CANNOT alter finalCost or cancel once PAID
  await assertFails(
    residentDb
      .collection("buildings")
      .doc(BUILDING_ID)
      .collection("repair_orders")
      .doc("ord-1")
      .update({
        status: "CANCELLED",
        updatedAt: pastDate(200),
      })
  );

  // Filtered member query succeeds; unfiltered & stranger access fail
  await assertSucceeds(
    residentDb
      .collection("buildings")
      .doc(BUILDING_ID)
      .collection("repair_orders")
      .where("memberUids", "array-contains", RESIDENT_UID)
      .get()
  );
  await assertFails(
    residentDb.collection("buildings").doc(BUILDING_ID).collection("repair_orders").get()
  );
  await assertFails(
    strangerDb
      .collection("buildings")
      .doc(BUILDING_ID)
      .collection("repair_orders")
      .doc("ord-1")
      .get()
  );
});

test("Technicians (/technicians) enforce specialty registration, shift updates, and verification isolation", async () => {
  await seedBuildingAndMember();
  const managerDb = testEnv.authenticatedContext(MANAGER_UID).firestore();
  const techMemberDb = testEnv.authenticatedContext(RESIDENT_UID).firestore();
  const strangerDb = testEnv.authenticatedContext(STRANGER_UID).firestore();
  const created = pastDate(10000);

  // Reject technician registration without specialties list
  await assertFails(
    techMemberDb
      .collection("buildings")
      .doc(BUILDING_ID)
      .collection("technicians")
      .doc("tech-bad")
      .set({
        buildingId: BUILDING_ID,
        ownerId: MANAGER_UID,
        userId: RESIDENT_UID,
        managerUids: [MANAGER_UID],
        memberUids: [MANAGER_UID, RESIDENT_UID],
        fullName: "تعمیرکار بدون تخصص",
        phoneNumber: "09120001122",
        specialties: [],
        createdAt: created,
        updatedAt: created,
      })
  );

  // Valid technician self-registration under parent building member scope
  await assertSucceeds(
    techMemberDb
      .collection("buildings")
      .doc(BUILDING_ID)
      .collection("technicians")
      .doc("tech-101")
      .set({
        buildingId: BUILDING_ID,
        ownerId: MANAGER_UID,
        userId: RESIDENT_UID,
        managerUids: [MANAGER_UID],
        memberUids: [MANAGER_UID, RESIDENT_UID],
        fullName: "مهندس سروش محمدی",
        phoneNumber: "09123334455",
        companyName: "آسانسور پارس",
        specialties: ["ELEVATOR", "ELECTRICAL"],
        isOnline: true,
        isVerified: false,
        ratingAverage: 5,
        completedJobsCount: 0,
        createdTimestamp: Date.now() - 10000,
        updatedTimestamp: Date.now() - 10000,
        createdAt: created,
        updatedAt: created,
      })
  );

  // Technician CANNOT self-verify or tamper with completedJobsCount
  await assertFails(
    techMemberDb
      .collection("buildings")
      .doc(BUILDING_ID)
      .collection("technicians")
      .doc("tech-101")
      .update({
        isVerified: true,
        updatedAt: pastDate(4000),
      })
  );

  // Technician CAN toggle online status, update specialties, and publish live zone/GPS location
  await assertSucceeds(
    techMemberDb
      .collection("buildings")
      .doc(BUILDING_ID)
      .collection("technicians")
      .doc("tech-101")
      .update({
        isOnline: false,
        specialties: ["ELEVATOR"],
        latitude: 35.7448,
        longitude: 51.3753,
        currentZone: "موتورخانه مرکزی",
        locationUpdatedAt: Date.now() - 1000,
        updatedAt: pastDate(3000),
      })
  );

  // Out-of-range GPS latitude must be rejected
  await assertFails(
    techMemberDb
      .collection("buildings")
      .doc(BUILDING_ID)
      .collection("technicians")
      .doc("tech-101")
      .update({
        latitude: 120.0,
        updatedAt: pastDate(2500),
      })
  );

  // Manager CAN verify technician
  await assertSucceeds(
    managerDb
      .collection("buildings")
      .doc(BUILDING_ID)
      .collection("technicians")
      .doc("tech-101")
      .update({
        isVerified: true,
        updatedAt: pastDate(2000),
      })
  );

  // Filtered member query succeeds; stranger read fails
  await assertSucceeds(
    managerDb
      .collection("buildings")
      .doc(BUILDING_ID)
      .collection("technicians")
      .where("memberUids", "array-contains", MANAGER_UID)
      .get()
  );
  await assertFails(
    strangerDb
      .collection("buildings")
      .doc(BUILDING_ID)
      .collection("technicians")
      .doc("tech-101")
      .get()
  );
});

test("Building GPS coordinates and QR invite fields enforce bounds and manager-only updates", async () => {
  await seedBuildingAndMember();
  const managerDb = testEnv.authenticatedContext(MANAGER_UID).firestore();
  const residentDb = testEnv.authenticatedContext(RESIDENT_UID).firestore();

  // Manager can update valid GPS coordinates and QR metadata
  await assertSucceeds(
    managerDb
      .collection("buildings")
      .doc(BUILDING_ID)
      .update({
        latitude: 35.7575,
        longitude: 51.438,
        activeQrPayload: "BUILDING_INVITE|bld-nilufar-001|برج نیلوفر|PM-NILU-1234|1000|2000|abc",
        qrGeneratedAt: 1000,
        qrExpiresAt: 2000,
        qrRelayToken: "PM-NILU-1234",
        updatedAt: pastDate(1000),
      })
  );

  // Out-of-bounds latitude/longitude must be rejected
  await assertFails(
    managerDb
      .collection("buildings")
      .doc(BUILDING_ID)
      .update({
        latitude: 95.5,
        updatedAt: pastDate(900),
      })
  );

  // Resident cannot mutate building GPS or QR payload
  await assertFails(
    residentDb
      .collection("buildings")
      .doc(BUILDING_ID)
      .update({
        activeQrPayload: "HIJACKED",
        updatedAt: pastDate(800),
      })
  );
});

test("Managers, ChargeRules, FinancialPeriods & TechnicianNotifications subcollections enforce RBAC", async () => {
  await seedBuildingAndMember();
  const managerDb = testEnv.authenticatedContext(MANAGER_UID).firestore();
  const residentDb = testEnv.authenticatedContext(RESIDENT_UID).firestore();
  const strangerDb = testEnv.authenticatedContext(STRANGER_UID).firestore();
  const created = pastDate(10000);

  // 1. Managers subcollection
  await assertSucceeds(
    managerDb
      .collection("buildings")
      .doc(BUILDING_ID)
      .collection("managers")
      .doc("mgr-1")
      .set({
        buildingId: BUILDING_ID,
        ownerId: MANAGER_UID,
        userId: MANAGER_UID,
        managerUids: [MANAGER_UID],
        memberUids: [MANAGER_UID, RESIDENT_UID],
        fullName: "مهندس احمدی",
        phoneNumber: "09121112233",
        email: "mgr@example.com",
        roleTitle: "مدیر ساختمان",
        isPrimaryManager: true,
        isActive: true,
        createdTimestamp: Date.now() - 10000,
        updatedTimestamp: Date.now() - 10000,
        createdAt: created,
        updatedAt: created,
      })
  );
  await assertFails(
    residentDb
      .collection("buildings")
      .doc(BUILDING_ID)
      .collection("managers")
      .doc("mgr-fake")
      .set({
        buildingId: BUILDING_ID,
        ownerId: MANAGER_UID,
        userId: RESIDENT_UID,
        managerUids: [MANAGER_UID],
        memberUids: [MANAGER_UID, RESIDENT_UID],
        fullName: "مدیر جعلی",
        createdAt: created,
        updatedAt: created,
      })
  );

  // 2. Charge Rules subcollection
  await assertSucceeds(
    managerDb
      .collection("buildings")
      .doc(BUILDING_ID)
      .collection("charge_rules")
      .doc("rule-1")
      .set({
        buildingId: BUILDING_ID,
        ownerId: MANAGER_UID,
        managerUids: [MANAGER_UID],
        memberUids: [MANAGER_UID, RESIDENT_UID],
        calculationFormula: "BY_AREA",
        baseAmount: 200000,
        ratePerSqm: 7500,
        ratePerPerson: 100000,
        billingCycle: "ماهانه",
        updatedTimestamp: Date.now() - 10000,
        createdAt: created,
        updatedAt: created,
      })
  );
  await assertFails(
    residentDb
      .collection("buildings")
      .doc(BUILDING_ID)
      .collection("charge_rules")
      .doc("rule-1")
      .update({
        baseAmount: 0,
        updatedAt: pastDate(1000),
      })
  );

  // 3. Financial Periods subcollection
  await assertSucceeds(
    managerDb
      .collection("buildings")
      .doc(BUILDING_ID)
      .collection("financial_periods")
      .doc("fp-1")
      .set({
        buildingId: BUILDING_ID,
        ownerId: MANAGER_UID,
        managerUids: [MANAGER_UID],
        memberUids: [MANAGER_UID, RESIDENT_UID],
        periodName: "فروردین ۱۴۰۵",
        startDate: "۱۴۰۵/۰۱/۰۱",
        endDate: "۱۴۰۵/۰۱/۳۱",
        status: "Open",
        totalIncome: 5000000,
        totalExpense: 1200000,
        updatedTimestamp: Date.now() - 10000,
        createdAt: created,
        updatedAt: created,
      })
  );

  // 4. Technician Notifications subcollection
  await assertSucceeds(
    managerDb
      .collection("buildings")
      .doc(BUILDING_ID)
      .collection("technician_notifications")
      .doc("tn-1")
      .set({
        buildingId: BUILDING_ID,
        ownerId: MANAGER_UID,
        userId: MANAGER_UID,
        managerUids: [MANAGER_UID],
        memberUids: [MANAGER_UID, RESIDENT_UID],
        technicianId: "tech-101",
        orderId: "ord-1",
        orderCode: "ORD-101",
        orderTitle: "سرویس آسانسور",
        serviceCategory: "ELEVATOR",
        urgency: "HIGH",
        scope: "COMMON_AREA",
        unitNumber: 1,
        estimatedCost: 1500000,
        preferredTimeSlot: "صبح (۹ تا ۱۳)",
        status: "PENDING",
        isRead: false,
        createdTimestamp: Date.now() - 10000,
        createdAt: created,
        updatedAt: created,
      })
  );

  // Member can update offer status/read receipt; stranger cannot read
  await assertSucceeds(
    residentDb
      .collection("buildings")
      .doc(BUILDING_ID)
      .collection("technician_notifications")
      .doc("tn-1")
      .update({
        status: "ACCEPTED",
        isRead: true,
        respondedTimestamp: Date.now() - 500,
        updatedAt: pastDate(500),
      })
  );
  await assertFails(
    strangerDb
      .collection("buildings")
      .doc(BUILDING_ID)
      .collection("managers")
      .doc("mgr-1")
      .get()
  );
  await assertFails(
    strangerDb
      .collection("buildings")
      .doc(BUILDING_ID)
      .collection("charge_rules")
      .doc("rule-1")
      .get()
  );
  await assertFails(
    strangerDb
      .collection("buildings")
      .doc(BUILDING_ID)
      .collection("financial_periods")
      .doc("fp-1")
      .get()
  );
  await assertFails(
    strangerDb
      .collection("buildings")
      .doc(BUILDING_ID)
      .collection("technician_notifications")
      .doc("tn-1")
      .get()
  );
});

test("Collective ticket endorsement & Scheduled Services (/scheduled_services) enforce RBAC and bounds", async () => {
  await seedBuildingAndMember();
  const managerDb = testEnv.authenticatedContext(MANAGER_UID).firestore();
  const residentDb = testEnv.authenticatedContext(RESIDENT_UID).firestore();
  const strangerDb = testEnv.authenticatedContext(STRANGER_UID).firestore();
  const created = pastDate(10000);

  // Manager creates an open common-area ticket (unit 1)
  await assertSucceeds(
    managerDb
      .collection("buildings")
      .doc(BUILDING_ID)
      .collection("tickets")
      .doc("tkt-common")
      .set({
        buildingId: BUILDING_ID,
        ownerId: MANAGER_UID,
        userId: MANAGER_UID,
        managerUids: [MANAGER_UID],
        memberUids: [MANAGER_UID, RESIDENT_UID],
        title: "نشتی آب موتورخانه",
        category: "FACILITIES",
        unitId: "unit-1",
        unitNumber: 1,
        priority: "High",
        status: "Submitted",
        supporterUnitsCsv: "1",
        supporterCount: 1,
        createdTimestamp: Date.now() - 10000,
        createdAt: created,
        updatedAt: created,
      })
  );

  // Building resident can endorse an open ticket (+1 unit)
  await assertSucceeds(
    residentDb
      .collection("buildings")
      .doc(BUILDING_ID)
      .collection("tickets")
      .doc("tkt-common")
      .update({
        supporterUnitsCsv: "1,2",
        supporterCount: 2,
        updatedAt: pastDate(4000),
      })
  );

  // Resident CANNOT tamper with status while endorsing
  await assertFails(
    residentDb
      .collection("buildings")
      .doc(BUILDING_ID)
      .collection("tickets")
      .doc("tkt-common")
      .update({
        supporterUnitsCsv: "1,2,3",
        supporterCount: 3,
        status: "Resolved",
        updatedAt: pastDate(3500),
      })
  );

  // Manager resolves ticket; after Resolved, member endorsement is blocked
  await assertSucceeds(
    managerDb
      .collection("buildings")
      .doc(BUILDING_ID)
      .collection("tickets")
      .doc("tkt-common")
      .update({
        status: "Resolved",
        updatedAt: pastDate(3000),
      })
  );

  await assertFails(
    residentDb
      .collection("buildings")
      .doc(BUILDING_ID)
      .collection("tickets")
      .doc("tkt-common")
      .update({
        supporterUnitsCsv: "1,2,4",
        supporterCount: 3,
        updatedAt: pastDate(2000),
      })
  );

  // Scheduled services: Manager creates preventive maintenance schedule
  await assertSucceeds(
    managerDb
      .collection("buildings")
      .doc(BUILDING_ID)
      .collection("scheduled_services")
      .doc("svc-elev-1")
      .set({
        buildingId: BUILDING_ID,
        ownerId: MANAGER_UID,
        managerUids: [MANAGER_UID],
        memberUids: [MANAGER_UID, RESIDENT_UID],
        title: "سرویس دوره‌ای ماهانه آسانسور",
        serviceCategory: "ELEVATOR",
        intervalDays: 30,
        lastCompletedTimestamp: 0,
        nextDueTimestamp: Date.now() + 86400000,
        vendorName: "ایمن‌بالابر",
        vendorPhone: "09121112233",
        estimatedBudget: 1500000,
        notes: "بازبینی ترمز اضطراری و روغن‌کاری ریل",
        lastCompletedOrderCode: "",
        isActive: true,
        updatedTimestamp: Date.now() - 5000,
        createdAt: created,
        updatedAt: created,
      })
  );

  // Resident CAN read and query building scheduled services
  await assertSucceeds(
    residentDb
      .collection("buildings")
      .doc(BUILDING_ID)
      .collection("scheduled_services")
      .where("memberUids", "array-contains", RESIDENT_UID)
      .get()
  );

  // Resident CANNOT create or modify a scheduled service
  await assertFails(
    residentDb
      .collection("buildings")
      .doc(BUILDING_ID)
      .collection("scheduled_services")
      .doc("svc-bad")
      .set({
        buildingId: BUILDING_ID,
        ownerId: MANAGER_UID,
        managerUids: [MANAGER_UID],
        memberUids: [MANAGER_UID, RESIDENT_UID],
        title: "سرویس غیرمجاز",
        serviceCategory: "GENERAL",
        intervalDays: 30,
        nextDueTimestamp: Date.now(),
        createdAt: created,
        updatedAt: created,
      })
  );

  await assertFails(
    residentDb
      .collection("buildings")
      .doc(BUILDING_ID)
      .collection("scheduled_services")
      .doc("svc-elev-1")
      .update({
        estimatedBudget: 99999999,
        updatedAt: pastDate(1000),
      })
  );

  // Stranger CANNOT read scheduled services
  await assertFails(
    strangerDb
      .collection("buildings")
      .doc(BUILDING_ID)
      .collection("scheduled_services")
      .doc("svc-elev-1")
      .get()
  );
});

test("Service Offers (/service_offers) and Live Technician GPS enforce RBAC, claim bounds & visibility", async () => {
  const TECH_UID = "tech-user-77";
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    const created = new Date(Date.now() - 60000);
    await db.collection("buildings").doc(BUILDING_ID).set({
      ownerId: MANAGER_UID,
      managerUids: [MANAGER_UID],
      memberUids: [MANAGER_UID, RESIDENT_UID, TECH_UID],
      name: "برج یاس",
      totalUnits: 12,
      createdAt: created,
      updatedAt: created,
    });
  });

  const managerDb = testEnv.authenticatedContext(MANAGER_UID).firestore();
  const residentDb = testEnv.authenticatedContext(RESIDENT_UID).firestore();
  const techDb = testEnv.authenticatedContext(TECH_UID).firestore();
  const strangerDb = testEnv.authenticatedContext(STRANGER_UID).firestore();
  const created = pastDate(10000);

  // Technician cannot self-promote isFeaturedByManager on creation
  await assertFails(
    techDb
      .collection("buildings")
      .doc(BUILDING_ID)
      .collection("service_offers")
      .doc("offer-bad")
      .set({
        buildingId: BUILDING_ID,
        ownerId: MANAGER_UID,
        userId: TECH_UID,
        managerUids: [MANAGER_UID],
        memberUids: [MANAGER_UID, RESIDENT_UID, TECH_UID],
        technicianId: "tech-77",
        title: "تخفیف جعلی ویژه",
        discountedPrice: 400000,
        discountPercent: 20,
        maxRedemptions: 5,
        isFeaturedByManager: true,
        createdAt: created,
        updatedAt: created,
      })
  );

  // Technician publishes valid discounted bulletin offer
  await assertSucceeds(
    techDb
      .collection("buildings")
      .doc(BUILDING_ID)
      .collection("service_offers")
      .doc("offer-1")
      .set({
        buildingId: BUILDING_ID,
        ownerId: MANAGER_UID,
        userId: TECH_UID,
        managerUids: [MANAGER_UID],
        memberUids: [MANAGER_UID, RESIDENT_UID, TECH_UID],
        technicianId: "tech-77",
        technicianName: "مهندس شریفی",
        technicianPhone: "09123334455",
        companyName: "تأسیسات شریفی",
        title: "سرویس کامل کولر گازی و پکیج",
        description: "شست‌وشوی کندانسور و چک گاز",
        serviceCategory: "HVAC",
        originalPrice: 1200000,
        discountedPrice: 900000,
        discountPercent: 25,
        promoCode: "YAS25",
        termsNote: "تا پایان ماه",
        maxRedemptions: 5,
        redemptionsCount: 0,
        claimedUnitsCsv: "",
        expiresAt: Date.now() + 86400000,
        isActive: true,
        isFeaturedByManager: false,
        createdTimestamp: Date.now() - 10000,
        updatedTimestamp: Date.now() - 10000,
        createdAt: created,
        updatedAt: created,
      })
  );

  // Technician edits own offer price
  await assertSucceeds(
    techDb
      .collection("buildings")
      .doc(BUILDING_ID)
      .collection("service_offers")
      .doc("offer-1")
      .update({
        discountedPrice: 840000,
        discountPercent: 30,
        updatedAt: pastDate(5000),
      })
  );

  // Manager features (pins) offer
  await assertSucceeds(
    managerDb
      .collection("buildings")
      .doc(BUILDING_ID)
      .collection("service_offers")
      .doc("offer-1")
      .update({
        isFeaturedByManager: true,
        updatedAt: pastDate(4500),
      })
  );

  // Resident claims 1 offer slot & creates direct QUOTED repair order
  await assertSucceeds(
    residentDb
      .collection("buildings")
      .doc(BUILDING_ID)
      .collection("service_offers")
      .doc("offer-1")
      .update({
        redemptionsCount: 1,
        claimedUnitsCsv: "4",
        updatedAt: pastDate(4000),
      })
  );

  await assertSucceeds(
    residentDb
      .collection("buildings")
      .doc(BUILDING_ID)
      .collection("repair_orders")
      .doc("ord-offer-1")
      .set({
        buildingId: BUILDING_ID,
        ownerId: MANAGER_UID,
        userId: RESIDENT_UID,
        managerUids: [MANAGER_UID],
        memberUids: [MANAGER_UID, RESIDENT_UID, TECH_UID],
        orderCode: "OFF-1024",
        unitId: "unit-4",
        unitNumber: 4,
        serviceCategory: "HVAC",
        title: "سرویس کامل کولر گازی (۳۰٪ تخفیف)",
        status: "QUOTED",
        estimatedCost: 840000,
        isPaidFromFund: false,
        createdAt: created,
        updatedAt: created,
      })
  );

  // Resident CANNOT tamper with price or double-increment redemptionsCount (+2)
  await assertFails(
    residentDb
      .collection("buildings")
      .doc(BUILDING_ID)
      .collection("service_offers")
      .doc("offer-1")
      .update({
        discountedPrice: 1000,
        updatedAt: pastDate(3500),
      })
  );
  await assertFails(
    residentDb
      .collection("buildings")
      .doc(BUILDING_ID)
      .collection("service_offers")
      .doc("offer-1")
      .update({
        redemptionsCount: 3,
        claimedUnitsCsv: "4,5,6",
        updatedAt: pastDate(3000),
      })
  );

  // Technician broadcasts live GPS coordinates; resident can query live technicians
  await assertSucceeds(
    techDb
      .collection("buildings")
      .doc(BUILDING_ID)
      .collection("technicians")
      .doc("tech-77")
      .set({
        buildingId: BUILDING_ID,
        ownerId: MANAGER_UID,
        userId: TECH_UID,
        managerUids: [MANAGER_UID],
        memberUids: [MANAGER_UID, RESIDENT_UID, TECH_UID],
        fullName: "مهندس شریفی",
        phoneNumber: "09123334455",
        specialties: ["HVAC"],
        isOnline: true,
        isVerified: false,
        latitude: 35.758,
        longitude: 51.439,
        currentZone: "۱۸۰ متری ساختمان",
        locationUpdatedAt: Date.now() - 5000,
        createdAt: created,
        updatedAt: created,
      })
  );

  await assertSucceeds(
    techDb
      .collection("buildings")
      .doc(BUILDING_ID)
      .collection("technicians")
      .doc("tech-77")
      .update({
        latitude: 35.7582,
        longitude: 51.4388,
        currentZone: "۱۲۰ متری ساختمان",
        locationUpdatedAt: Date.now() - 1000,
        updatedAt: pastDate(1000),
      })
  );

  // Technician cannot self-verify
  await assertFails(
    techDb
      .collection("buildings")
      .doc(BUILDING_ID)
      .collection("technicians")
      .doc("tech-77")
      .update({
        isVerified: true,
        updatedAt: pastDate(500),
      })
  );

  await assertSucceeds(
    residentDb
      .collection("buildings")
      .doc(BUILDING_ID)
      .collection("technicians")
      .where("memberUids", "array-contains", RESIDENT_UID)
      .get()
  );

  // Stranger cannot access offers
  await assertFails(
    strangerDb
      .collection("buildings")
      .doc(BUILDING_ID)
      .collection("service_offers")
      .doc("offer-1")
      .get()
  );
});

test("Cross-device onboarding: signed invite lookup, join_requests token enforcement, and manager approval", async () => {
  const managerDb = testEnv.authenticatedContext(MANAGER_UID).firestore();
  const strangerDb = testEnv.authenticatedContext(STRANGER_UID).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const created = pastDate(10000);
  const expiresFuture = Date.now() + 3600 * 1000;
  const inviteCode = "PARMIS-1234-ABCDEF";
  const relayToken = "relay_tok_abcdef123456";

  // Seed building with active qrRelayToken and non-expired qrExpiresAt
  await assertSucceeds(
    managerDb
      .collection("buildings")
      .doc(BUILDING_ID)
      .set({
        ownerId: MANAGER_UID,
        managerUids: [MANAGER_UID],
        memberUids: [MANAGER_UID],
        name: "برج نیلوفر",
        address: "تهران، ولنجک",
        totalUnits: 12,
        qrRelayToken: relayToken,
        qrExpiresAt: expiresFuture,
        qrGeneratedAt: Date.now() - 5000,
        activeQrPayload: "parmis://join?b=bld-nilufar-001",
        createdAt: created,
        updatedAt: created,
      })
  );

  // Manager publishes signed invite lookup doc
  await assertSucceeds(
    managerDb
      .collection("building_invites")
      .doc(inviteCode)
      .set({
        inviteCode,
        buildingId: BUILDING_ID,
        ownerId: MANAGER_UID,
        buildingName: "برج نیلوفر",
        address: "تهران، ولنجک",
        inviteToken: relayToken,
        qrPayload: "parmis://join?b=bld-nilufar-001",
        expiresAt: expiresFuture,
        createdAt: created,
        updatedAt: created,
      })
  );

  // Non-manager CANNOT create or hijack invite codes
  await assertFails(
    strangerDb
      .collection("building_invites")
      .doc("PARMIS-9999-FAKE01")
      .set({
        inviteCode: "PARMIS-9999-FAKE01",
        buildingId: BUILDING_ID,
        ownerId: STRANGER_UID,
        buildingName: "Fake",
        inviteToken: relayToken,
        expiresAt: expiresFuture,
        createdAt: created,
        updatedAt: created,
      })
  );

  // Unauthenticated cannot read invite; signed-in stranger can exact-get invite by code, CANNOT list collection
  await assertFails(unauthDb.collection("building_invites").doc(inviteCode).get());
  await assertSucceeds(strangerDb.collection("building_invites").doc(inviteCode).get());
  await assertFails(strangerDb.collection("building_invites").get());

  // Stranger CANNOT submit join request with wrong inviteToken or already-APPROVED status
  await assertFails(
    strangerDb
      .collection("buildings")
      .doc(BUILDING_ID)
      .collection("join_requests")
      .doc(STRANGER_UID)
      .set({
        buildingId: BUILDING_ID,
        userId: STRANGER_UID,
        inviteToken: "wrong_token_000000",
        residentName: "سارا محمدی",
        unitNumber: 5,
        requestedRole: "RESIDENT",
        status: "PENDING",
        createdAt: created,
        updatedAt: created,
      })
  );
  await assertFails(
    strangerDb
      .collection("buildings")
      .doc(BUILDING_ID)
      .collection("join_requests")
      .doc(STRANGER_UID)
      .set({
        buildingId: BUILDING_ID,
        userId: STRANGER_UID,
        inviteToken: relayToken,
        residentName: "سارا محمدی",
        unitNumber: 5,
        requestedRole: "RESIDENT",
        status: "APPROVED",
        createdAt: created,
        updatedAt: created,
      })
  );

  // Stranger CAN submit valid PENDING join request with matching relayToken
  await assertSucceeds(
    strangerDb
      .collection("buildings")
      .doc(BUILDING_ID)
      .collection("join_requests")
      .doc(STRANGER_UID)
      .set({
        buildingId: BUILDING_ID,
        userId: STRANGER_UID,
        inviteToken: relayToken,
        residentName: "سارا محمدی",
        residentPhone: "09120005566",
        unitNumber: 5,
        requestedRole: "RESIDENT",
        status: "PENDING",
        createdAt: created,
        updatedAt: created,
      })
  );

  // Stranger CANNOT self-approve join request
  await assertFails(
    strangerDb
      .collection("buildings")
      .doc(BUILDING_ID)
      .collection("join_requests")
      .doc(STRANGER_UID)
      .update({
        status: "APPROVED",
        updatedAt: pastDate(1000),
      })
  );

  // Manager CAN read join_requests, approve it, and add STRANGER_UID to building.memberUids
  await assertSucceeds(
    managerDb.collection("buildings").doc(BUILDING_ID).collection("join_requests").get()
  );
  await assertSucceeds(
    managerDb
      .collection("buildings")
      .doc(BUILDING_ID)
      .collection("join_requests")
      .doc(STRANGER_UID)
      .update({
        status: "APPROVED",
        unitId: "unit-5",
        updatedAt: pastDate(1000),
      })
  );
  await assertSucceeds(
    managerDb
      .collection("buildings")
      .doc(BUILDING_ID)
      .update({
        memberUids: [MANAGER_UID, STRANGER_UID],
        updatedAt: pastDate(1000),
      })
  );

  // Stranger (now member) CAN discover building via memberUids query & read own join request status
  await assertSucceeds(
    strangerDb
      .collection("buildings")
      .where("memberUids", "array-contains", STRANGER_UID)
      .get()
  );
  await assertSucceeds(
    strangerDb
      .collection("buildings")
      .doc(BUILDING_ID)
      .collection("join_requests")
      .doc(STRANGER_UID)
      .get()
  );
});






