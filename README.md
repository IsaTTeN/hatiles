<p align="center">
  <img src="docs/banner.png" alt="HAtiles: home screen widgets for Home Assistant">
</p>

<p align="center">
  <img src="https://img.shields.io/badge/Android-12%2B-3DDC84?logo=android&logoColor=white" alt="Android 12 or later">
  <img src="https://img.shields.io/badge/Android%20Auto-supported-3DDC84?logo=androidauto&logoColor=white" alt="Android Auto">
  <img src="https://img.shields.io/badge/Home%20Assistant-widgets-18BCF2?logo=homeassistant&logoColor=white" alt="Home Assistant">
  <img src="https://img.shields.io/badge/Kotlin-Compose%20%2B%20Glance-7F52FF?logo=kotlin&logoColor=white" alt="Kotlin, Compose and Glance">
  <a href="LICENSE"><img src="https://img.shields.io/badge/License-GPL--3.0-blue" alt="GPL-3.0 license"></a>
</p>

**HAtiles** puts your garage, doors, locks, alarm, lights and appliances on the home screen of your phone. Each icon
shows the real state of what it controls, and pressing it acts on it.

<p align="center">
  <img src="docs/play/en/screenshot-1.png" width="24%" alt="A widget with nine buttons">
  <img src="docs/play/en/screenshot-2.png" width="24%" alt="Holding a button to confirm">
  <img src="docs/play/en/screenshot-3.png" width="24%" alt="The window of a smart lock">
  <img src="docs/play/en/screenshot-5.png" width="24%" alt="Arranging the buttons of a widget">
</p>

## ✨ Features

- 🧩 **Up to twelve buttons per widget**, in rows of three or four, and as many widgets as you want.
  A button can move from one widget to another with all its settings.
- ⏱️ **Hold to confirm.** Protected buttons open a window with a ring that fills while you hold it,
  so nothing opens by accident from a pocket.
- 🔐 **Made for smart locks.** Locked, closed but unlocked, and open are three different states, the
  last one from an optional door sensor. Open the door or unlock it by holding; lock it with a tap,
  which is refused while the door is open.
- 🚨 **Alarms.** Arm with a tap; disarm by holding, with the code of the panel or with your fingerprint
  or PIN. The code is never saved.
- 🔔 **Blinking icons.** Choose the states that deserve attention: a garage left open, a door nobody
  locked. Each one can wait some minutes and depend on another entity, such as you not being home.
- 🏠 **Home Assistant at a glance.** A button that opens its app: blue when it is up to date, orange when
  an update is waiting, not counting the ones you skipped.
- 🚗 **Android Auto.** Your buttons on the car screen, with a single tap. Each one can be on the phone,
  in the car or in both.
- ⚡ **Real time**, optionally, through a permanent connection. Otherwise the widgets refresh when
  pressed and about every 15 minutes, so blinking can start late.
- 🧺 **Appliances.** Running, paused or finished, if Home Assistant tells it. Sensors can have a button
  too, which only shows their state.
- 🎨 **Yours.** 43 icons to choose from, with search, categories and suggestions. Tap an icon of a button
  to change all its states or just that one, also for an image of your own. Light or dark background
  and adjustable transparency. Drag the buttons to reorder them; changes are saved as you make them.
- 👓 **Easy to read.** Three text sizes for the widgets.
- 💾 **Backup** of the settings and images, to Downloads or the app folder.
- 🌍 **English and Spanish.**

## 🖼️ Icons

<p align="center">
  <img src="docs/icons.png" alt="The 43 built-in icons, closed or off and open or on">
</p>

The logo of Home Assistant is a trademark of the Open Home Foundation and is not part of HAtiles. The button
that opens it takes the logo from the icon of the app on your phone; without the app, the drawing above
is shown and the button opens the website of your server.

## 🚀 Getting started

Download the APK from the [latest release](https://github.com/IsaTTeN/hatiles/releases/latest) and
open it on your phone (Android 12 or later). Android asks for permission to install apps from
that source. The app does not update itself: later versions install over it and keep your settings.
What changed in each one is in the [changelog](CHANGELOG.md).

1. In Home Assistant, create a long-lived access token: your profile › *Security*.
2. Open HAtiles, enter the URL and the token, and tap **Save and test**.
3. Tap **Add widget** and choose its buttons.

> [!TIP]
> If a relay (`switch`) drives your garage, also choose the sensor that knows whether it is open,
> under *State shown by the icon*. A relay that is off says nothing about the door.

> [!TIP]
> For a smart lock, choose the *Smart lock* icon and, if you have one, its *Door sensor*. Without it,
> the app knows about the key but not whether the door is open.

> [!TIP]
> For an alarm, just choose its `alarm_control_panel`. HAtiles asks for a code only if the panel does,
> and offers the ways to arm that it has. If yours has no code, turn on *Ask for your fingerprint or
> PIN to disarm*: it protects the button, not the panel, which Home Assistant still disarms without one.

> [!NOTE]
> *Empty widget* deletes the buttons of a widget. To take the widget itself off the home screen, hold
> it there and drag it to *Remove*: Android does not let apps do it.

> [!TIP]
> To be told when the washing machine is done, choose the sensor with its state and make the button
> blink when it is *Finished*. Behind a smart plug, HAtiles only knows whether the plug is on,
> unless you [make a sensor from its power](docs/home-assistant.md#8-a-washing-machine-behind-a-smart-plug).

### Examples for Home Assistant

The [guide with examples](docs/home-assistant.md) has automations and settings ready to copy:

- An alarm that turns red, the sensors that set it off and a siren that stops when it is disarmed.
- Icons that blink only while you are out, nobody is home, or someone is far from home.
- A notice in the car when you arrive.
- A washing machine behind a smart plug that tells when it is done.
- What to look at when something does not work.

### Android Auto

Android Auto only lists this kind of app in a real car if it was installed from Google Play, so it
will not appear there with the APK of this page. If you build it yourself, an internal test track of
your own is enough. To try it without a car, use the
[Desktop Head Unit](https://developer.android.com/training/cars/testing/dhu).

Buttons act there with a single tap, without holding. A smart lock locks, unless you set its button
to open the door, and an alarm only shows its state. Each button can be shown on the phone, in the car or in both.

No app can open by itself in Android Auto, but HAtiles can show a **notice when you arrive**, and
tapping it opens your buttons. It does not use your location: choose a person or a helper of Home
Assistant and the state that means you are there. It needs real time and an external URL.

The [examples for Home Assistant](docs/home-assistant.md#7-a-notice-in-the-car-when-arriving) tell how to
set it up, with a zone around home, a helper and an automation.

## 🛡️ Safety

- **Every action is sent once** and never retried: repeating a toggle would undo it.
- **A state that is not known is shown as such**, with a “?”, instead of the last one seen.
- **An alarm is never disarmed with a plain tap** from the widget, nor from the car.
- **Alarm codes are not stored.** They are typed each time and go only to your Home Assistant.
- **The token is encrypted** with a key of the Android Keystore and left out of the backups, which are not encrypted.
- **The local URL is tried first on any network.** Over plain `http`, a server at that same address
  on another Wi-Fi could capture the token. If that worries you, use only an `https` URL.

## 🛠️ Development

```sh
./gradlew testDebugUnitTest assembleDebug lintDebug
```

The APK is left in `app/build/outputs/apk/debug/`. The tests draw the real widget and leave the
pictures in `app/build/`.

| File | What is in it |
| --- | --- |
| `Model`, `Icons`, `Services` | What a button is, what it shows and what it does: plain logic, easy to test |
| `Store` | Everything that is saved, in memory and on disk |
| `HaClient`, `HaMessages` | REST and WebSocket access to Home Assistant |
| `Home`, `Sync`, `LiveService` | Reading states and running actions: on demand, periodically and in real time |
| `Blink`, `Condition` | When an icon has to start blinking, and what else has to be true |
| `ButtonsWidget`, `WidgetColors` | The widget (Glance) |
| `ConfirmActivity`, `Circles` | The window with the ring |
| `MainActivity`, `WidgetConfigActivity`, `ButtonEditor`… | Settings (Compose) |
| `Alarm`, `AlarmWindow`, `PhoneLock` | Alarms, their window and the fingerprint or PIN |
| `Images`, `OwnImages`, `IconChooser` | Uploaded images, the pictures of each state, and the choice of an icon with its search and suggestions |
| `Backup` | Saving and restoring the settings |
| `CarService` | Android Auto |
| `HomeApp`, `OpenHomeActivity` | The button that opens Home Assistant: its logo, its updates and what to open |
| `Arrival`, `ArrivalCard` | The notice in the car when arriving |

All the artwork is code. Edit `tools/Icons.java` and run:

```sh
java tools/Icons.java app/src/main/res/drawable build/pages
```

It writes the Android drawables, and the pages whose screenshots are `docs/banner.png`
(1280 × 640), `docs/icons.png` (1276 × 1004) and `docs/icon.png` (512 × 512).

Release builds are signed with a key that is not in the repository. Its `keystore.properties` has
`storeFile`, `password` and `keyAlias`:

```sh
./gradlew assembleRelease -Psigning=/path/to/keystore.properties
```

For Google Play, use `bundleRelease` instead. The texts and pictures of its listing are in `docs/play`.

## 📄 License

[GPL-3.0](LICENSE).

---

HAtiles is an independent project, not affiliated with or endorsed by Home Assistant.
