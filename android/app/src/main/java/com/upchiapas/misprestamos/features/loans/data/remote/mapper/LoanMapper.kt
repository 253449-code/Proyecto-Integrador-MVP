package com.upchiapas.misprestamos.features.loans.data.remote.mapper

import com.upchiapas.misprestamos.core.database.entity.LoanEntity
import com.upchiapas.misprestamos.core.network.JsonParsers
import com.upchiapas.misprestamos.features.loans.data.remote.dto.LoanDto
import com.upchiapas.misprestamos.features.loans.domain.model.Loan

fun LoanDto.toDomain(): Loan {
    return Loan(
        id = id,
        itemName = itemName,
        description = description,
        lenderId = lenderId,
        lenderName = lenderName,
        borrowerId = borrowerId,
        borrowerName = borrowerName,
        borrowerEmail = borrowerEmail,
        loanDate = JsonParsers.parseLocalDate(loanDate),
        promisedReturnDate = JsonParsers.parseLocalDate(promisedReturnDate),
        actualReturnDate = JsonParsers.parseOptionalLocalDate(actualReturnDate),
        photoUri = JsonParsers.resolveMediaUrl(photoUri),
        latitude = latitude,
        longitude = longitude,
        notes = notes,
        createdAtMillis = JsonParsers.parseTimestampMillis(createdAt, createdAtMillis),
        returnLatitude = returnLatitude,
        returnLongitude = returnLongitude,
        lenderRating = lenderRating,
        borrowerRating = borrowerRating
    )
}

fun Loan.toEntity(): LoanEntity {
    return LoanEntity(
        id = id,
        itemName = itemName,
        description = description,
        lenderId = lenderId,
        lenderName = lenderName,
        borrowerId = borrowerId,
        borrowerName = borrowerName,
        borrowerEmail = borrowerEmail,
        loanDateIso = loanDate.toString(),
        promisedReturnDateIso = promisedReturnDate.toString(),
        actualReturnDateIso = actualReturnDate?.toString(),
        photoUri = photoUri,
        latitude = latitude,
        longitude = longitude,
        returnLatitude = returnLatitude,
        returnLongitude = returnLongitude,
        lenderRating = lenderRating,
        borrowerRating = borrowerRating,
        notes = notes,
        createdAtMillis = createdAtMillis
    )
}

fun LoanEntity.toDomain(): Loan {
    return Loan(
        id = id,
        itemName = itemName,
        description = description,
        lenderId = lenderId,
        lenderName = lenderName,
        borrowerId = borrowerId,
        borrowerName = borrowerName,
        borrowerEmail = borrowerEmail,
        loanDate = JsonParsers.parseLocalDate(loanDateIso),
        promisedReturnDate = JsonParsers.parseLocalDate(promisedReturnDateIso),
        actualReturnDate = JsonParsers.parseOptionalLocalDate(actualReturnDateIso),
        photoUri = photoUri,
        latitude = latitude,
        longitude = longitude,
        notes = notes,
        createdAtMillis = createdAtMillis,
        returnLatitude = returnLatitude,
        returnLongitude = returnLongitude,
        lenderRating = lenderRating,
        borrowerRating = borrowerRating
    )
}
