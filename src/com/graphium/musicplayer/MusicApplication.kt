package com.graphium.musicplayer

import android.app.Application
import com.graphium.musicplayer.data.MediaLibraryRepository
import com.graphium.musicplayer.data.UserDataStore
import com.graphium.musicplayer.playback.AudioEffectManager
import com.graphium.musicplayer.playback.MusicPlayerController

class MusicApplication : Application() {

    lateinit var dataStore: UserDataStore
        private set

    lateinit var libraryRepository: MediaLibraryRepository
        private set

    lateinit var audioEffectManager: AudioEffectManager
        private set

    lateinit var playerController: MusicPlayerController
        private set

    override fun onCreate() {
        super.onCreate()
        dataStore = UserDataStore(this)
        libraryRepository = MediaLibraryRepository(this)
        audioEffectManager = AudioEffectManager(dataStore.equalizerState.value)
        playerController = MusicPlayerController(
            context = this,
            dataStore = dataStore,
            repository = libraryRepository,
            audioEffectManager = audioEffectManager,
        )
    }
}
