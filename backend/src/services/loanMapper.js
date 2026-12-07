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
    returnLatitude:
      row.return_latitude !== null && row.return_latitude !== undefined
        ? Number(row.return_latitude)
        : null,
    returnLongitude:
      row.return_longitude !== null && row.return_longitude !== undefined
        ? Number(row.return_longitude)
        : null,
    lenderRating:
      row.lender_rating !== null && row.lender_rating !== undefined
        ? Number(row.lender_rating)
        : null,
    borrowerRating:
      row.borrower_rating !== null && row.borrower_rating !== undefined
        ? Number(row.borrower_rating)
        : null,
    catalogItemId: row.catalog_item_id || null,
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

function mapCatalogItemRow(row) {
  return {
    id: row.id,
    title: row.title,
    category: row.category || "General",
    condition: row.condition || "Buen estado",
    specifications: row.specifications || "",
    ownerId: row.owner_id,
    ownerName: row.owner_name || "",
    ownerEmail: row.owner_email || "",
    photoUri: row.photo_uri || null,
    locationLabel: row.location_label || null,
    latitude: row.latitude !== null && row.latitude !== undefined ? Number(row.latitude) : null,
    longitude: row.longitude !== null && row.longitude !== undefined ? Number(row.longitude) : null,
    availability: row.availability || "AVAILABLE",
    requestedById: row.requested_by_id || null,
    requestedByEmail: row.requested_by_email || null,
    receptionStatus: row.reception_status || "PENDING",
    createdAtMillis: row.created_at ? new Date(row.created_at).getTime() : Date.now()
  };
}

module.exports = {
  computeLoanStatus,
  mapLoanRow,
  mapExtensionRow,
  mapCatalogItemRow
};
