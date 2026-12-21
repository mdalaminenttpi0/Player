package com.example

import android.app.Application
import androidx.media3.common.util.UnstableApi
import com.example.audio.SpatialAudioEngine
import com.example.audio.SpectrumAnalyzerProcessor
import com.example.data.local.AuraDatabase
import com.example.data.local.PreferencesRepository
import com.example.data.repository.MediaRepository

@UnstableApi
class Aura3DApplication : Application() {

    lateinit var spectrumAnalyzerProcessor: SpectrumAnalyzerProcessor
        private set

    lateinit var spatialAudioEngine: SpatialAudioEngine
        private set

    lateinit var database: AuraDatabase
        private set

    lateinit var preferencesRepository: PreferencesRepository
        private set

    lateinit var mediaRepository: MediaRepository
        private set

    override fun onCreate() {
        super.onCreate()
        spectrumAnalyzerProcessor = SpectrumAnalyzerProcessor()
        spatialAudioEngine = SpatialAudioEngine(this)
        database = AuraDatabase.getInstance(this)
        preferencesRepository = PreferencesRepository(this)
        mediaRepository = MediaRepository(this, database)
    }
}
