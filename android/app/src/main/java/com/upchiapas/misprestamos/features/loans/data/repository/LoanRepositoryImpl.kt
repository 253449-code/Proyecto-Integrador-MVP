package com.upchiapas.misprestamos.features.loans.data.repository

import com.upchiapas.misprestamos.core.database.dao.LoanDao
import com.upchiapas.misprestamos.core.network.ApiErrorMapper
import com.upchiapas.misprestamos.core.network.JsonParsers
import com.upchiapas.misprestamos.core.network.MediaUploadRepository
import com.upchiapas.misprestamos.core.network.NetworkResult
import com.upchiapas.misprestamos.features.loans.data.remote.api.LoanApi
import com.upchiapas.misprestamos.features.loans.data.remote.dto.CreateLoanRequestDto
import com.upchiapas.misprestamos.features.loans.data.remote.dto.LoanDto
import com.upchiapas.misprestamos.features.loans.data.remote.dto.RateLoanRequestDto
import com.upchiapas.misprestamos.features.loans.data.remote.dto.ReturnLoanRequestDto
import com.upchiapas.misprestamos.features.loans.data.remote.dto.UpdateLoanRequestDto
import com.upchiapas.misprestamos.features.loans.data.remote.mapper.toDomain
import com.upchiapas.misprestamos.features.loans.data.remote.mapper.toEntity
import com.upchiapas.misprestamos.features.loans.domain.model.Loan
import com.upchiapas.misprestamos.features.loans.domain.repository.LoanRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json
import retrofit2.HttpException
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class LoanRepositoryImpl @Inject constructor(
    private val loanApi: LoanApi,
    private val loanDao: LoanDao,
    private val mediaUploadRepository: MediaUploadRepository,
    private val apiErrorMapper: ApiErrorMapper,
    private val json: Json
) : LoanRepository {

    override fun observeCachedLoans(): Flow<List<Loan>> {
        return loanDao.observeAllLoans().map { entities ->
            entities.map { it.toDomain() }
        }
    }

    override suspend fun syncLoans(): NetworkResult<List<Loan>> {
        return try {
            val raw = loanApi.getLoans(includeReturned = true)
            val dtos = JsonParsers.decodeList<LoanDto>(json, raw, "loans", "data")
            val loans = dtos.map { it.toDomain() }
            loanDao.replaceAll(loans.map { it.toEntity() })
            NetworkResult.Success(loans)
        } catch (t: Throwable) {
            apiErrorMapper.map(t)
        }
    }

    override suspend fun getLoanById(id: String): NetworkResult<Loan> {
        return try {
            val raw = loanApi.getLoanById(id)
            val dto = JsonParsers.decodeObject<LoanDto>(json, raw, "loan", "data")
            val loan = dto.toDomain()
            loanDao.upsert(loan.toEntity())
            NetworkResult.Success(loan)
        } catch (t: Throwable) {
            val cached = loanDao.getLoanById(id)?.toDomain()
            if (cached != null) {
                NetworkResult.Success(cached)
            } else {
                apiErrorMapper.map(t)
            }
        }
    }

    override suspend fun createLoan(
        itemName: String,
        description: String,
        borrowerName: String,
        borrowerEmail: String,
        loanDate: LocalDate,
        promisedReturnDate: LocalDate,
        photoUri: String?,
        latitude: Double?,
        longitude: Double?,
        notes: String
    ): NetworkResult<Loan> {
        return try {
            val uploadedPhotoUrl = mediaUploadRepository.uploadPhotoIfLocal(photoUri)
            val raw = loanApi.createLoan(
                CreateLoanRequestDto(
                    itemName = itemName.trim(),
                    description = description.trim(),
                    borrowerName = borrowerName.trim(),
                    borrowerEmail = borrowerEmail.trim(),
                    loanDate = loanDate.toString(),
                    promisedReturnDate = promisedReturnDate.toString(),
                    photoUri = uploadedPhotoUrl,
                    latitude = latitude,
                    longitude = longitude,
                    notes = notes.trim()
                )
            )
            val dto = JsonParsers.decodeObject<LoanDto>(json, raw, "loan", "data")
            val loan = dto.toDomain()
            loanDao.upsert(loan.toEntity())
            NetworkResult.Success(loan)
        } catch (t: Throwable) {
            apiErrorMapper.map(t)
        }
    }

    override suspend fun updateLoan(
        id: String,
        itemName: String,
        description: String,
        borrowerName: String,
        borrowerEmail: String,
        promisedReturnDate: LocalDate,
        notes: String
    ): NetworkResult<Loan> {
        return try {
            val raw = loanApi.updateLoan(
                id = id,
                request = UpdateLoanRequestDto(
                    itemName = itemName.trim(),
                    description = description.trim(),
                    borrowerName = borrowerName.trim(),
                    borrowerEmail = borrowerEmail.trim(),
                    promisedReturnDate = promisedReturnDate.toString(),
                    notes = notes.trim()
                )
            )
            val dto = JsonParsers.decodeObject<LoanDto>(json, raw, "loan", "data")
            val loan = dto.toDomain()
            loanDao.upsert(loan.toEntity())
            NetworkResult.Success(loan)
        } catch (t: Throwable) {
            apiErrorMapper.map(t)
        }
    }

    override suspend fun markAsReturned(
        id: String,
        actualReturnDate: LocalDate,
        latitude: Double?,
        longitude: Double?
    ): NetworkResult<Loan> {
        return try {
            val raw = loanApi.markAsReturned(
                id = id,
                request = ReturnLoanRequestDto(
                    actualReturnDate = actualReturnDate.toString(),
                    latitude = latitude,
                    longitude = longitude
                )
            )
            val dto = JsonParsers.decodeObject<LoanDto>(json, raw, "loan", "data")
            val loan = dto.toDomain()
            loanDao.upsert(loan.toEntity())
            NetworkResult.Success(loan)
        } catch (t: Throwable) {
            apiErrorMapper.map(t)
        }
    }

    override suspend fun rateLoan(id: String, rating: Int): NetworkResult<Loan> {
        return try {
            val raw = loanApi.rateLoan(id = id, request = RateLoanRequestDto(rating = rating))
            val dto = JsonParsers.decodeObject<LoanDto>(json, raw, "loan", "data")
            val loan = dto.toDomain()
            loanDao.upsert(loan.toEntity())
            NetworkResult.Success(loan)
        } catch (t: Throwable) {
            apiErrorMapper.map(t)
        }
    }

    override suspend fun deleteLoan(id: String): NetworkResult<Unit> {
        return try {
            val response = loanApi.deleteLoan(id)
            if (!response.isSuccessful) {
                throw HttpException(response)
            }
            loanDao.deleteById(id)
            NetworkResult.Success(Unit)
        } catch (t: Throwable) {
            apiErrorMapper.map(t)
        }
    }
}
