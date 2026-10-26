package com.antoninofaro.welcometool.di

import android.content.Context
import com.antoninofaro.welcometool.data.local.AppDatabase
import com.antoninofaro.welcometool.data.local.dao.AreaSyncStateDao
import com.antoninofaro.welcometool.data.local.dao.ChangesetDao
import com.antoninofaro.welcometool.data.local.dao.UserDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {
    @Singleton
    @Provides
    fun provideAppDatabase(@ApplicationContext context: Context): AppDatabase {
        return AppDatabase.getDatabase(context)
    }

    @Singleton
    @Provides
    fun provideUserDao(appDatabase: AppDatabase): UserDao = appDatabase.userDao()

    @Singleton
    @Provides
    fun provideChangesetDao(appDatabase: AppDatabase): ChangesetDao =
        appDatabase.changesetDao()

    @Singleton
    @Provides
    fun provideAreaSyncStateDao(appDatabase: AppDatabase): AreaSyncStateDao =
        appDatabase.areaSyncStateDao()
}