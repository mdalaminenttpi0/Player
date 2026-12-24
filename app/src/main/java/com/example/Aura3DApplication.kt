package com.example

import android.app.Application
import androidx.media3.common.util.UnstableApi
import com.example.audio.Spatial8DAudioProcessor
import com.example.audio.SpatialAudioEngine
import com.example.audio.SpectrumAnalyzerProcessor
import com.example.data.local.AuraDatabase
import com.example.data.local.PreferencesRepository
import com.example.data.repository.MediaRepository
import com.example.media.AuraPlayerEngine
import com.example.video.VisualEnhancerController
import kotlinx.coroutines.flow.MutableStateFlow

@UnstableApi
class Aura3DApplication : Application() {

    lateinit var spatial8DAudioProcessor: Spatial8DAudioProcessor
        private set

    lateinit var spectrumAnalyzerProcessor: SpectrumAnalyzerProcessor
        private set

    lateinit var spatialAudioEngine: SpatialAudioEngine
        private set

    lateinit var visualEnhancerController: VisualEnhancerController
        private set

    val activeVideoDecoderFlow = MutableStateFlow("Auto")
    val activeAudioDecoderFlow = MutableStateFlow("Auto")

    lateinit var database: AuraDatabase
        private set

    lateinit var preferencesRepository: PreferencesRepository
        private set

    lateinit var mediaRepository: MediaRepository
        private set

    lateinit var playerEngine: AuraPlayerEngine
        private set

    override fun onCreate() {
        super.onCreate()
        spatial8DAudioProcessor = Spatial8DAudioProcessor()
        spectrumAnalyzerProcessor = SpectrumAnalyzerProcessor()
        spatialAudioEngine = SpatialAudioEngine(this, spatial8DAudioProcessor)
        visualEnhancerController = VisualEnhancerController()
        database = AuraDatabase.getInstance(this)
        preferencesRepository = PreferencesRepository(this)
        mediaRepository = MediaRepository(this, database)
        playerEngine = AuraPlayerEngine(this)
    }
}
