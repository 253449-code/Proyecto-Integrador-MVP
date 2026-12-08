const crypto = require("crypto");

function createMockDbState() {
  return {
    users: [],
    devices: [],
    loans: [],
    loan_extensions: [],
    contact_messages: [],
    catalog_items: [],
    uploaded_files: [],
    transactionLog: [],
    failNextLoanUpdateInTx: false
  };
}

function createMockPool(state) {
  async function executeQuery(sqlText, params = []) {
    const sql = sqlText.replace(/\s+/g, " ").trim();
    const upper = sql.toUpperCase();

    if (upper === "BEGIN" || upper === "COMMIT" || upper === "ROLLBACK") {
      state.transactionLog.push(upper);
      return { rows: [], rowCount: 0 };
    }

    // USERS
    if (upper.startsWith("SELECT ID FROM USERS WHERE LOWER(EMAIL) = $1")) {
      const email = String(params[0]).toLowerCase();
      return { rows: state.users.filter((u) => u.email.toLowerCase() === email).map((u) => ({ id: u.id })) };
    }

    if (upper.startsWith("INSERT INTO USERS")) {
      const [id, full_name, email, password_hash, role] = params;
      const row = { id, full_name, email, password_hash, role, created_at: new Date() };
      state.users.push(row);
      return { rows: [row], rowCount: 1 };
    }

    if (upper.startsWith("SELECT ID, FULL_NAME, EMAIL, PASSWORD_HASH, ROLE FROM USERS WHERE LOWER(EMAIL) = $1")) {
      const email = String(params[0]).toLowerCase();
      return { rows: state.users.filter((u) => u.email.toLowerCase() === email) };
    }

    if (upper.startsWith("SELECT ID, FULL_NAME, EMAIL, ROLE, CREATED_AT FROM USERS WHERE ID = $1")) {
      return { rows: state.users.filter((u) => u.id === params[0]) };
    }

    if (upper.startsWith("SELECT ID, FULL_NAME FROM USERS WHERE ID = $1 OR LOWER(EMAIL) = LOWER($2)")) {
      const [id, email] = params;
      return {
        rows: state.users.filter(
          (u) => u.id === id || (email && u.email.toLowerCase() === String(email).toLowerCase())
        )
      };
    }

    // DEVICES
    if (upper.startsWith("INSERT INTO DEVICES")) {
      const [id, user_id, fcm_token, platform] = params;
      const existing = state.devices.find((d) => d.fcm_token === fcm_token);
      if (existing) {
        existing.user_id = user_id;
        existing.platform = platform;
        existing.updated_at = new Date();
        return { rows: [existing], rowCount: 1 };
      }
      const row = { id, user_id, fcm_token, platform, updated_at: new Date() };
      state.devices.push(row);
      return { rows: [row], rowCount: 1 };
    }

    if (upper.startsWith("SELECT FCM_TOKEN FROM DEVICES WHERE USER_ID = $1")) {
      return {
        rows: state.devices
          .filter((d) => d.user_id === params[0])
          .map((d) => ({ fcm_token: d.fcm_token }))
      };
    }

    if (upper.startsWith("DELETE FROM DEVICES WHERE USER_ID = $1 AND FCM_TOKEN = $2")) {
      state.devices = state.devices.filter(
        (d) => !(d.user_id === params[0] && d.fcm_token === params[1])
      );
      return { rows: [], rowCount: 1 };
    }

    if (upper.startsWith("DELETE FROM DEVICES WHERE USER_ID = $1")) {
      state.devices = state.devices.filter((d) => d.user_id !== params[0]);
      return { rows: [], rowCount: 1 };
    }

    if (upper.startsWith("DELETE FROM DEVICES WHERE FCM_TOKEN = ANY($1::TEXT[])")) {
      const invalid = params[0] || [];
      state.devices = state.devices.filter((d) => !invalid.includes(d.fcm_token));
      return { rows: [], rowCount: 1 };
    }

    // LOANS
    if (upper.startsWith("UPDATE LOANS SET BORROWER_ID = $1 WHERE BORROWER_ID IS NULL AND LOWER(BORROWER_EMAIL) = $2")) {
      const [borrowerId, email] = params;
      for (const l of state.loans) {
        if (!l.borrower_id && l.borrower_email.toLowerCase() === String(email).toLowerCase()) {
          l.borrower_id = borrowerId;
        }
      }
      return { rows: [], rowCount: 1 };
    }

    if (upper.startsWith("UPDATE LOANS SET BORROWER_ID = $1 WHERE ID = $2")) {
      const loan = state.loans.find((l) => l.id === params[1]);
      if (loan) loan.borrower_id = params[0];
      return { rows: [], rowCount: 1 };
    }

    if (upper.includes("FROM LOANS L") && upper.includes("INNER JOIN USERS U")) {
      const withLender = (l) => {
        const lender = state.users.find((u) => u.id === l.lender_id);
        return { ...l, lender_name: lender ? lender.full_name : "" };
      };

      if (upper.includes("WHERE L.ID = $1")) {
        const found = state.loans.filter((l) => l.id === params[0]).map(withLender);
        return { rows: found };
      }

      let filtered = state.loans;
      if (upper.includes("WHERE L.LENDER_ID = $1")) {
        filtered = filtered.filter((l) => l.lender_id === params[0]);
      } else if (upper.includes("L.BORROWER_ID = $1 OR LOWER(L.BORROWER_EMAIL) = LOWER($2)")) {
        filtered = filtered.filter(
          (l) =>
            l.borrower_id === params[0] ||
            l.borrower_email.toLowerCase() === String(params[1]).toLowerCase()
        );
      }

      if (upper.includes("AND L.ACTUAL_RETURN_DATE IS NULL")) {
        filtered = filtered.filter((l) => l.actual_return_date === null);
      } else if (upper.includes("AND L.ACTUAL_RETURN_DATE IS NOT NULL")) {
        filtered = filtered.filter((l) => l.actual_return_date !== null);
      }

      return { rows: filtered.map(withLender) };
    }

    if (upper.startsWith("SELECT PROMISED_RETURN_DATE, ACTUAL_RETURN_DATE FROM LOANS L")) {
      let filtered = state.loans;
      if (upper.includes("WHERE L.LENDER_ID = $1")) {
        filtered = filtered.filter((l) => l.lender_id === params[0]);
      } else {
        filtered = filtered.filter(
          (l) =>
            l.borrower_id === params[0] ||
            l.borrower_email.toLowerCase() === String(params[1]).toLowerCase()
        );
      }
      return { rows: filtered };
    }

    if (upper.startsWith("SELECT ID FROM LOANS WHERE LENDER_ID = $1 AND LOWER(TRIM(ITEM_NAME)) = LOWER($2) AND ACTUAL_RETURN_DATE IS NULL")) {
      const [lenderId, name] = params;
      return {
        rows: state.loans.filter(
          (l) =>
            l.lender_id === lenderId &&
            l.item_name.trim().toLowerCase() === String(name).trim().toLowerCase() &&
            l.actual_return_date === null
        )
      };
    }

    if (upper.startsWith("SELECT ID FROM LOANS WHERE LENDER_ID = $1 AND ID <> $2 AND LOWER(TRIM(ITEM_NAME)) = LOWER($3) AND ACTUAL_RETURN_DATE IS NULL")) {
      const [lenderId, id, name] = params;
      return {
        rows: state.loans.filter(
          (l) =>
            l.lender_id === lenderId &&
            l.id !== id &&
            l.item_name.trim().toLowerCase() === String(name).trim().toLowerCase() &&
            l.actual_return_date === null
        )
      };
    }

    if (upper.startsWith("INSERT INTO LOANS")) {
      const hasCatalogId = upper.includes("CATALOG_ITEM_ID");
      const [
        id, item_name, description, lender_id, borrower_id,
        borrower_name, borrower_email, loan_date, promised_return_date,
        photo_uri, latitude, longitude, col13, col14
      ] = params;
      const row = {
        id,
        item_name,
        description: description || "",
        lender_id,
        borrower_id,
        borrower_name,
        borrower_email,
        loan_date,
        promised_return_date,
        actual_return_date: null,
        photo_uri: photo_uri || null,
        latitude: latitude ?? null,
        longitude: longitude ?? null,
        return_latitude: null,
        return_longitude: null,
        lender_rating: null,
        borrower_rating: null,
        catalog_item_id: hasCatalogId ? col13 : null,
        notes: (hasCatalogId ? col14 : col13) || "",
        created_at: new Date()
      };
      state.loans.push(row);
      return { rows: [row], rowCount: 1 };
    }

    if (upper.startsWith("SELECT * FROM LOANS WHERE ID = $1") || upper.startsWith("SELECT ID, LENDER_ID FROM LOANS WHERE ID = $1")) {
      return { rows: state.loans.filter((l) => l.id === params[0]) };
    }

    if (upper.startsWith("UPDATE LOANS SET ITEM_NAME = $1")) {
      const [item_name, description, borrower_id, borrower_name, borrower_email, promised_return_date, notes, id] = params;
      const loan = state.loans.find((l) => l.id === id);
      if (loan) {
        Object.assign(loan, {
          item_name,
          description,
          borrower_id,
          borrower_name,
          borrower_email,
          promised_return_date,
          notes
        });
      }
      return { rows: [], rowCount: 1 };
    }

    if (upper.startsWith("UPDATE LOANS SET ACTUAL_RETURN_DATE = $1")) {
      const [actual_return_date, return_latitude, return_longitude, id] = params;
      const loan = state.loans.find((l) => l.id === id);
      if (loan) {
        loan.actual_return_date = actual_return_date;
        loan.return_latitude = return_latitude;
        loan.return_longitude = return_longitude;
      }
      return { rows: [], rowCount: 1 };
    }

    if (upper.startsWith("UPDATE LOANS SET PROMISED_RETURN_DATE = $1 WHERE ID = $2")) {
      if (state.failNextLoanUpdateInTx) {
        state.failNextLoanUpdateInTx = false;
        throw new Error("Simulated transaction failure");
      }
      const loan = state.loans.find((l) => l.id === params[1]);
      if (loan) loan.promised_return_date = params[0];
      return { rows: [], rowCount: 1 };
    }

    if (upper.startsWith("UPDATE LOANS SET BORROWER_RATING = $1 WHERE ID = $2")) {
      const loan = state.loans.find((l) => l.id === params[1]);
      if (loan) loan.borrower_rating = params[0];
      return { rows: [], rowCount: 1 };
    }

    if (upper.startsWith("UPDATE LOANS SET LENDER_RATING = $1 WHERE ID = $2")) {
      const loan = state.loans.find((l) => l.id === params[1]);
      if (loan) loan.lender_rating = params[0];
      return { rows: [], rowCount: 1 };
    }

    if (upper.startsWith("DELETE FROM LOANS WHERE ID = $1")) {
      state.loans = state.loans.filter((l) => l.id !== params[0]);
      return { rows: [], rowCount: 1 };
    }

    // EXTENSIONS
    if (upper.includes("FROM LOAN_EXTENSIONS E") && upper.includes("INNER JOIN LOANS L")) {
      const enrich = (e) => {
        const loan = state.loans.find((l) => l.id === e.loan_id);
        const requester = state.users.find((u) => u.id === e.requester_id);
        return {
          ...e,
          item_name: loan ? loan.item_name : "",
          lender_id: loan ? loan.lender_id : null,
          actual_return_date: loan ? loan.actual_return_date : null,
          requester_name: requester ? requester.full_name : ""
        };
      };

      if (upper.includes("WHERE E.ID = $1")) {
        return { rows: state.loan_extensions.filter((e) => e.id === params[0]).map(enrich) };
      }

      if (upper.includes("WHERE L.LENDER_ID = $1")) {
        return {
          rows: state.loan_extensions.map(enrich).filter((e) => e.lender_id === params[0])
        };
      }

      if (upper.includes("WHERE E.REQUESTER_ID = $1")) {
        return {
          rows: state.loan_extensions
            .filter((e) => e.requester_id === params[0])
            .map(enrich)
        };
      }
    }

    if (upper.startsWith("SELECT ID FROM LOAN_EXTENSIONS WHERE LOAN_ID = $1 AND STATUS = 'PENDIENTE'")) {
      return {
        rows: state.loan_extensions.filter(
          (e) => e.loan_id === params[0] && e.status === "PENDIENTE"
        )
      };
    }

    if (upper.startsWith("INSERT INTO LOAN_EXTENSIONS")) {
      const [id, loan_id, requester_id, requested_date, reason] = params;
      const row = {
        id,
        loan_id,
        requester_id,
        requested_date,
        reason,
        status: "PENDIENTE",
        response_note: null,
        created_at: new Date()
      };
      state.loan_extensions.push(row);
      return { rows: [row], rowCount: 1 };
    }

    if (upper.startsWith("UPDATE LOAN_EXTENSIONS SET STATUS = $1, RESPONSE_NOTE = $2 WHERE ID = $3")) {
      const ext = state.loan_extensions.find((e) => e.id === params[2]);
      if (ext) {
        ext.status = params[0];
        ext.response_note = params[1];
      }
      return { rows: [], rowCount: 1 };
    }

    // CONTACT MESSAGES
    if (upper.startsWith("INSERT INTO CONTACT_MESSAGES")) {
      const [id, user_id, subject, message] = params;
      const row = {
        id,
        user_id,
        subject,
        message,
        status: "ENVIADO",
        response: null,
        created_at: new Date()
      };
      state.contact_messages.push(row);
      return { rows: [row], rowCount: 1 };
    }

    if (upper.includes("FROM CONTACT_MESSAGES WHERE USER_ID = $1")) {
      return { rows: state.contact_messages.filter((m) => m.user_id === params[0]) };
    }

    if (upper.startsWith("SELECT ID, USER_ID FROM CONTACT_MESSAGES WHERE ID = $1")) {
      return {
        rows: state.contact_messages
          .filter((m) => m.id === params[0])
          .map((m) => ({ id: m.id, user_id: m.user_id }))
      };
    }

    if (upper.startsWith("DELETE FROM CONTACT_MESSAGES WHERE ID = $1 AND USER_ID = $2")) {
      state.contact_messages = state.contact_messages.filter(
        (m) => !(m.id === params[0] && m.user_id === params[1])
      );
      return { rows: [], rowCount: 1 };
    }

    // CATALOG ITEMS
    if (upper.startsWith("SELECT * FROM CATALOG_ITEMS WHERE AVAILABILITY = 'AVAILABLE'")) {
      return { rows: state.catalog_items.filter((i) => i.availability === "AVAILABLE") };
    }

    if (upper.startsWith("SELECT * FROM CATALOG_ITEMS ORDER BY")) {
      return { rows: [...state.catalog_items] };
    }

    if (upper.startsWith("SELECT * FROM CATALOG_ITEMS WHERE ID = $1") || upper.startsWith("SELECT ID, OWNER_ID FROM CATALOG_ITEMS WHERE ID = $1")) {
      return { rows: state.catalog_items.filter((i) => i.id === params[0]) };
    }

    if (upper.startsWith("INSERT INTO CATALOG_ITEMS")) {
      const [
        id, title, category, condition, specifications,
        owner_id, owner_name, owner_email, photo_uri,
        location_label, latitude, longitude
      ] = params;
      const row = {
        id,
        title,
        category,
        condition,
        specifications,
        owner_id,
        owner_name,
        owner_email,
        photo_uri,
        location_label,
        latitude,
        longitude,
        availability: "AVAILABLE",
        requested_by_id: null,
        requested_by_email: null,
        reception_status: "PENDING",
        created_at: new Date()
      };
      state.catalog_items.push(row);
      return { rows: [row], rowCount: 1 };
    }

    if (upper.startsWith("UPDATE CATALOG_ITEMS SET AVAILABILITY = 'REQUESTED'")) {
      const [requested_by_id, requested_by_email, id] = params;
      const item = state.catalog_items.find((i) => i.id === id);
      if (item) {
        item.availability = "REQUESTED";
        item.requested_by_id = requested_by_id;
        item.requested_by_email = requested_by_email;
        item.reception_status = "PENDING";
      }
      return { rows: item ? [item] : [] };
    }

    if (upper.startsWith("UPDATE CATALOG_ITEMS SET AVAILABILITY = 'ON_LOAN'")) {
      const item = state.catalog_items.find((i) => i.id === params[0]);
      if (item) {
        item.availability = "ON_LOAN";
        item.reception_status = "PENDING";
      }
      return { rows: item ? [item] : [] };
    }

    if (upper.startsWith("UPDATE CATALOG_ITEMS SET AVAILABILITY = 'AVAILABLE'")) {
      let item = null;
      if (upper.includes("WHERE ID = $1")) {
        item = state.catalog_items.find((i) => i.id === params[0] && (!upper.includes("ON_LOAN") || i.availability === "ON_LOAN"));
      } else if (upper.includes("WHERE OWNER_ID = $1")) {
        const [ownerId, title, borrowerId, borrowerEmail] = params;
        item = state.catalog_items.find(
          (i) =>
            i.owner_id === ownerId &&
            i.title.trim().toLowerCase() === String(title).trim().toLowerCase() &&
            i.availability === "ON_LOAN" &&
            ((borrowerId && i.requested_by_id === borrowerId) ||
              (i.requested_by_email || "").toLowerCase() === String(borrowerEmail || "").toLowerCase())
        );
      }
      if (item) {
        item.availability = "AVAILABLE";
        item.requested_by_id = null;
        item.requested_by_email = null;
        item.reception_status = "PENDING";
      }
      return { rows: item ? [item] : [] };
    }

    if (upper.startsWith("UPDATE CATALOG_ITEMS SET RECEPTION_STATUS = 'CONFIRMED'")) {
      const item = state.catalog_items.find((i) => i.id === params[0]);
      if (item) {
        item.reception_status = "CONFIRMED";
      }
      return { rows: item ? [item] : [] };
    }

    if (upper.startsWith("DELETE FROM CATALOG_ITEMS WHERE ID = $1")) {
      state.catalog_items = state.catalog_items.filter((i) => i.id !== params[0]);
      return { rows: [], rowCount: 1 };
    }

    // UPLOADED FILES
    if (upper.startsWith("INSERT INTO UPLOADED_FILES")) {
      const [filename, mimetype, size_bytes, data] = params;
      const existing = state.uploaded_files.find((f) => f.filename === filename);
      if (existing) {
        existing.mimetype = mimetype;
        existing.size_bytes = size_bytes;
        existing.data = data;
        return { rows: [existing], rowCount: 1 };
      }
      const row = { filename, mimetype, size_bytes, data, created_at: new Date() };
      state.uploaded_files.push(row);
      return { rows: [row], rowCount: 1 };
    }

    if (upper.startsWith("SELECT MIMETYPE, DATA FROM UPLOADED_FILES WHERE FILENAME = $1")) {
      return {
        rows: state.uploaded_files
          .filter((f) => f.filename === params[0])
          .map((f) => ({ mimetype: f.mimetype, data: f.data }))
      };
    }

    throw new Error(`Unhandled mock SQL: ${sql}`);
  }

  return {
    query: jest.fn(executeQuery),
    connect: jest.fn(async () => {
      // Snapshot for rollback testing
      const snapshot = JSON.stringify(state);
      return {
        query: jest.fn(async (sql, params) => {
          if (sql.trim().toUpperCase() === "ROLLBACK") {
            const restored = JSON.parse(snapshot);
            state.users = restored.users;
            state.devices = restored.devices;
            state.loans = restored.loans;
            state.loan_extensions = restored.loan_extensions;
            state.contact_messages = restored.contact_messages;
            state.catalog_items = restored.catalog_items;
            state.transactionLog.push("ROLLBACK");
            return { rows: [], rowCount: 0 };
          }
          return executeQuery(sql, params);
        }),
        release: jest.fn()
      };
    })
  };
}

module.exports = {
  createMockDbState,
  createMockPool
};
