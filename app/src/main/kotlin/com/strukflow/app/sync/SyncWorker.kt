package com.strukflow.app.sync

import android.content.Context
import android.util.Log
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.strukflow.core.database.dao.TransactionDao
import com.strukflow.core.database.entity.TransactionEntity
import com.strukflow.core.database.preferences.UserPreferencesRepository
import com.strukflow.core.model.SyncStatus
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.flow.first

@HiltWorker
class SyncWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted params: WorkerParameters,
    private val dao: TransactionDao,
    private val preferencesRepository: UserPreferencesRepository,
    private val supabaseClient: SupabaseSyncClient
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val prefs = preferencesRepository.userPreferences.first()
        if (!prefs.isSignedIn) {
            return Result.success()
        }

        return runCatching {
            performSync(
                baseUrl = prefs.supabaseUrl,
                anonKey = prefs.supabaseAnonKey,
                accessToken = prefs.supabaseAccessToken,
                userId = prefs.supabaseUserId
            )
            Result.success()
        }.recoverCatching { err ->
            if (err is SupabaseUnauthorizedException && prefs.supabaseRefreshToken.isNotBlank()) {
                Log.i(TAG, "JWT expired, refreshing Supabase session...")
                val refreshed = supabaseClient.refreshSession(
                    baseUrl = prefs.supabaseUrl,
                    anonKey = prefs.supabaseAnonKey,
                    refreshToken = prefs.supabaseRefreshToken,
                    fallbackEmail = prefs.supabaseUserEmail
                )
                preferencesRepository.saveSupabaseSession(
                    accessToken = refreshed.accessToken,
                    refreshToken = refreshed.refreshToken.ifBlank { prefs.supabaseRefreshToken },
                    userId = refreshed.userId,
                    email = refreshed.email
                )
                performSync(
                    baseUrl = prefs.supabaseUrl,
                    anonKey = prefs.supabaseAnonKey,
                    accessToken = refreshed.accessToken,
                    userId = refreshed.userId
                )
                Result.success()
            } else {
                throw err
            }
        }.getOrElse { error ->
            Log.e(TAG, "Background sync failed", error)
            if (runAttemptCount < 3) Result.retry() else Result.failure()
        }
    }

    private suspend fun performSync(
        baseUrl: String,
        anonKey: String,
        accessToken: String,
        userId: String
    ) {
        // 1. Push pending local transactions to Supabase
        val pending = dao.getPendingSync()
        if (pending.isNotEmpty()) {
            val dtos = pending.map { entity ->
                RemoteTransactionDto(
                    id = entity.id,
                    userId = userId,
                    merchantName = entity.merchantName,
                    amount = entity.amount,
                    type = entity.type,
                    category = entity.category,
                    transactionDate = entity.transactionDate,
                    itemsJson = entity.itemsJson,
                    note = entity.note,
                    isDeleted = entity.isDeleted,
                    updatedAt = entity.updatedAt
                )
            }
            supabaseClient.upsertTransactions(
                baseUrl = baseUrl,
                anonKey = anonKey,
                accessToken = accessToken,
                items = dtos
            )
            pending.forEach { entity ->
                dao.updateSyncStatus(
                    id = entity.id,
                    status = SyncStatus.SYNCED.name,
                    userId = userId
                )
            }
        }

        // 2. Pull remote transactions & apply Last-Write-Wins (LWW)
        val remoteList = supabaseClient.fetchUserTransactions(
            baseUrl = baseUrl,
            anonKey = anonKey,
            accessToken = accessToken,
            userId = userId
        )
        remoteList.forEach { remote ->
            val local = dao.getById(remote.id)
            if (SyncConflictResolver.shouldAcceptRemote(local, remote.updatedAt)) {
                dao.upsert(
                    TransactionEntity(
                        id = remote.id,
                        userId = remote.userId,
                        merchantName = remote.merchantName,
                        amount = remote.amount,
                        type = remote.type,
                        category = remote.category,
                        transactionDate = remote.transactionDate,
                        itemsJson = remote.itemsJson,
                        note = remote.note,
                        receiptLocalPath = local?.receiptLocalPath,
                        syncStatus = SyncStatus.SYNCED.name,
                        isDeleted = remote.isDeleted,
                        updatedAt = remote.updatedAt
                    )
                )
            }
        }

        preferencesRepository.setLastSyncedAt(System.currentTimeMillis())
    }

    companion object {
        private const val TAG = "SyncWorker"
    }
}

