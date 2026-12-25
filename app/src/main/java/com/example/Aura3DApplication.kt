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
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicBoolean

@UnstableApi
class Aura3DApplication : Application() {

    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val spatialPersistDirty = AtomicBoolean(false)
    private val spatialPersistMutex = Mutex()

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
        database = AuraDatabase.getInstance(this)
        preferencesRepository = PreferencesRepository(this)
        spatialAudioEngine = SpatialAudioEngine(this, spatial8DAudioProcessor) {
            spatialPersistDirty.set(true)
            appScope.launch {
                if (!spatialPersistMutex.tryLock()) return@launch
                try {
                    while (spatialPersistDirty.getAndSet(false)) {
                        val latest = spatialAudioEngine.state.value
                        preferencesRepository.update { prefs ->
                            prefs.copy(
                                activeEqPresetId = latest.activePresetId,
                                activeEqPresetName = latest.activePresetName,
                                eqEnabled = latest.eqEnabled,
                                eqBandsDb = latest.bandsDb,
                                bassBoost = latest.bassBoost,
                                virtualizer3D = latest.virtualizer3D,
                                spatialWidth = latest.spatialWidth,
                                spatialAzimuthDeg = latest.spatialAzimuthDeg,
                                spatialElevationDeg = latest.spatialElevationDeg,
                                reverbMode = latest.reverbMode,
                                dolbyAtmosEnabled = latest.dolbyAtmosEnabled,
                                voiceClarityEnabled = latest.voiceClarityEnabled,
                                speakerChannelsEnabled = latest.speakerChannelsEnabled,
                                orbit8dEnabled = latest.orbit8dEnabled,
                                orbit8dSpeedDegPerSec = latest.orbit8dSpeedDegPerSec
                            )
                        }
                    }
                } finally {
                    spatialPersistMutex.unlock()
                }
            }
        }
        visualEnhancerController = VisualEnhancerController()
        mediaRepository = MediaRepository(this, database)
        playerEngine = AuraPlayerEngine(this)

        appScope.launch {
            val prefs = preferencesRepository.preferencesFlow.first()
            withContext(Dispatchers.Main.immediate) {
                if (!spatialAudioEngine.hasUserEdits) {
                    val current = spatialAudioEngine.state.value
                    spatialAudioEngine.restoreState(
                        current.copy(
                            activePresetId = prefs.activeEqPresetId,
                            activePresetName = prefs.activeEqPresetName,
                            eqEnabled = prefs.eqEnabled,
                            bandsDb = prefs.eqBandsDb,
                            bassBoost = prefs.bassBoost,
                            virtualizer3D = prefs.virtualizer3D,
                            spatialWidth = prefs.spatialWidth,
                            spatialAzimuthDeg = prefs.spatialAzimuthDeg,
                            spatialElevationDeg = prefs.spatialElevationDeg,
                            reverbMode = prefs.reverbMode,
                            dolbyAtmosEnabled = prefs.dolbyAtmosEnabled,
                            voiceClarityEnabled = prefs.voiceClarityEnabled,
                            speakerChannelsEnabled = prefs.speakerChannelsEnabled,
                            orbit8dEnabled = prefs.orbit8dEnabled,
                            orbit8dSpeedDegPerSec = prefs.orbit8dSpeedDegPerSec
                        )
                    )
                }
                visualEnhancerController.updateConfig(prefs.toVisualEnhancerConfig())
                playerEngine.seedInitialDecoders(prefs.decoderMode, prefs.audioDecoderMode)
            }
        }
    }
}
