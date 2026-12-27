# Changelog

Versions marked with 📦 can be downloaded from the
[releases](https://github.com/IsaTTeN/hatiles/releases); the others are steps between them.

## 0.19.2 (2026-12-27) 📦

- Changed: the icon of Home Assistant is in a section of its own, *Apps*, instead of *Multimedia*.

## 0.19.1 (2026-12-27)

- Fixed: the button of Home Assistant turned orange for updates that Home Assistant tells of but cannot
  install, which its settings do not count among the pending ones.
- Changed: its logo is larger and has no square behind it; the logo itself is now blue or orange, on
  the same round background as the other icons.

## 0.19.0 (2026-12-27)

- Added: a button that opens the Home Assistant app and tells whether updates are waiting. It is blue
  when everything is up to date and orange otherwise; updates skipped in Home Assistant do not count.

## 0.18.0 (2026-12-27)

- Added: rows of four buttons, up to twelve in a widget. It is chosen in each widget; those already
  made stay in rows of three.
- Added: a button can be moved to another widget with all its settings, from the end of its own.
- Fixed: a widget left open for editing no longer undoes changes made elsewhere, such as restoring
  a backup.

## 0.17.0 (2026-12-27)

- Added: an *Open* button in the notice on the screen of the car.
- Changed: the notice is shown a second time after 20 seconds if it was neither opened nor dismissed,
  in case it was missed or came along with a message. Opening HAtiles in the car removes it.
- Fixed: the notice shows the icon of HAtiles in the car instead of a blank square.

## 0.16.0 (2026-12-27) 📦

- Changed: each state in which an icon blinks has its own minutes and its own condition. For example,
  an alarm that goes off blinks at once and always, and a disarmed one only while you are out.
- Settings and backups of older versions are converted: every state keeps what it had, except that
  of an alarm going off, which no longer waits for anything.
- Added: a [guide](docs/home-assistant.md) with examples of automations and settings for Home Assistant.

## 0.15.0 (2026-12-27)

- Changed: the settings of a button that already exists show its icons only once, as they look in the
  widget. Change any of them for all the states or just for one. Adding a button works as before.
- Added: a door lock can have a different picture for the door closed with the key off.

## 0.14.0 (2026-12-26)

- Added: blinking can depend on another entity: that it is, or is not, in a state. For example, the
  garage is open and you are not home.

## 0.13.0 (2026-12-26)

- Added: 26 icons, 42 in all: appliances, climate and water, multimedia, lamps and power, windows,
  shutters, awnings, a garden gate, a camera and a motion sensor.
- Added: icons are chosen on a screen of their own, with suggestions, search and categories.
- Added: a new button starts with the icon that suits its entity.
- Added: appliances tell whether they are running, paused, finished or stopped, and can blink when done.
- Added: buttons for sensors, which only show their state.
- Added: actions for robot vacuums, lawn mowers, climate, water heaters, humidifiers and cameras.

## 0.12.0 (2026-12-26)

- Added: alarms. Arm them with a tap in the ways you choose, and disarm them by holding or with the
  code of the panel. Disarming can also ask for your fingerprint or PIN.
- Added: three alarm icons: shield, keypad and siren.
- Added: a button to empty a widget, and another to delete one of a backup that is not placed yet.
- Changed: the connection settings tell when there are changes to save.

## 0.11.0 (2026-12-26)

- Added: choose for each button whether it appears on the phone, in Android Auto or in both.
- Added: a notice on the screen of the car when arriving somewhere, told by Home Assistant. Tapping
  it opens HAtiles.

## 0.10.3 (2026-12-26) 📦

- Fixed: the confirmation window opens in black right away, instead of turning from grey to black.

## 0.10.2 (2026-12-26) 📦

- Changed: a back arrow replaces the *Done* buttons, since changes are saved as they are made.

## 0.10.1 (2026-12-26)

- Removed: the arrows that moved a button. Drag it instead.

## 0.10.0 (2026-12-26)

- Added: icons can blink in the states you choose, right away or after some minutes in them.

## 0.9.1 (2026-12-26)

- Fixed: when opening a smart lock, the window shows the door chosen for its open state.
- Fixed: a lock or padlock chosen as the open picture of a smart lock was ignored.

## 0.9.0 (2026-12-25)

- Added: the picture of each state can be another icon of the app, besides an uploaded image.

## 0.8.4 (2026-12-25) 📦

First public release.

- Widgets with up to nine buttons for garages, doors, locks, lights, switches, computers and
  televisions, with icons that show the real state.
- Hold to confirm, for the buttons you want to protect.
- Smart locks with three states: locked, closed but unlocked, and open.
- Android Auto, with a single tap.
- Optional real time through a permanent connection.
- Adjustable transparency, light or dark background, three text sizes and uploaded images.
- Backup and restore, in English and Spanish.
