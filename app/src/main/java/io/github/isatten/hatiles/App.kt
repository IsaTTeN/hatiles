package io.github.isatten.hatiles

import android.app.Application
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/** Loads the stored data and redraws the widgets whenever something they show changes. */
class App : Application() {
    override fun onCreate() {
        super.onCreate()
        Store.init(this)
        Home.scope.launch {
            combine(Store.data, Home.notes) { data, notes -> data to notes }
                .distinctUntilChanged()
                .collect { updateWidgets(this@App) }
        }
        Home.scope.launch { Home.arrivals.collectLatest { CarAlert.showIfInCar(this@App, it) } }
        Home.scope.launch {
            Store.data.map(::blinkTimes).distinctUntilChanged().collectLatest { times ->
                for (time in times) {
                    val wait = time - System.currentTimeMillis()
                    if (wait <= 0) continue
                    // The delay is exact but stops with the process; the worker is what survives.
                    Sync.blinkIn(this@App, wait)
                    delay(wait)
                    tick()
                }
            }
        }
    }

    private suspend fun tick() {
        Home.clock.value = System.currentTimeMillis()
        updateWidgets(this)
    }

    /** The language of the app or the phone may have changed. */
    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        Home.scope.launch { updateWidgets(this@App) }
    }
}

/** Brings the live connection back after a restart or an update of the app. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED && intent.action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        LiveService.sync(context)
    }
}
