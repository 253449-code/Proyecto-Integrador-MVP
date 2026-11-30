const { normalizeDateField, todayIsoDate } = require("../utils/validators");

function computeLoanStatus(promisedReturnDate, actualReturnDate) {
  if (actualReturnDate) {
    return "DEVUELTO";
  }
  if (promisedReturnDate < todayIsoDate()) {
    return "VENCIDO";
  }
  return "ACTIVO";
}

function mapLoanRow(row) {
  const loanDate = normalizeDateField(row.loan_date);
  const promisedReturnDate = normalizeDateField(row.promised_return_date);
  const actualReturnDate = normalizeDateField(row.actual_return_date);

  return {
    id: row.id,
    itemName: row.item_name,
    description: row.description || "",
    lenderId: row.lender_id,
    lenderName: row.lender_name || "",
    borrowerId: row.borrower_id || null,
    borrowerName: row.borrower_name,
    borrowerEmail: row.borrower_email,
    loanDate,
    promisedReturnDate,
    actualReturnDate,
    status: computeLoanStatus(promisedReturnDate, actualReturnDate),
    photoUri: row.photo_uri || null,
    latitude: row.latitude !== null && row.latitude !== undefined ? Number(row.latitude) : null,
    longitude: row.longitude !== null && row.longitude !== undefined ? Number(row.longitude) : null,
    notes: row.notes || "",
    createdAtMillis: new Date(row.created_at).getTime()
  };
}

function mapExtensionRow(row) {
  return {
    id: row.id,
    loanId: row.loan_id,
    itemName: row.item_name || "",
    requesterName: row.requester_name || "",
    requestedDate: normalizeDateField(row.requested_date),
    reason: row.reason,
    status: row.status,
    responseNote: row.response_note || null,
    createdAtMillis: new Date(row.created_at).getTime()
  };
}

module.exports = {
  computeLoanStatus,
  mapLoanRow,
  mapExtensionRow
};
