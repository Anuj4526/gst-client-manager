const { describe, it, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");
const {
  initializeTestEnvironment,
  assertSucceeds,
  assertFails,
} = require("@firebase/rules-unit-testing");

const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const DATABASE_ID = "ai-studio-android-gstclien-b3cca6f4-cc1c-4ab9-b77d-6d934d59cc87";

const ALICE_UID = "alice_uid_123";
const BOB_UID = "bob_uid_456";

function pastTimestamp(offsetMs = 1500) {
  return new Date(Date.now() - offsetMs);
}

function futureTimestamp(offsetMs = 60000) {
  return new Date(Date.now() + offsetMs);
}

describe("GST Client Manager Firestore Security Rules", () => {
  let testEnv;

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

  beforeEach(async () => {
    await testEnv.clearFirestore();
  });

  after(async () => {
    if (testEnv) {
      await testEnv.cleanup();
    }
  });

  function dbFor(uid) {
    if (!uid) {
      return testEnv.unauthenticatedContext().firestore();
    }
    return testEnv.authenticatedContext(uid, { email: `${uid}@example.com` }).firestore();
  }

  async function seedClient(uid, clientId = "client_001") {
    const now = pastTimestamp(5000);
    await testEnv.withSecurityRulesDisabled(async (ctx) => {
      const db = ctx.firestore();
      await db.doc(`users/${uid}/clients/${clientId}`).set({
        clientName: "Sharma Traders",
        tradeName: "Sharma GST Solutions",
        status: "ACTIVE",
        createdAt: now,
        updatedAt: now,
      });
    });
    return now;
  }

  describe("1. Authentication & Cross-User Isolation", () => {
    it("denies all unauthenticated reads and writes across all collections", async () => {
      const unauth = dbFor(null);
      const ts = pastTimestamp();

      await assertFails(unauth.doc(`users/${ALICE_UID}`).get());
      await assertFails(
        unauth.doc(`users/${ALICE_UID}`).set({
          displayName: "Anon",
          email: "anon@example.com",
          createdAt: ts,
          updatedAt: ts,
        })
      );
      await assertFails(unauth.collection(`users/${ALICE_UID}/clients`).get());
      await assertFails(
        unauth.doc(`users/${ALICE_UID}/clients/c1`).set({
          clientName: "Test",
          tradeName: "",
          status: "ACTIVE",
          createdAt: ts,
          updatedAt: ts,
        })
      );
      await assertFails(unauth.collection(`users/${ALICE_UID}/gst_returns`).get());
      await assertFails(unauth.collection(`users/${ALICE_UID}/notes`).get());
    });

    it("denies listing /users collection", async () => {
      const alice = dbFor(ALICE_UID);
      await assertFails(alice.collection("users").get());
    });

    it("denies cross-user reads, updates, and deletes (Bob accessing Alice data)", async () => {
      await seedClient(ALICE_UID, "client_001");
      const ts = pastTimestamp(3000);
      await testEnv.withSecurityRulesDisabled(async (ctx) => {
        const db = ctx.firestore();
        await db.doc(`users/${ALICE_UID}`).set({
          displayName: "Alice",
          email: "alice@example.com",
          createdAt: ts,
          updatedAt: ts,
        });
        await db.doc(`users/${ALICE_UID}/gst_returns/client_001_2026-27_0_GSTR_1`).set({
          clientId: "client_001",
          financialYear: "2026-27",
          monthIndex: 0,
          returnType: "GSTR_1",
          filingStatus: "FILED",
          actualFilingDate: "2026-05-10",
          taxPeriod: "April 2026",
          remarks: "",
          locked: true,
          createdAt: ts,
          updatedAt: ts,
        });
        await db.doc(`users/${ALICE_UID}/notes/note_001`).set({
          title: "Bill Amendment",
          description: "Amend invoice #42 next month",
          clientId: "client_001",
          createdAt: ts,
          updatedAt: ts,
        });
      });

      const bob = dbFor(BOB_UID);
      await assertFails(bob.doc(`users/${ALICE_UID}`).get());
      await assertFails(bob.collection(`users/${ALICE_UID}/clients`).get());
      await assertFails(bob.doc(`users/${ALICE_UID}/clients/client_001`).get());
      await assertFails(
        bob.doc(`users/${ALICE_UID}/clients/client_001`).update({
          status: "INACTIVE",
          updatedAt: pastTimestamp(),
        })
      );
      await assertFails(bob.doc(`users/${ALICE_UID}/clients/client_001`).delete());
      await assertFails(bob.collection(`users/${ALICE_UID}/gst_returns`).get());
      await assertFails(bob.doc(`users/${ALICE_UID}/gst_returns/client_001_2026-27_0_GSTR_1`).delete());
      await assertFails(bob.collection(`users/${ALICE_UID}/notes`).get());
      await assertFails(bob.doc(`users/${ALICE_UID}/notes/note_001`).delete());
    });
  });

  describe("2. UserProfile Rules", () => {
    it("allows owner to create and update own profile while preserving createdAt", async () => {
      const alice = dbFor(ALICE_UID);
      const t1 = pastTimestamp(4000);
      const t2 = pastTimestamp(1000);

      await assertSucceeds(
        alice.doc(`users/${ALICE_UID}`).set({
          displayName: "Alice CA",
          email: "alice@example.com",
          createdAt: t1,
          updatedAt: t1,
        })
      );

      await assertSucceeds(alice.doc(`users/${ALICE_UID}`).get());

      await assertSucceeds(
        alice.doc(`users/${ALICE_UID}`).update({
          displayName: "Alice Sharma",
          updatedAt: t2,
        })
      );

      // Denies mutating createdAt or injecting ghost field
      await assertFails(
        alice.doc(`users/${ALICE_UID}`).update({
          createdAt: t2,
          updatedAt: t2,
        })
      );
      await assertFails(
        alice.doc(`users/${ALICE_UID}`).update({
          role: "admin",
          updatedAt: t2,
        })
      );
    });
  });

  describe("3. Client CRUD & Validation", () => {
    it("allows owner to create, list, update status/fields, and delete clients", async () => {
      const alice = dbFor(ALICE_UID);
      const t1 = pastTimestamp(4000);
      const t2 = pastTimestamp(1000);

      await assertSucceeds(
        alice.doc(`users/${ALICE_UID}/clients/client_abc`).set({
          clientName: "Anvik Enterprises",
          tradeName: "Anvik GST",
          status: "ACTIVE",
          mobileNumber: "+91 9876543210",
          filingFrequency: "QUARTERLY",
          createdAt: t1,
          updatedAt: t1,
        })
      );

      await assertSucceeds(alice.collection(`users/${ALICE_UID}/clients`).get());

      // Status-only partial update (matches updateClientStatus)
      await assertSucceeds(
        alice.doc(`users/${ALICE_UID}/clients/client_abc`).update({
          status: "INACTIVE",
          updatedAt: t2,
        })
      );

      // Edit client name + tradeName + mobileNumber + filingFrequency
      await assertSucceeds(
        alice.doc(`users/${ALICE_UID}/clients/client_abc`).update({
          clientName: "Anvik Pvt Ltd",
          tradeName: "Anvik Group",
          status: "ACTIVE",
          mobileNumber: "9876500001",
          filingFrequency: "MONTHLY",
          updatedAt: pastTimestamp(500),
        })
      );

      await assertSucceeds(alice.doc(`users/${ALICE_UID}/clients/client_abc`).delete());
    });

    it("rejects invalid client payloads (ghost fields, portal creds, bad enum, empty name, future timestamp)", async () => {
      const alice = dbFor(ALICE_UID);
      const t1 = pastTimestamp(2000);

      // Injecting @DocumentId 'id' in payload
      await assertFails(
        alice.doc(`users/${ALICE_UID}/clients/c1`).set({
          id: "c1",
          clientName: "Test",
          tradeName: "",
          status: "ACTIVE",
          createdAt: t1,
          updatedAt: t1,
        })
      );

      // Removed portal credentials rejected
      await assertFails(
        alice.doc(`users/${ALICE_UID}/clients/c2`).set({
          clientName: "Test",
          tradeName: "",
          status: "ACTIVE",
          gstUsername: "should_fail",
          createdAt: t1,
          updatedAt: t1,
        })
      );

      // Invalid filingFrequency enum
      await assertFails(
        alice.doc(`users/${ALICE_UID}/clients/c2b`).set({
          clientName: "Test",
          tradeName: "",
          status: "ACTIVE",
          filingFrequency: "WEEKLY",
          createdAt: t1,
          updatedAt: t1,
        })
      );

      // Invalid status enum
      await assertFails(
        alice.doc(`users/${ALICE_UID}/clients/c3`).set({
          clientName: "Test",
          tradeName: "",
          status: "ARCHIVED",
          createdAt: t1,
          updatedAt: t1,
        })
      );

      // Empty clientName
      await assertFails(
        alice.doc(`users/${ALICE_UID}/clients/c4`).set({
          clientName: "",
          tradeName: "Trade",
          status: "ACTIVE",
          createdAt: t1,
          updatedAt: t1,
        })
      );

      // Future timestamp
      await assertFails(
        alice.doc(`users/${ALICE_UID}/clients/c5`).set({
          clientName: "Future Corp",
          tradeName: "",
          status: "ACTIVE",
          createdAt: futureTimestamp(),
          updatedAt: t1,
        })
      );

      // Invalid document ID
      await assertFails(
        alice.doc(`users/${ALICE_UID}/clients/bad id!`).set({
          clientName: "Bad ID",
          tradeName: "",
          status: "ACTIVE",
          createdAt: t1,
          updatedAt: t1,
        })
      );
    });
  });

  describe("4. GstReturn CRUD, Queries & Relational Integrity", () => {
    it("allows create for existing client, filtered queries, partial update, and delete", async () => {
      await seedClient(ALICE_UID, "client_001");
      const alice = dbFor(ALICE_UID);
      const t1 = pastTimestamp(3000);
      const t2 = pastTimestamp(1000);
      const returnId = "client_001_2026-27_8_GSTR_3B";

      await assertSucceeds(
        alice.doc(`users/${ALICE_UID}/gst_returns/${returnId}`).set({
          clientId: "client_001",
          financialYear: "2026-27",
          monthIndex: 8,
          returnType: "GSTR_3B",
          filingStatus: "FILED",
          actualFilingDate: "2026-12-20",
          taxPeriod: "December 2026",
          remarks: "Filed on time",
          locked: true,
          createdAt: t1,
          updatedAt: t1,
        })
      );

      // Matches observeReturnsForYear & observeReturnsForClientYear
      await assertSucceeds(
        alice
          .collection(`users/${ALICE_UID}/gst_returns`)
          .where("financialYear", "==", "2026-27")
          .get()
      );
      await assertSucceeds(
        alice
          .collection(`users/${ALICE_UID}/gst_returns`)
          .where("clientId", "==", "client_001")
          .where("financialYear", "==", "2026-27")
          .get()
      );

      // Update status/remarks/locked (matches saveGstReturn & bulkSaveGstReturns update)
      await assertSucceeds(
        alice.doc(`users/${ALICE_UID}/gst_returns/${returnId}`).update({
          filingStatus: "PENDING",
          actualFilingDate: "",
          taxPeriod: "December 2026",
          remarks: "Unlocked for revision",
          locked: false,
          updatedAt: t2,
        })
      );

      await assertSucceeds(alice.doc(`users/${ALICE_UID}/gst_returns/${returnId}`).delete());
    });

    it("denies orphan gst_return without existing parent client and denies immutable field changes", async () => {
      const alice = dbFor(ALICE_UID);
      const t1 = pastTimestamp(3000);

      // Missing parent client
      await assertFails(
        alice.doc(`users/${ALICE_UID}/gst_returns/missing_2026-27_0_GSTR_1`).set({
          clientId: "missing_client",
          financialYear: "2026-27",
          monthIndex: 0,
          returnType: "GSTR_1",
          filingStatus: "FILED",
          actualFilingDate: "2026-05-11",
          taxPeriod: "April 2026",
          remarks: "",
          locked: true,
          createdAt: t1,
          updatedAt: t1,
        })
      );

      // Seed valid client + return
      await seedClient(ALICE_UID, "client_001");
      const returnId = "client_001_2026-27_0_GSTR_1";
      await assertSucceeds(
        alice.doc(`users/${ALICE_UID}/gst_returns/${returnId}`).set({
          clientId: "client_001",
          financialYear: "2026-27",
          monthIndex: 0,
          returnType: "GSTR_1",
          filingStatus: "FILED",
          actualFilingDate: "2026-05-11",
          taxPeriod: "April 2026",
          remarks: "",
          locked: true,
          createdAt: t1,
          updatedAt: t1,
        })
      );

      // Denies changing immutable returnType
      await assertFails(
        alice.doc(`users/${ALICE_UID}/gst_returns/${returnId}`).update({
          returnType: "GSTR_3B",
          updatedAt: pastTimestamp(500),
        })
      );

      // Denies changing immutable monthIndex
      await assertFails(
        alice.doc(`users/${ALICE_UID}/gst_returns/${returnId}`).update({
          monthIndex: 1,
          updatedAt: pastTimestamp(500),
        })
      );

      // Denies invalid monthIndex on create
      await assertFails(
        alice.doc(`users/${ALICE_UID}/gst_returns/client_001_2026-27_12_GSTR_1`).set({
          clientId: "client_001",
          financialYear: "2026-27",
          monthIndex: 12,
          returnType: "GSTR_1",
          filingStatus: "PENDING",
          actualFilingDate: "",
          taxPeriod: "Invalid",
          remarks: "",
          locked: false,
          createdAt: t1,
          updatedAt: t1,
        })
      );
    });
  });

  describe("5. Note CRUD & Optional Client Link Validation", () => {
    it("allows general notes (no clientId) and client-linked notes, plus updates and queries", async () => {
      await seedClient(ALICE_UID, "client_001");
      const alice = dbFor(ALICE_UID);
      const t1 = pastTimestamp(3000);
      const t2 = pastTimestamp(1000);

      // General note without clientId field
      await assertSucceeds(
        alice.doc(`users/${ALICE_UID}/notes/note_general`).set({
          title: "Monthly GST Reminder",
          description: "Check ITC mismatch for all clients",
          createdAt: t1,
          updatedAt: t1,
        })
      );

      // Client-linked note
      await assertSucceeds(
        alice.doc(`users/${ALICE_UID}/notes/note_client`).set({
          title: "Bill Amendment",
          description: "Invoice 104 amended in Nov, adjust next month",
          clientId: "client_001",
          createdAt: t1,
          updatedAt: t1,
        })
      );

      // Query notes for a specific client
      await assertSucceeds(
        alice
          .collection(`users/${ALICE_UID}/notes`)
          .where("clientId", "==", "client_001")
          .get()
      );

      // Update linked note to unlink client (clientId = null)
      await assertSucceeds(
        alice.doc(`users/${ALICE_UID}/notes/note_client`).update({
          title: "Bill Amendment Done",
          description: "Completed in Dec return",
          clientId: null,
          updatedAt: t2,
        })
      );

      // Denies linking to non-existent client
      await assertFails(
        alice.doc(`users/${ALICE_UID}/notes/note_bad_ref`).set({
          title: "Orphan Note",
          description: "Points to missing client",
          clientId: "non_existent_client",
          createdAt: t1,
          updatedAt: t1,
        })
      );

      // Denies empty title
      await assertFails(
        alice.doc(`users/${ALICE_UID}/notes/note_empty`).set({
          title: "",
          description: "Missing title",
          createdAt: t1,
          updatedAt: t1,
        })
      );
    });
  });
});
