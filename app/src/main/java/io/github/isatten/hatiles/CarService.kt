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
        override fun onCreateScreen(intent: Intent): Screen {
            CarAlert.dismiss(carContext)
            return CarGridScreen(carContext, 0)
        }

        override fun onNewIntent(intent: Intent) = CarAlert.dismiss(carContext)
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
        follow { data, notes -> data.carButtons.map { button ->
            phaseOf(button, data.states, data.offline).let { listOf(button, it, labelOf(button, it, data.states), notes[button.id]) }
        } }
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

    private fun image(button: ButtonConfig, phase: Phase): CarIcon {
        val own = imageOf(button, phase)?.let { Images.load(carContext, it, Images.SMALL) }
        return if (own != null) CarIcon.Builder(IconCompat.createWithBitmap(own)).build()
        else carContext.icon(drawableOf(button, phase))
    }

    private fun item(button: ButtonConfig, data: AppData): GridItem {
        val phase = phaseOf(button, data.states, data.offline)
        val text = Home.notes.value[button.id]?.label ?: labelOf(button, phase, data.states)
        return GridItem.Builder()
            .setTitle(button.name)
            .apply { if (text != null) setText(carContext.getString(text)) }
            .setImage(image(button, phase), GridItem.IMAGE_TYPE_LARGE)
            // A sensor has nothing to press, and an alarm only shows its state: a tap must not disarm it, and a code is not for typing at the wheel.
            .apply { if (!button.alarm && !button.viewOnly) setOnClickListener { press(button) } }
            .build()
    }

    private fun press(button: ButtonConfig) {
        // One tap, even for buttons that are protected on the phone. A bounce on the car
        // screen must not undo it, so taps are ignored until the last one is over.
        val note = Home.notes.value[button.id]
        if (note != Note.SENDING && note != Note.SENT) Home.press(carContext.applicationContext, button)
    }
}
