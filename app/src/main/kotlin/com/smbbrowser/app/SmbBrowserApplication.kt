package com.smbbrowser.app

import android.app.Application
import android.content.Context
import com.smbbrowser.app.data.archive.ZipArchiveReader
import com.smbbrowser.app.data.media.MediaPrewarmIndexer
import com.smbbrowser.app.data.media.SharedPrefsPrewarmCooldownStore
import com.smbbrowser.app.data.media.ThumbnailLoader
import com.smbbrowser.app.data.smb.LanScanner
import com.smbbrowser.app.data.smb.SmbClientManager
import com.smbbrowser.app.data.storage.AppSettingsRepository
import com.smbbrowser.app.data.storage.FavoritesRepository
import com.smbbrowser.app.data.storage.RecentFilesRepository
import com.smbbrowser.app.data.storage.ServerRepository
import com.smbbrowser.app.data.plugin.PluginManager
import com.smbbrowser.app.data.transfer.TransferManager
import com.smbbrowser.app.data.update.AppUpdateManager

/**
 * Application-scoped dependency container so repositories, SMB client,
 * transfer queue, and thumbnail caches survive Activity/UI recreations
 * without leaking or duplicating instances.
 */
class AppContainer(appContext: Context) {
    val serverRepository = ServerRepository(appContext)
    val settingsRepository = AppSettingsRepository(appContext)
    val favoritesRepository = FavoritesRepository(appContext)
    val recentFilesRepository = RecentFilesRepository(appContext)
    val smbClient = SmbClientManager()
    val thumbnailLoader = ThumbnailLoader(appContext, smbClient)
    val mediaPrewarmIndexer = MediaPrewarmIndexer(
        smbClient = smbClient,
        recentFilesRepository = recentFilesRepository,
        thumbnailLoader = thumbnailLoader,
        cooldownStore = SharedPrefsPrewarmCooldownStore(appContext),
    )
    val lanScanner = LanScanner()
    val transferManager = TransferManager(appContext, smbClient, settingsRepository)
    val appUpdateManager = AppUpdateManager(appContext, settingsRepository)
    val pluginManager = PluginManager(appContext)
    val zipArchiveReader = ZipArchiveReader(
        context = appContext,
        smbClient = smbClient,
        settingsRepository = settingsRepository,
        transferManager = transferManager,
        archivePluginProvider = { pluginManager.loadArchiveService() },
    )
}

class SmbBrowserApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(applicationContext)
    }

    companion object {
        fun containerOf(context: Context): AppContainer {
            val app = context.applicationContext as? SmbBrowserApplication
            return app?.container ?: AppContainer(context.applicationContext)
        }
    }
}
