# Examples for Home Assistant

HAtiles shows and controls what Home Assistant already has. These examples prepare the things it can
use: an alarm that turns red, a notice when you arrive, or an icon that blinks only while you are out.

People and entities are made up. Replace them with yours:

| In the examples | What it is |
| --- | --- |
| `person.alex`, `person.sam` | The people who live in the house |
| `alarm_control_panel.house_alarm` | The alarm |
| `binary_sensor.living_room_window`, `binary_sensor.front_door` | Contact sensors |
| `binary_sensor.hall_motion` | A motion sensor |
| `switch.siren` | The siren |
| `lock.front_door` | A smart lock |
| `switch.garage_relay`, `binary_sensor.garage_door` | The relay that moves the garage door, and its contact sensor |
| `sensor.washing_machine_power` | The power of a smart plug, in watts |
| `notify.mobile_app_alex_phone` | The Home Assistant app on Alex's phone |

**Where each thing goes**

- **Automations:** *Settings › Automations & scenes › Create automation*, then ⋮ › *Edit in YAML*.
- **Panels and templates:** in `configuration.yaml`. Check the configuration and restart Home Assistant.
  If the file already has a line such as `alarm_control_panel:` or `template:`, add only what goes
  under it: a repeated key replaces the previous one.
- **HAtiles:** open a button to find *Blink when it is…*, and the main screen for *Real time* and the
  notice on arrival.

> [!IMPORTANT]
> Turn on **Real time** in HAtiles for blinking and for the notice on arrival. Without it the phone
> can take 15 minutes or more to notice a change.

**Contents**

1. [An alarm that turns red](#1-an-alarm-that-turns-red)
2. [Set off the alarm when a sensor detects something](#2-set-off-the-alarm-when-a-sensor-detects-something)
3. [Sound the siren until the alarm is disarmed](#3-sound-the-siren-until-the-alarm-is-disarmed)
4. [Blink only when it matters](#4-blink-only-when-it-matters)
5. [Know when nobody is home](#5-know-when-nobody-is-home)
6. [Know when someone is near, or far](#6-know-when-someone-is-near-or-far)
7. [A notice in the car when arriving](#7-a-notice-in-the-car-when-arriving)
8. [A washing machine behind a smart plug](#8-a-washing-machine-behind-a-smart-plug)
9. [A notification besides the blinking](#9-a-notification-besides-the-blinking)
10. [If something does not work](#10-if-something-does-not-work)

## 1. An alarm that turns red

If you have no alarm panel, Home Assistant can make one with its
[manual alarm](https://www.home-assistant.io/integrations/manual/):

```yaml
alarm_control_panel:
  - platform: manual
    name: House Alarm
    unique_id: house_alarm
    code_arm_required: false
    arming_time: 60
    delay_time: 0
    trigger_time: 120
    disarmed:
      trigger_time: 0
    armed_home:
      arming_time: 0
```

| Setting | What it does | If left out |
| --- | --- | --- |
| `arming_time` | Seconds from arming until it is really armed, to leave the house | 60 |
| `delay_time` | Seconds to disarm it before it goes off; `0` goes off at once | 60 |
| `trigger_time` | Seconds it stays going off. Then it goes back to being armed | 120 |

In this example the alarm gives a minute to leave, but none when you stay at home, and it never goes
off while disarmed.

> [!WARNING]
> With `trigger_time: 0` the alarm **never goes off**, and Home Assistant gives no error. Use it only
> inside `disarmed:`.

For several alarms, add one `- platform: manual` for each under the same `alarm_control_panel:`, with
different names and `unique_id`.

**In HAtiles:** add a button and choose `alarm_control_panel.house_alarm`. The icon is green while
armed, grey while disarmed and red while it goes off. As this panel has no code, consider turning on
*Ask for your fingerprint or PIN to disarm*.

## 2. Set off the alarm when a sensor detects something

The panel does not watch your sensors. An automation has to tell it:

```yaml
alias: Set off the house alarm
triggers:
  - trigger: state
    entity_id:
      - binary_sensor.living_room_window
      - binary_sensor.front_door
    from: "off"
    to: "on"
  - trigger: state
    entity_id: binary_sensor.hall_motion
    from: "off"
    to: "on"
    id: motion
conditions:
  - condition: or
    conditions:
      - condition: state
        entity_id: alarm_control_panel.house_alarm
        state: armed_away
      # At home, doors and windows count, but not moving around.
      - condition: and
        conditions:
          - condition: state
            entity_id: alarm_control_panel.house_alarm
            state: armed_home
          - condition: not
            conditions:
              - condition: trigger
                id: motion
actions:
  - action: alarm_control_panel.alarm_trigger
    target:
      entity_id: alarm_control_panel.house_alarm
mode: single
```

**With Node-RED:** next to the node that turns on the siren, add an *Action* node (*Call service* in
older versions) with the action `alarm_control_panel.alarm_trigger` and the entity
`alarm_control_panel.house_alarm`. Its green mark only means that the order was sent: check the
history of the panel to know if it went off.

## 3. Sound the siren until the alarm is disarmed

The siren stops as soon as someone disarms the alarm, for example from the widget, or after one minute:

```yaml
alias: Siren of the house alarm
triggers:
  - trigger: state
    entity_id: alarm_control_panel.house_alarm
    to: triggered
actions:
  - action: switch.turn_on
    target:
      entity_id: switch.siren
  - wait_for_trigger:
      - trigger: state
        entity_id: alarm_control_panel.house_alarm
        to: disarmed
    timeout: "00:01:00"
    continue_on_timeout: true
  - action: switch.turn_off
    target:
      entity_id: switch.siren
mode: single
```

If Home Assistant restarts in that minute, nothing turns the siren off. If yours has a maximum
duration of its own, set it too.

## 4. Blink only when it matters

This needs no YAML. Open a button in HAtiles, mark the states under *Blink when it is…*, and tap
**Change** on each one to set its minutes and its *And only if…* condition.

| I want to know that… | Button | State | Minutes | And only if… |
| --- | --- | --- | --- | --- |
| The alarm is going off | `alarm_control_panel.house_alarm` | Alarm! | – | – |
| I left without arming it | `alarm_control_panel.house_alarm` | Disarmed | 10 | `person.alex` *is not* `home` |
| Nobody is home and it is disarmed | `alarm_control_panel.house_alarm` | Disarmed | 5 | `binary_sensor.house_empty` *is* `on` ([5](#5-know-when-nobody-is-home)) |
| The garage was left open | `switch.garage_relay` | Open | 15 | – |
| I went far with the garage open | `switch.garage_relay` | Open | – | `input_boolean.alex_near_home` *is* `off` ([6](#6-know-when-someone-is-near-or-far)) |
| The door is unlocked at night | `lock.front_door` | Closed, unlocked | 5 | `sun.sun` *is* `below_horizon` |
| Sam got to work and the door is unlocked | `lock.front_door` | Closed, unlocked | – | `person.sam` *is* `Work` |
| The washing machine is done, if I am home | `sensor.washing_machine` | Finished | – | `person.alex` *is* `home` ([8](#8-a-washing-machine-behind-a-smart-plug)) |

- For the garage, choose `binary_sensor.garage_door` under *State shown by the icon*: the relay does
  not know if the door is open.
- *Closed, unlocked* appears with the *Smart lock* icon.
- A person is `home`, in a zone (its name, such as `Work`) or `not_home`. For being out, use
  *is not* `home`, which also covers the other zones.
- The minutes count from when everything is true at once.
- Each state has one condition. To join several, make a sensor like the one that follows.

## 5. Know when nobody is home

The state of `zone.home` is the number of people in it. This turns it into a sensor:

```yaml
template:
  - binary_sensor:
      - name: House empty
        unique_id: house_empty
        state: "{{ states('zone.home') | int(0) == 0 }}"
        availability: "{{ has_value('zone.home') }}"
```

To count only some people, or to add anything else, change `state`. This one is on when Alex and Sam
are both out and it is dark:

```yaml
template:
  - binary_sensor:
      - name: Everyone out at night
        unique_id: everyone_out_at_night
        state: >
          {{ not is_state('person.alex', 'home')
             and not is_state('person.sam', 'home')
             and is_state('sun.sun', 'below_horizon') }}
        availability: "{{ has_value('person.alex') and has_value('person.sam') }}"
```

**In HAtiles:** in *And only if…*, choose the sensor and *is* `on`.

## 6. Know when someone is near, or far

1. Create a zone around home in *Settings › Areas, labels & zones › Zones*: name `Near home`, with a
   radius of some 500 m. Mark it as **passive**, so that the person is still shown as `home` or
   `not_home`.
2. Create a *Toggle* helper in *Settings › Devices & services › Helpers*: name `Alex near home`.
3. Create this automation, which keeps the helper up to date:

```yaml
alias: Alex near home
triggers:
  - trigger: zone
    entity_id: person.alex
    zone: zone.near_home
    event: enter
    id: "on"
  - trigger: zone
    entity_id: person.alex
    zone: zone.near_home
    event: leave
    id: "off"
actions:
  - action: "input_boolean.turn_{{ trigger.id }}"
    target:
      entity_id: input_boolean.alex_near_home
mode: queued
```

The helper changes the next time Alex enters or leaves the zone. Until then, set it by hand.

**In HAtiles:** `input_boolean.alex_near_home` *is* `off` means that Alex is far, and `on` that Alex is
near. A passive zone can not be used directly, since a person is never said to be in it.

## 7. A notice in the car when arriving

No app can open by itself in Android Auto, but HAtiles can show a notice that opens your buttons when
tapped. It does not use the location of the phone: Home Assistant tells it.

1. Prepare the helper of [the previous example](#6-know-when-someone-is-near-or-far).
2. In HAtiles, add an external URL and turn on *Real time*: when arriving, the phone is not on your
   Wi-Fi yet.
3. In *Notice in the car on arrival*, choose `input_boolean.alex_near_home` and the state `on`.
4. Tap *Test* with the phone connected to the car.

The notice appears at the top of the screen for some 8 seconds, with an *Open* button, and once more
after 20 seconds if it was neither opened nor dismissed. After that it waits in the list of
notifications, which opens by tapping the counter next to the clock.

For another place, such as work, choose `person.alex` and the name of its zone, `Work`, as long as
the zone is not passive.

To be told only when driving, use the *Android Auto* sensor of the Home Assistant app, which has to be
turned on in its settings. HAtiles does not need it: it only shows the notice if the phone is
connected to the car.

## 8. A washing machine behind a smart plug

A plug only knows if it is on, but its power tells what the machine is doing:

```yaml
template:
  - triggers:
      - trigger: numeric_state
        entity_id: sensor.washing_machine_power
        above: 10
        for: "00:01:00"
        id: running
      - trigger: numeric_state
        entity_id: sensor.washing_machine_power
        below: 5
        for: "00:03:00"
        id: finished
      # Two hours later it is no longer news.
      - trigger: state
        entity_id: sensor.washing_machine
        to: finished
        for: "02:00:00"
        id: idle
    sensor:
      - name: Washing machine
        unique_id: washing_machine
        state: "{{ trigger.id }}"
```

Watch the power during a wash to adjust the 10 and 5 watts and the minutes: some machines rest for a
while between phases.

**In HAtiles:** add a button for `sensor.washing_machine`. It says *Running*, *Finished* or *Stopped*,
and can blink when it is *Finished*. The same works for a dryer or a dishwasher. If the integration of
your appliance already has a sensor with its state, choose that one instead.

## 9. A notification besides the blinking

Blinking makes no sound and is only seen if you look at the phone. For what can not wait, add a
notification:

```yaml
alias: Garage open and nobody home
triggers:
  - trigger: state
    entity_id: binary_sensor.house_empty
    to: "on"
    for: "00:05:00"
  - trigger: state
    entity_id: binary_sensor.garage_door
    to: "on"
    for: "00:05:00"
conditions:
  - condition: state
    entity_id: binary_sensor.house_empty
    state: "on"
  - condition: state
    entity_id: binary_sensor.garage_door
    state: "on"
actions:
  - action: notify.mobile_app_alex_phone
    data:
      title: Garage open
      message: The garage is open and nobody is home.
mode: single
```

This one warns when the alarm goes off:

```yaml
alias: The house alarm is going off
triggers:
  - trigger: state
    entity_id: alarm_control_panel.house_alarm
    to: triggered
actions:
  - action: notify.mobile_app_alex_phone
    data:
      title: House alarm
      message: The alarm is going off.
      data:
        ttl: 0
        priority: high
mode: single
```

## 10. If something does not work

**The alarm does not go off.** Arm it, wait until it says so (while *arming*, it still counts as
disarmed) and run this in *Developer tools › Actions*:

```yaml
action: alarm_control_panel.alarm_trigger
target:
  entity_id: alarm_control_panel.house_alarm
```

- If it goes off, the panel is fine: look at the entity in your automation or Node-RED.
- If not, look for a `trigger_time: 0` outside `disarmed:`, a repeated key, or a missing
  `- platform: manual` between two panels, which mixes them into one.

**There is an entity ending in `_2`.** Changing the `unique_id` of a panel makes Home Assistant take it
for a new one, while the old one keeps the name. In *Settings › Devices & services › Entities*, delete
the one that is not available and then give its entity ID to the other.

**The notice does not appear at the top of the car screen.** In the notification settings of HAtiles on
the phone, *Notice in the car on arrival* must be allowed to pop up on the screen and not be silent.
Android Auto itself (seen in 18.2) can also stop showing the notices of every app, chats included, when
the list of notifications is closed and the screen goes back to the list of apps. They only add to the
counter until the map or another app is opened.

**It turns red in Home Assistant but not in the widget.** Turn on *Real time*, and check that the
button uses the same panel.

**It does not blink.** Check in *Developer tools › States* that the state of the condition is written
exactly like that. If it is `unknown` or `unavailable`, the icon does not blink.
