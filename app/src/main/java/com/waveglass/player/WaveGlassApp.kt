package com.waveglass.player

import android.app.Application
import android.content.Intent
import com.waveglass.player.data.download.OfflineDownloadManager
import com.waveglass.player.data.local.LocalMediaScanner
import com.waveglass.player.data.local.WaveDatabase
import com.waveglass.player.data.wave.MyWaveEngine
import com.waveglass.player.data.lyrics.LyricsRepository
import com.waveglass.player.data.youtube.InnerTubeClient
import com.waveglass.player.player.EqualizerEngine
import com.waveglass.player.player.PlayerController
import java.io.PrintWriter
import java.io.StringWriter
import kotlin.system.exitProcess

class WaveGlassApp : Application() {
    lateinit var database: WaveDatabase
        private set
    lateinit var innerTubeClient: InnerTubeClient
        private set
    lateinit var lyricsRepository: LyricsRepository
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
        Thread.setDefaultUncaughtExceptionHandler { _, throwable ->
            val sw = StringWriter()
            throwable.printStackTrace(PrintWriter(sw))
            val intent = Intent(this, CrashActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                putExtra("stacktrace", sw.toString())
            }
            startActivity(intent)
            exitProcess(1)
        }

        database = WaveDatabase.getInstance(this)
        innerTubeClient = InnerTubeClient()
        lyricsRepository = LyricsRepository()
        localMediaScanner = LocalMediaScanner(this)
        downloadManager = OfflineDownloadManager(this, database.trackDao(), innerTubeClient)
        myWaveEngine = MyWaveEngine(database.trackDao(), innerTubeClient, localMediaScanner)
        equalizerEngine = EqualizerEngine(this)
        playerController = PlayerController(this, innerTubeClient, database.trackDao(), myWaveEngine)
    }
}
