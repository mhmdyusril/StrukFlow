package com.strukflow.core.database.di

import android.content.Context
import androidx.room.Room
import com.strukflow.core.database.StrukFlowDatabase
import com.strukflow.core.database.dao.TransactionDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): StrukFlowDatabase =
        Room.databaseBuilder(
            context,
            StrukFlowDatabase::class.java,
            "strukflow.db"
        )
            .addMigrations(StrukFlowDatabase.MIGRATION_1_2)
            .fallbackToDestructiveMigration()
            .build()

    @Provides
    fun provideTransactionDao(db: StrukFlowDatabase): TransactionDao = db.transactionDao()
}
