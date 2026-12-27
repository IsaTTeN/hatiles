package io.github.isatten.hatiles

import android.app.Activity
import android.content.ActivityNotFoundException
import android.os.Bundle
import android.widget.Toast

/**
 * Has no screen: it only opens Home Assistant. Android lets widgets start nothing but a component
 * known beforehand, and what to open depends on what is on the phone when the button is pressed.
 */
class OpenHomeActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        try {
            startActivity(HomeApp.intent(this, Store.data.value))
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(this, R.string.home_missing, Toast.LENGTH_LONG).show()
        }
        finish()
    }
}
