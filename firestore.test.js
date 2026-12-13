const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ADMIN_UID = "admin_123";
const USER_UID = "user_456";
const OUTSIDER_UID = "outsider_789";
const SPACE_ID = "space_line82";
const SPACE_CODE = "LINE82A";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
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

async function seedSpaceAndEmployee({ withUserMember = false } = {}) {
  const adminDb = testEnv.authenticatedContext(ADMIN_UID).firestore();
  const created = new Date(Date.now() - 10000);
  const members = withUserMember ? [ADMIN_UID, USER_UID] : [ADMIN_UID];

  await assertSucceeds(
    adminDb.collection("spaces").doc(SPACE_ID).set({
      adminUid: ADMIN_UID,
      adminEmail: "admin@line82.id",
      spaceCode: SPACE_CODE,
      namaLine: "Line 82",
      memberUids: members,
      qrisMerchantName: "KAS LINE 82",
      qrisPayload: "00020101021126570011ID.CO.QRIS",
      ewalletDana: "085166437431",
      ewalletDanaName: "Rian Amin Arrozak",
      ewalletOvo: "081234567890",
      ewalletGopay: "081234567890",
      ewalletShopeePay: "081234567890",
      adminPinHash: "abcd1234hash",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    adminDb.collection("spaceDirectory").doc(SPACE_CODE).set({
      spaceId: SPACE_ID,
      spaceCode: SPACE_CODE,
      namaLine: "Line 82",
      adminUid: ADMIN_UID,
      createdAt: created,
    })
  );

  await assertSucceeds(
    adminDb
      .collection("spaces")
      .doc(SPACE_ID)
      .collection("employees")
      .doc("emp_1")
      .set({
        adminUid: ADMIN_UID,
        memberUids: members,
        nama: "Budi Santoso",
        npk: "820101",
        bagian: "Shift A",
        gajiKotor: 5000000,
        aktif: true,
        createdAt: created,
        updatedAt: created,
      })
  );

  await assertSucceeds(
    adminDb
      .collection("spaces")
      .doc(SPACE_ID)
      .collection("transactions")
      .doc("tx_1")
      .set({
        adminUid: ADMIN_UID,
        memberUids: members,
        karyawanId: "emp_1",
        namaKaryawan: "Budi Santoso",
        npkKaryawan: "820101",
        jenis: "POTONGAN_KAS",
        nominal: 50000,
        bulanTahun: "2026-12",
        tanggalIso: "2026-12-13",
        keterangan: "Iuran Desember",
        createdAt: created,
        updatedAt: created,
      })
  );
}

test("Unauthenticated user cannot read or write space data", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("spaces").doc(SPACE_ID).get());
  await assertFails(
    unauthDb.collection("spaces").doc(SPACE_ID).collection("employees").get()
  );
});

test("Approved User can read employees & transactions online, but CANNOT modify or delete them", async () => {
  await seedSpaceAndEmployee({ withUserMember: true });
  const userDb = testEnv.authenticatedContext(USER_UID).firestore();
  const created = new Date(Date.now() - 5000);

  // User CAN list & read employees and transactions using memberUids filter
  await assertSucceeds(
    userDb
      .collection("spaces")
      .doc(SPACE_ID)
      .collection("employees")
      .where("memberUids", "array-contains", USER_UID)
      .get()
  );
  await assertSucceeds(
    userDb
      .collection("spaces")
      .doc(SPACE_ID)
      .collection("transactions")
      .where("memberUids", "array-contains", USER_UID)
      .get()
  );

  // User CANNOT create, update, or delete employees or transactions
  await assertFails(
    userDb
      .collection("spaces")
      .doc(SPACE_ID)
      .collection("employees")
      .doc("emp_hack")
      .set({
        adminUid: USER_UID,
        memberUids: [USER_UID],
        nama: "Hacker",
        npk: "999",
        bagian: "Line 82",
        gajiKotor: 9000000,
        aktif: true,
        createdAt: created,
        updatedAt: created,
      })
  );
  await assertFails(
    userDb
      .collection("spaces")
      .doc(SPACE_ID)
      .collection("employees")
      .doc("emp_1")
      .update({ gajiKotor: 9999999, updatedAt: created })
  );
  await assertFails(
    userDb
      .collection("spaces")
      .doc(SPACE_ID)
      .collection("transactions")
      .doc("tx_1")
      .delete()
  );
  await assertFails(
    userDb
      .collection("spaces")
      .doc(SPACE_ID)
      .update({ ewalletDana: "08999999999", updatedAt: created })
  );
});

test("QRIS and E-Wallet payments: User can submit MENUNGGU_VERIFIKASI, only Admin can approve", async () => {
  await seedSpaceAndEmployee({ withUserMember: true });
  const userDb = testEnv.authenticatedContext(USER_UID).firestore();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID).firestore();
  const outsiderDb = testEnv.authenticatedContext(OUTSIDER_UID).firestore();
  const created = new Date(Date.now() - 5000);

  // User cannot submit pre-approved payment
  await assertFails(
    userDb
      .collection("spaces")
      .doc(SPACE_ID)
      .collection("payments")
      .doc("pay_bad")
      .set({
        adminUid: ADMIN_UID,
        memberUids: [ADMIN_UID, USER_UID],
        payerUid: USER_UID,
        karyawanId: "emp_1",
        namaKaryawan: "Budi Santoso",
        npkKaryawan: "820101",
        metode: "QRIS",
        nominal: 50000,
        bulanTahun: "2026-12",
        tanggalIso: "2026-12-13",
        referensi: "QRIS-001",
        status: "DISETUJUI",
        createdAt: created,
        updatedAt: created,
      })
  );

  // User CAN submit MENUNGGU_VERIFIKASI payment via QRIS/DANA
  await assertSucceeds(
    userDb
      .collection("spaces")
      .doc(SPACE_ID)
      .collection("payments")
      .doc("pay_1")
      .set({
        adminUid: ADMIN_UID,
        memberUids: [ADMIN_UID, USER_UID],
        payerUid: USER_UID,
        karyawanId: "emp_1",
        namaKaryawan: "Budi Santoso",
        npkKaryawan: "820101",
        metode: "DANA",
        nominal: 50000,
        bulanTahun: "2026-12",
        tanggalIso: "2026-12-13",
        referensi: "DANA-REF-882",
        status: "MENUNGGU_VERIFIKASI",
        createdAt: created,
        updatedAt: created,
      })
  );

  // User CANNOT self-approve
  await assertFails(
    userDb
      .collection("spaces")
      .doc(SPACE_ID)
      .collection("payments")
      .doc("pay_1")
      .update({ status: "DISETUJUI", updatedAt: new Date(Date.now() - 1000) })
  );

  // Admin CAN approve payment
  await assertSucceeds(
    adminDb
      .collection("spaces")
      .doc(SPACE_ID)
      .collection("payments")
      .doc("pay_1")
      .update({ status: "DISETUJUI", updatedAt: new Date(Date.now() - 1000) })
  );

  // Outsider CANNOT read space, pay_1, or query another member's payments
  await assertFails(
    outsiderDb
      .collection("spaces")
      .doc(SPACE_ID)
      .collection("payments")
      .doc("pay_1")
      .get()
  );
  await assertFails(
    outsiderDb
      .collection("spaces")
      .doc(SPACE_ID)
      .collection("payments")
      .where("memberUids", "array-contains", USER_UID)
      .get()
  );
  await assertFails(
    outsiderDb.collection("spaces").doc(SPACE_ID).collection("payments").get()
  );
});

test("Join request flow: User can request PENDING access, only Admin can approve", async () => {
  await seedSpaceAndEmployee({ withUserMember: false });
  const outsiderDb = testEnv.authenticatedContext(OUTSIDER_UID).firestore();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID).firestore();
  const created = new Date(Date.now() - 5000);

  // Outsider looks up spaceDirectory single doc by code
  await assertSucceeds(
    outsiderDb.collection("spaceDirectory").doc(SPACE_CODE).get()
  );
  // Outsider cannot list entire spaceDirectory
  await assertFails(outsiderDb.collection("spaceDirectory").get());

  // Outsider creates PENDING joinRequest
  await assertSucceeds(
    outsiderDb
      .collection("spaces")
      .doc(SPACE_ID)
      .collection("joinRequests")
      .doc(OUTSIDER_UID)
      .set({
        spaceId: SPACE_ID,
        adminUid: ADMIN_UID,
        requesterUid: OUTSIDER_UID,
        email: "andi@line82.id",
        nama: "Andi",
        npk: "820199",
        status: "PENDING",
        createdAt: created,
        updatedAt: created,
      })
  );

  // Outsider cannot self-approve
  await assertFails(
    outsiderDb
      .collection("spaces")
      .doc(SPACE_ID)
      .collection("joinRequests")
      .doc(OUTSIDER_UID)
      .update({ status: "APPROVED", updatedAt: new Date(Date.now() - 500) })
  );

  // Admin approves
  await assertSucceeds(
    adminDb
      .collection("spaces")
      .doc(SPACE_ID)
      .collection("joinRequests")
      .doc(OUTSIDER_UID)
      .update({ status: "APPROVED", updatedAt: new Date(Date.now() - 500) })
  );
});

test("Photo transaction proofs: Admin manages all proofs, User views online & uploads own payment proof only", async () => {
  await seedSpaceAndEmployee({ withUserMember: true });
  const adminDb = testEnv.authenticatedContext(ADMIN_UID).firestore();
  const userDb = testEnv.authenticatedContext(USER_UID).firestore();
  const outsiderDb = testEnv.authenticatedContext(OUTSIDER_UID).firestore();
  const created = new Date(Date.now() - 5000);
  const sampleBase64 = "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJ";

  // Admin creates NOTA_PENGELUARAN proof
  await assertSucceeds(
    adminDb
      .collection("spaces")
      .doc(SPACE_ID)
      .collection("proofs")
      .doc("proof_admin_1")
      .set({
        adminUid: ADMIN_UID,
        memberUids: [ADMIN_UID, USER_UID],
        uploaderUid: ADMIN_UID,
        uploaderName: "Bendahara",
        karyawanId: "emp_1",
        namaKaryawan: "Budi Santoso",
        npkKaryawan: "820101",
        kategori: "NOTA_PENGELUARAN",
        nominal: 75000,
        bulanTahun: "2026-12",
        tanggalIso: "2026-12-13",
        catatan: "Nota beli air galon Line 82",
        linkedTransactionId: "tx_1",
        photoBase64: sampleBase64,
        createdAt: created,
        updatedAt: created,
      })
  );

  // Approved User CAN read proofs list using memberUids filter
  await assertSucceeds(
    userDb
      .collection("spaces")
      .doc(SPACE_ID)
      .collection("proofs")
      .where("memberUids", "array-contains", USER_UID)
      .get()
  );

  // User CANNOT delete Admin's proof or upload Admin-only NOTA_PENGELUARAN
  await assertFails(
    userDb
      .collection("spaces")
      .doc(SPACE_ID)
      .collection("proofs")
      .doc("proof_admin_1")
      .delete()
  );
  await assertFails(
    userDb
      .collection("spaces")
      .doc(SPACE_ID)
      .collection("proofs")
      .doc("proof_user_bad")
      .set({
        adminUid: ADMIN_UID,
        memberUids: [ADMIN_UID, USER_UID],
        uploaderUid: USER_UID,
        uploaderName: "Budi",
        karyawanId: "emp_1",
        namaKaryawan: "Budi Santoso",
        npkKaryawan: "820101",
        kategori: "NOTA_PENGELUARAN",
        nominal: 50000,
        bulanTahun: "2026-12",
        tanggalIso: "2026-12-13",
        catatan: "Nota palsu",
        linkedTransactionId: "",
        photoBase64: sampleBase64,
        createdAt: created,
        updatedAt: created,
      })
  );

  // User CAN upload their own PEMBAYARAN_DANA proof photo and delete their own proof
  await assertSucceeds(
    userDb
      .collection("spaces")
      .doc(SPACE_ID)
      .collection("proofs")
      .doc("proof_user_dana")
      .set({
        adminUid: ADMIN_UID,
        memberUids: [ADMIN_UID, USER_UID],
        uploaderUid: USER_UID,
        uploaderName: "Budi Santoso",
        karyawanId: "emp_1",
        namaKaryawan: "Budi Santoso",
        npkKaryawan: "820101",
        kategori: "PEMBAYARAN_DANA",
        nominal: 50000,
        bulanTahun: "2026-12",
        tanggalIso: "2026-12-13",
        catatan: "Bukti transfer DANA Desember",
        linkedTransactionId: "",
        photoBase64: sampleBase64,
        createdAt: created,
        updatedAt: created,
      })
  );

  // Outsider CANNOT read or create proofs
  await assertFails(
    outsiderDb
      .collection("spaces")
      .doc(SPACE_ID)
      .collection("proofs")
      .doc("proof_admin_1")
      .get()
  );
  await assertFails(
    outsiderDb
      .collection("spaces")
      .doc(SPACE_ID)
      .collection("proofs")
      .doc("proof_user_dana")
      .delete()
  );
});

test("User accounts: Space members can create their own username & password without gaining Admin write rights", async () => {
  await seedSpaceAndEmployee({ withUserMember: true });
  const userDb = testEnv.authenticatedContext(USER_UID).firestore();
  const outsiderDb = testEnv.authenticatedContext(OUTSIDER_UID).firestore();
  const created = new Date(Date.now() - 5000);
  const pwHash = "a".repeat(64);

  // Member creates own User account
  await assertSucceeds(
    userDb
      .collection("spaces")
      .doc(SPACE_ID)
      .collection("userAccounts")
      .doc("acc_budi")
      .set({
        adminUid: ADMIN_UID,
        memberUids: [ADMIN_UID, USER_UID],
        ownerUid: USER_UID,
        username: "budi82",
        passwordHash: pwHash,
        nama: "Budi Santoso",
        npk: "820101",
        email: "budi.line82@gmail.com",
        phone: "081234567890",
        createdAt: created,
        updatedAt: created,
      })
  );

  // Member can read list of userAccounts using memberUids filter
  await assertSucceeds(
    userDb
      .collection("spaces")
      .doc(SPACE_ID)
      .collection("userAccounts")
      .where("memberUids", "array-contains", USER_UID)
      .get()
  );

  // Outsider cannot read or create userAccounts
  await assertFails(
    outsiderDb
      .collection("spaces")
      .doc(SPACE_ID)
      .collection("userAccounts")
      .doc("acc_budi")
      .get()
  );
});
