![HAtiles: home screen widgets for Home Assistant](docs/banner.png)

# HAtiles

Android home screen widgets for Home Assistant: up to nine buttons (3 × 3) with icons that
show the real state of garage doors, doors, locks, lights and switches.

- **Hold to confirm.** A protected button opens an overlay where a ring fills while you hold
  it (2 seconds by default). Android only delivers plain taps to widgets, hence the overlay.
- **Separate state and action.** A garage can be driven by a relay (`switch`) and show the
  state of a sensor (`binary_sensor`). A relay alone never pretends to know if a door is open.
- **Each action is sent once.** It is never retried, because repeating a toggle would undo it.
- **Local and external URL**, tried in that order. The token is encrypted with the Android Keystore.
- **Real time (optional)** through a permanent WebSocket connection. Otherwise the widgets
  refresh when pressed and about every 15 minutes.
- **Android Auto.** The same buttons on the car screen. Cars have no press-and-hold, so protected
  buttons ask for confirmation instead.

Requires Android 12 or later. Available in English and Spanish.

## Setup

1. Create a long-lived access token in Home Assistant (your profile › Security).
2. Open the app, enter the URL and the token, and tap *Save and test*.
3. Tap *Add widget*, or add it from the launcher, and choose its buttons.

With a plain `http` local URL, a server at that same address on another Wi-Fi network could
capture the token. Leave the local URL empty and use only `https` if that is a concern.

## Android Auto

Android Auto only lists this kind of app in a real car when it was installed from Google Play; an
internal test track is enough. To try it without a car, use the
[Desktop Head Unit](https://developer.android.com/training/cars/testing/dhu).

## Development

```
./gradlew testDebugUnitTest assembleDebug lintDebug
```

The APK is left in `app/build/outputs/apk/debug/`, and pictures of the widget drawn by the
tests in `app/build/widget-*.png`.

Icons are generated; edit `tools/Icons.java` and run:

```
java tools/Icons.java app/src/main/res/drawable build/pages
```

It also writes the pages that `docs/icon.png` (512 × 512) and `docs/banner.png` (1280 × 640) are
screenshots of.

---

HAtiles is an independent project, not affiliated with or endorsed by Home Assistant.
