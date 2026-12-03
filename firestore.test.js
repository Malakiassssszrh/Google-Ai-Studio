const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_111";
const BOB_UID = "bob_222";
const CHARLIE_UID = "charlie_333";
const ADMIN_UID = "admin_999";
const WALBER_UID = "walber_777";
const CONV_ALICE_BOB = `${ALICE_UID}_${BOB_UID}`;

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

test("Unauthenticated user cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("directory").get());
  await assertFails(
    unauthDb.collection("conversations").where("participantUids", "array-contains", ALICE_UID).get()
  );
  await assertFails(unauthDb.collection("notices").where("destino", "==", "todos").get());
  await assertFails(unauthDb.collection("studentSync").doc(ALICE_UID).get());
  await assertFails(
    unauthDb.collection("directory").doc(ALICE_UID).set({
      uid: ALICE_UID,
      portalName: "Alice",
      portalRole: "student",
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Directory entry allows owner create/update, signed-in list, and rejects cross-user writes or extra PII keys", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("directory").doc(ALICE_UID).set({
      uid: ALICE_UID,
      portalName: "Ana",
      portalRole: "student",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("directory").doc(ALICE_UID).update({
      portalName: "Ana Clara",
      portalRole: "student",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertFails(
    aliceDb.collection("directory").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertFails(
    bobDb.collection("directory").doc(BOB_UID).set({
      uid: BOB_UID,
      portalName: "Breno",
      portalRole: "student",
      email: "breno@example.com",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(bobDb.collection("directory").get());

  await assertFails(
    bobDb.collection("directory").doc(ALICE_UID).update({
      portalName: "Hijacked",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Participants can atomically create conversation + first message and query scoped threads", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const now = new Date(Date.now() - 2000);

  const convRef = aliceDb.collection("conversations").doc(CONV_ALICE_BOB);
  const msgRef = convRef.collection("messages").doc("msg_1");

  const batch = aliceDb.batch();
  batch.set(convRef, {
    participantUids: [ALICE_UID, BOB_UID],
    participantNames: {
      [ALICE_UID]: "Ana",
      [BOB_UID]: "Breno",
    },
    lastMessageText: "Oi Breno, vamos estudar ciências?",
    lastSenderId: ALICE_UID,
    unreadUids: [BOB_UID],
    createdAt: now,
    updatedAt: now,
  });
  batch.set(msgRef, {
    senderId: ALICE_UID,
    senderName: "Ana",
    text: "Oi Breno, vamos estudar ciências?",
    participantUids: [ALICE_UID, BOB_UID],
    createdAt: now,
  });
  await assertSucceeds(batch.commit());

  await assertSucceeds(
    aliceDb.collection("conversations").where("participantUids", "array-contains", ALICE_UID).get()
  );
  await assertSucceeds(
    bobDb.collection("conversations").where("participantUids", "array-contains", BOB_UID).get()
  );
  await assertSucceeds(
    bobDb
      .collection("conversations")
      .doc(CONV_ALICE_BOB)
      .collection("messages")
      .where("participantUids", "array-contains", BOB_UID)
      .get()
  );

  await assertFails(aliceDb.collection("conversations").get());
  await assertFails(
    aliceDb.collection("conversations").doc(CONV_ALICE_BOB).collection("messages").get()
  );

  await assertFails(charlieDb.collection("conversations").doc(CONV_ALICE_BOB).get());
  await assertFails(
    charlieDb
      .collection("conversations")
      .doc(CONV_ALICE_BOB)
      .collection("messages")
      .where("participantUids", "array-contains", ALICE_UID)
      .get()
  );
  const charlieMessagesSnap = await assertSucceeds(
    charlieDb
      .collection("conversations")
      .doc(CONV_ALICE_BOB)
      .collection("messages")
      .where("participantUids", "array-contains", CHARLIE_UID)
      .get()
  );
  if (!charlieMessagesSnap.empty) {
    throw new Error("Expected empty snapshot for outsider query");
  }
  await assertFails(
    charlieDb.collection("conversations").where("participantUids", "array-contains", ALICE_UID).get()
  );
});

test("Bob can mark conversation read and send reply via batch; non-atomic or tampered payloads fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 3000);

  const initBatch = aliceDb.batch();
  initBatch.set(aliceDb.collection("conversations").doc(CONV_ALICE_BOB), {
    participantUids: [ALICE_UID, BOB_UID],
    participantNames: { [ALICE_UID]: "Ana", [BOB_UID]: "Breno" },
    lastMessageText: "Primeira mensagem",
    lastSenderId: ALICE_UID,
    unreadUids: [BOB_UID],
    createdAt: now,
    updatedAt: now,
  });
  initBatch.set(
    aliceDb.collection("conversations").doc(CONV_ALICE_BOB).collection("messages").doc("msg_1"),
    {
      senderId: ALICE_UID,
      senderName: "Ana",
      text: "Primeira mensagem",
      participantUids: [ALICE_UID, BOB_UID],
      createdAt: now,
    }
  );
  await assertSucceeds(initBatch.commit());

  await assertSucceeds(
    bobDb.collection("conversations").doc(CONV_ALICE_BOB).update({
      unreadUids: [],
    })
  );

  const replyTime = new Date(Date.now() - 1000);
  const replyBatch = bobDb.batch();
  replyBatch.update(bobDb.collection("conversations").doc(CONV_ALICE_BOB), {
    lastMessageText: "Combinado!",
    lastSenderId: BOB_UID,
    unreadUids: [ALICE_UID],
    updatedAt: replyTime,
  });
  replyBatch.set(
    bobDb.collection("conversations").doc(CONV_ALICE_BOB).collection("messages").doc("msg_2"),
    {
      senderId: BOB_UID,
      senderName: "Breno",
      text: "Combinado!",
      participantUids: [ALICE_UID, BOB_UID],
      createdAt: replyTime,
    }
  );
  await assertSucceeds(replyBatch.commit());

  await assertFails(
    bobDb.collection("conversations").doc(CONV_ALICE_BOB).update({
      lastMessageText: "Future",
      lastSenderId: BOB_UID,
      unreadUids: [ALICE_UID],
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  const spoofBatch = bobDb.batch();
  spoofBatch.update(bobDb.collection("conversations").doc(CONV_ALICE_BOB), {
    lastMessageText: "Spoof",
    lastSenderId: ALICE_UID,
    unreadUids: [BOB_UID],
    updatedAt: new Date(Date.now() - 500),
  });
  spoofBatch.set(
    bobDb.collection("conversations").doc(CONV_ALICE_BOB).collection("messages").doc("msg_spoof"),
    {
      senderId: ALICE_UID,
      senderName: "Ana",
      text: "Spoof",
      participantUids: [ALICE_UID, BOB_UID],
      createdAt: new Date(Date.now() - 500),
    }
  );
  await assertFails(spoofBatch.commit());

  await assertFails(
    bobDb.collection("conversations").doc(`${BOB_UID}_${CHARLIE_UID}`).collection("messages").doc("orphan").set({
      senderId: BOB_UID,
      senderName: "Breno",
      text: "Orphan",
      participantUids: [BOB_UID, CHARLIE_UID],
      createdAt: new Date(Date.now() - 500),
    })
  );

  await assertFails(
    aliceDb.collection("conversations").doc(CONV_ALICE_BOB).delete()
  );
  await assertFails(
    aliceDb.collection("conversations").doc(CONV_ALICE_BOB).collection("messages").doc("msg_1").delete()
  );
});

test("Mural notices enforce publisher privileges, scoped queries, URL validation, and delete rights", async () => {
  const now = new Date(Date.now() - 2000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("directory").doc(ADMIN_UID).set({
      uid: ADMIN_UID,
      portalName: "Administrador",
      portalRole: "admin",
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("directory").doc(WALBER_UID).set({
      uid: WALBER_UID,
      portalName: "Walber",
      portalRole: "student",
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("directory").doc(ALICE_UID).set({
      uid: ALICE_UID,
      portalName: "Ana",
      portalRole: "student",
      createdAt: now,
      updatedAt: now,
    });
  });

  const adminDb = testEnv.authenticatedContext(ADMIN_UID).firestore();
  const walberDb = testEnv.authenticatedContext(WALBER_UID).firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  // Regular student Alice cannot publish notices
  await assertFails(
    aliceDb.collection("notices").doc("notice_unauth").set({
      titulo: "Aviso falso",
      texto: "Tentativa não autorizada",
      tipo: "Aviso",
      destino: "todos",
      autor: "Ana",
      autorUid: ALICE_UID,
      data: "01/12/2026 14:30",
      createdAt: now,
    })
  );

  // Admin publishes class-wide notice with optional HTTPS Vercel Blob imageUrl
  await assertSucceeds(
    adminDb.collection("notices").doc("notice_class_1").set({
      titulo: "Prova de Matemática",
      texto: "Revisar frações e decimais para sexta-feira.",
      tipo: "Avaliação",
      destino: "todos",
      autor: "Administrador",
      autorUid: ADMIN_UID,
      data: "01/12/2026 14:30",
      imageUrl: "https://portal6d.public.blob.vercel-storage.com/prova.jpg",
      createdAt: now,
    })
  );

  // Walber publishes exclusive notice for Alice (without imageUrl)
  await assertSucceeds(
    walberDb.collection("notices").doc("notice_priv_1").set({
      titulo: "Entrega de Trabalho",
      texto: "Ana, trazer a cartolina amanhã.",
      tipo: "Tarefa",
      destino: "Ana",
      autor: "Walber",
      autorUid: WALBER_UID,
      recipientUid: ALICE_UID,
      data: "01/12/2026 14:35",
      createdAt: now,
    })
  );

  // Invalid non-HTTPS imageUrl must fail
  await assertFails(
    adminDb.collection("notices").doc("notice_bad_url").set({
      titulo: "Imagem inválida",
      texto: "Link inseguro",
      tipo: "Aviso",
      destino: "todos",
      autor: "Administrador",
      autorUid: ADMIN_UID,
      data: "01/12/2026 14:40",
      imageUrl: "http://insecure.example.com/a.jpg",
      createdAt: now,
    })
  );

  // Unfiltered list query on notices must fail
  await assertFails(aliceDb.collection("notices").get());

  // Scoped list queries succeed
  await assertSucceeds(aliceDb.collection("notices").where("destino", "==", "todos").get());
  await assertSucceeds(aliceDb.collection("notices").where("recipientUid", "==", ALICE_UID).get());
  await assertSucceeds(walberDb.collection("notices").where("autorUid", "==", WALBER_UID).get());

  // Outsider Bob cannot read exclusive notice or query Alice's recipientUid
  await assertFails(bobDb.collection("notices").doc("notice_priv_1").get());
  await assertFails(bobDb.collection("notices").where("recipientUid", "==", ALICE_UID).get());

  // Alice cannot delete Admin's notice; Admin can delete Walber's notice
  await assertFails(aliceDb.collection("notices").doc("notice_class_1").delete());
  await assertSucceeds(adminDb.collection("notices").doc("notice_priv_1").delete());
});

test("StudentSync isolates progress and task answers to owner and verified portal admins", async () => {
  const now = new Date(Date.now() - 2000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("directory").doc(ADMIN_UID).set({
      uid: ADMIN_UID,
      portalName: "Tester",
      portalRole: "admin",
      createdAt: now,
      updatedAt: now,
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID).firestore();
  const verifiedEmailAdminDb = testEnv
    .authenticatedContext("email_admin", {
      email: "waltermiguel231@gmail.com",
      email_verified: true,
    })
    .firestore();

  // Alice creates her sync document
  await assertSucceeds(
    aliceDb.collection("studentSync").doc(ALICE_UID).set({
      uid: ALICE_UID,
      studentName: "Ana",
      portalRole: "student",
      completedUnitKeys: ["matematica|1|mat_1_1"],
      taskAnswers: {
        "matematica|mat_1_1": "Resolvi os exercícios de frações.",
      },
      createdAt: now,
      updatedAt: now,
    })
  );

  // Alice updates her sync doc while preserving createdAt
  await assertSucceeds(
    aliceDb.collection("studentSync").doc(ALICE_UID).update({
      studentName: "Ana",
      portalRole: "student",
      completedUnitKeys: ["matematica|1|mat_1_1", "portugues|1|port_1_1"],
      taskAnswers: {
        "matematica|mat_1_1": "Resolvi os exercícios de frações e revisei.",
      },
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Scoped owner list query succeeds; unfiltered list fails
  await assertSucceeds(
    aliceDb.collection("studentSync").where("uid", "==", ALICE_UID).get()
  );
  await assertFails(aliceDb.collection("studentSync").get());

  // Tampering createdAt fails
  await assertFails(
    aliceDb.collection("studentSync").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Bob cannot read or overwrite Alice's sync document
  await assertFails(bobDb.collection("studentSync").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("studentSync").doc(ALICE_UID).update({
      studentName: "Hijack",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Admin & verified email admin can read Alice's sync doc and safely check non-existent docs
  await assertSucceeds(adminDb.collection("studentSync").doc(ALICE_UID).get());
  await assertSucceeds(adminDb.collection("studentSync").doc(BOB_UID).get());
  await assertSucceeds(verifiedEmailAdminDb.collection("studentSync").doc(ALICE_UID).get());
});
