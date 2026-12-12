package com.waveglass.player

import android.app.Application
import com.waveglass.player.data.download.OfflineDownloadManager
import com.waveglass.player.data.local.LocalMediaScanner
import com.waveglass.player.data.local.WaveDatabase
import com.waveglass.player.data.wave.MyWaveEngine
import com.waveglass.player.data.youtube.InnerTubeClient
import com.waveglass.player.player.EqualizerEngine
import com.waveglass.player.player.PlayerController

class WaveGlassApp : Application() {
    lateinit var database: WaveDatabase
        private set
    lateinit var innerTubeClient: InnerTubeClient
        private set
    lateinit var localMediaScanner: LocalMediaScanner
        private set
    lateinit var myWaveEngine: MyWaveEngine
        private set
    lateinit var downloadManager: OfflineDownloadManager
        private set
    lateinit var equalizerEngine: EqualizerEngine
        private set
    lateinit var playerController: PlayerController
        private set

    override fun onCreate() {
        super.onCreate()
        database = WaveDatabase.getInstance(this)
        innerTubeClient = InnerTubeClient()
        localMediaScanner = LocalMediaScanner(this)
        downloadManager = OfflineDownloadManager(this, database.trackDao(), innerTubeClient)
        myWaveEngine = MyWaveEngine(database.trackDao(), innerTubeClient, localMediaScanner)
        equalizerEngine = EqualizerEngine(this)
        playerController = PlayerController(this, innerTubeClient, database.trackDao(), myWaveEngine)
    }
}
