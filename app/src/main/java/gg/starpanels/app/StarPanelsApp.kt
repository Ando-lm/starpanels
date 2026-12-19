package gg.starpanels.app

import android.app.Application
import android.content.Context
import gg.starpanels.app.alerts.AlertNotifier
import gg.starpanels.app.data.StarPanelsRepository

class AppContainer(context: Context) {
    val notifier = AlertNotifier(context)
    val repository = StarPanelsRepository(context, notifier)

    init {
        repository.start()
    }
}

class StarPanelsApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
