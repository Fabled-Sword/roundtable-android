<h1 align="center">Roundtable for Android</h1>

<p align="center">The Roundtable community app on your phone, served by your own Roundtable server.</p>

The Android app for [Fabled Roundtable](https://github.com/Fabled-Sword/roundtable), a self-hosted community server.
It does everything the web app does for members: channels, spaces, direct messages, the stream, voice calls and
notifications. It also stays connected in the background, so messages and calls arrive with the app closed. Each
Roundtable server hosts the app for its own members and offers its updates, so no app store is needed.

## Install

1. Open your community's Roundtable site in the phone's browser and sign in.
2. Tap **Get the Android app** and allow the install when Android asks.
3. Open the app, enter your community's address, and sign in the same way you do on the web.

Requires Android 8.0 or newer. When your server has a newer version, the app offers it.

## Configuration

Nothing to configure beyond your community's address. Per-phone choices are in **Settings**:

| Setting | What it does |
|---|---|
| Notify me when the app is closed | Keeps a connection open so messages and calls arrive with the app closed |
| Show message text in notifications | On by default. Off shows who wrote and where, never what |
| Appearance | Light, dark or the system's theme |

## Features

- Channels, spaces, direct messages and group conversations, with replies, reactions, mentions and pictures.
- The stream: posts promoted from chat, each with its own replies, with what you missed first.
- Voice calls in channels, which keep going with the screen off.
- One notification per conversation, with **Reply** and **Mark read** right in the notification.
- Notifications are cleared on this phone once you read the conversation anywhere else.
- Share pictures and links from other apps into any conversation.
- Notifications, badges, achievements and your profile, as on the web.
- Updates offered by your own server. A safe mode lets you update even if a broken version won't start.

## Troubleshooting

| What you see | Why | Fix |
|---|---|---|
| Messages arrive only when the app is open | "Notify me when the app is closed" is off, or Android is limiting the app's battery use | Turn it on in Settings, and set the app's battery use to Unrestricted |
| No notifications at all | Notifications for the app are turned off in Android | Turn them on in Android's settings for Roundtable |
| "Couldn't reach that address" when entering the server | The address is wrong or the server isn't on HTTPS | Enter the same address you use in the browser, including `https://` |

## Development

Requires the Android SDK (compileSdk 36) and JDK 17 or newer.

```sh
./gradlew assembleDebug        # debug APK
./gradlew ktlintCheck detekt   # lint and static analysis
./gradlew testDebugUnitTest    # unit tests
```

The app is one module, `app/` (`com.fabledsword.roundtable`): Jetpack Compose with Material 3, Hilt, and
Retrofit/OkHttp with kotlinx.serialization against the Roundtable API.

## Licence

Roundtable for Android is free software under the [GNU Affero General Public License v3.0 only](LICENSE) (`AGPL-3.0-only`).
If you run a modified version for other people over a network, the licence requires you to offer them its source.
