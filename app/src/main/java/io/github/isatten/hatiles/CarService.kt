package io.github.isatten.hatiles

import android.content.Intent
import android.content.pm.ApplicationInfo
import androidx.annotation.DrawableRes
import androidx.car.app.CarAppService
import androidx.car.app.CarContext
import androidx.car.app.Screen
import androidx.car.app.Session
import androidx.car.app.constraints.ConstraintManager
import androidx.car.app.model.Action
import androidx.car.app.model.CarIcon
import androidx.car.app.model.GridItem
import androidx.car.app.model.GridTemplate
import androidx.car.app.model.ItemList
import androidx.car.app.model.MessageTemplate
import androidx.car.app.model.Template
import androidx.car.app.validation.HostValidator
import androidx.core.graphics.drawable.IconCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

/** The buttons in Android Auto, drawn by the car from Google's templates. */
class CarService : CarAppService() {
    override fun createHostValidator(): HostValidator =
        if (applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0) {
            HostValidator.ALLOW_ALL_HOSTS_VALIDATOR
        } else {
            // Google's signed hosts; despite the name, it is the list its documentation says to use.
            HostValidator.Builder(this).addAllowedHosts(androidx.car.app.R.array.hosts_allowlist_sample).build()
        }

    override fun onCreateSession() = object : Session() {
        override fun onCreateScreen(intent: Intent): Screen = CarGridScreen(carContext, 0)
    }
}

private fun CarContext.icon(@DrawableRes id: Int) = CarIcon.Builder(IconCompat.createWithResource(this, id)).build()

/** Redraws the screen whenever what it shows changes, and keeps the states fresh while visible. */
private fun <T> Screen.follow(shown: (AppData, Map<String, Note>) -> T) {
    lifecycleScope.launch {
        repeatOnLifecycle(Lifecycle.State.STARTED) {
            launch { combine(Store.data, Home.notes, shown).distinctUntilChanged().collect { invalidate() } }
            while (true) {
                Home.refresh()
                delay(10_000)
            }
        }
    }
}

/** Grid of buttons from [offset] on; cars limit how many fit, so the rest go behind "More". */
class CarGridScreen(carContext: CarContext, private val offset: Int) : Screen(carContext) {
    init {
        follow { data, notes -> data.carButtons.map { Triple(it, phaseOf(it, data.states, data.offline), notes[it.id]) } }
    }

    // The replacement of setTitle and setHeaderAction would leave out cars below API level 7.
    @Suppress("DEPRECATION")
    override fun onGetTemplate(): Template {
        val data = Store.data.value
        val buttons = data.carButtons.drop(offset)
        val header = if (offset == 0) Action.APP_ICON else Action.BACK
        if (buttons.isEmpty()) {
            return MessageTemplate.Builder(carContext.getString(R.string.car_empty))
                .setTitle(carContext.getString(R.string.app_name)).setHeaderAction(header).build()
        }
        val limit = carContext.getCarService(ConstraintManager::class.java)
            .getContentLimit(ConstraintManager.CONTENT_LIMIT_TYPE_GRID)
        val shown = if (buttons.size <= limit) buttons else buttons.take(limit - 1)
        val list = ItemList.Builder()
        shown.forEach { list.addItem(item(it, data)) }
        if (shown.size < buttons.size) {
            list.addItem(
                GridItem.Builder().setTitle(carContext.getString(R.string.car_more))
                    .setImage(carContext.icon(R.drawable.ic_logo), GridItem.IMAGE_TYPE_LARGE)
                    .setOnClickListener { screenManager.push(CarGridScreen(carContext, offset + shown.size)) }
                    .build(),
            )
        }
        return GridTemplate.Builder().setTitle(carContext.getString(R.string.app_name))
            .setHeaderAction(header).setSingleList(list.build()).build()
    }

    private fun item(button: ButtonConfig, data: AppData): GridItem {
        val phase = phaseOf(button, data.states, data.offline)
        val text = Home.notes.value[button.id]?.label ?: labelOf(button.icon, phase)
        return GridItem.Builder()
            .setTitle(button.name)
            .apply { if (text != null) setText(carContext.getString(text)) }
            .setImage(carContext.icon(drawableOf(button.icon, phase)), GridItem.IMAGE_TYPE_LARGE)
            .setOnClickListener {
                if (button.hold) screenManager.push(CarConfirmScreen(carContext, button))
                else Home.press(carContext.applicationContext, button)
            }
            .build()
    }
}

/** Cars have no press-and-hold: protected buttons ask on a second screen instead. */
class CarConfirmScreen(carContext: CarContext, private val button: ButtonConfig) : Screen(carContext) {
    private var ready = false

    init {
        lifecycleScope.launch {
            // Always decide on the current state, not on what the grid last drew.
            Home.refresh()
            ready = true
            invalidate()
        }
        follow { data, _ -> phaseOf(button, data.states, data.offline) }
    }

    @Suppress("DEPRECATION")
    override fun onGetTemplate(): Template {
        val data = Store.data.value
        val phase = phaseOf(button, data.states, data.offline)
        val blocked = button.watched != null && data.offline
        val message = when {
            !ready -> R.string.confirm_checking
            blocked -> if (data.authFailed) R.string.note_auth else R.string.note_offline
            else -> labelOf(button.icon, phase)
        }?.let(carContext::getString) ?: button.name
        val template = MessageTemplate.Builder(message).setTitle(button.name).setHeaderAction(Action.BACK)
        if (!ready) return template.setLoading(true).build()
        template.setIcon(carContext.icon(drawableOf(button.icon, phase)))
        if (!blocked) {
            template.addAction(
                Action.Builder().setTitle(carContext.getString(R.string.car_confirm)).setOnClickListener {
                    Home.press(carContext.applicationContext, button)
                    screenManager.pop()
                }.build(),
            )
        }
        return template.addAction(
            Action.Builder().setTitle(carContext.getString(R.string.cancel)).setOnClickListener { screenManager.pop() }.build(),
        ).build()
    }
}
