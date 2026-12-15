package com.example.di

import android.content.Context
import com.example.core.gameapi.DefaultGameRegistry
import com.example.core.gameapi.GameRegistry
import com.example.core.resources.AndroidDrawableResourceValidator
import com.example.data.local.database.JamBaziDatabase
import com.example.data.local.preferences.jamBaziPreferencesDataStore
import com.example.data.repository.DataStoreAppPreferencesRepository
import com.example.data.repository.RoomGameConfigPresetRepository
import com.example.data.repository.RoomLocalPlayerProfileRepository
import com.example.domain.repository.AppPreferencesRepository
import com.example.domain.repository.GameConfigPresetRepository
import com.example.domain.repository.LocalPlayerProfileRepository

/**
 * ظرف تزریق وابستگی سبک (Constructor Injection) در سطح فرایند برنامه.
 * مالک نمونه‌های یکتای پایگاه‌داده Room، DataStore و مخازن داده است.
 */
interface AppContainer {
    val gameRegistry: GameRegistry
    val database: JamBaziDatabase
    val localPlayerProfileRepository: LocalPlayerProfileRepository
    val gameConfigPresetRepository: GameConfigPresetRepository
    val appPreferencesRepository: AppPreferencesRepository
}

class DefaultAppContainer(context: Context) : AppContainer {

    private val appContext: Context = context.applicationContext

    override val gameRegistry: GameRegistry by lazy {
        DefaultGameRegistry.create(
            drawableResourceValidator = AndroidDrawableResourceValidator(appContext)
        )
    }

    override val database: JamBaziDatabase by lazy {
        JamBaziDatabase.create(appContext)
    }

    override val localPlayerProfileRepository: LocalPlayerProfileRepository by lazy {
        RoomLocalPlayerProfileRepository(database.localPlayerProfileDao())
    }

    override val gameConfigPresetRepository: GameConfigPresetRepository by lazy {
        RoomGameConfigPresetRepository(database.savedGameConfigPresetDao())
    }

    override val appPreferencesRepository: AppPreferencesRepository by lazy {
        DataStoreAppPreferencesRepository(appContext.jamBaziPreferencesDataStore)
    }
}
