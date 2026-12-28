package com.example.data

import android.content.Context
import com.example.data.local.PreferencesRepository
import com.example.data.local.ReelVaultDatabase
import com.example.data.media.AudioExtractor
import com.example.data.media.DownloadQueueManager
import com.example.data.media.MediaStoreWriter
import com.example.data.network.ExtractionCoordinator
import com.example.data.network.NativeInstagramParser
import com.example.data.network.SelfHostedApiClient
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

class ReelVaultContainer(context: Context) {
    private val appContext = context.applicationContext

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 16)
    val events: SharedFlow<String> = _events.asSharedFlow()

    val database: ReelVaultDatabase = ReelVaultDatabase.getInstance(appContext)
    val preferencesRepository = PreferencesRepository(appContext)
    val mediaStoreWriter = MediaStoreWriter(appContext)
    val audioExtractor = AudioExtractor(appContext, mediaStoreWriter)

    val selfHostedApiClient = SelfHostedApiClient()
    val nativeInstagramParser = NativeInstagramParser()
    val profileLoader = com.example.data.network.InstagramProfileLoader(
        preferencesRepository = preferencesRepository
    )
    val extractionCoordinator = ExtractionCoordinator(
        preferencesRepository = preferencesRepository,
        selfHostedApiClient = selfHostedApiClient,
        nativeInstagramParser = nativeInstagramParser
    )

    val downloadQueueManager = DownloadQueueManager(
        context = appContext,
        taskDao = database.downloadTaskDao(),
        libraryDao = database.libraryItemDao(),
        preferencesRepository = preferencesRepository,
        mediaStoreWriter = mediaStoreWriter,
        audioExtractor = audioExtractor,
        onEventMessage = { message -> _events.tryEmit(message) }
    )
}
