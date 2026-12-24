<img src="docs/images/icon.png" width="96" alt="App icon: two joined music notes with a white bandage around the beam">

# AM Assistant Fix

**Start Apple Music with the play button on your headphones, on Samsung Galaxy phones.**

This app is for you if you use Samsung's Sound Assistant and cannot find Apple Music in its **Favorite media app** list.

It is free, with no ads and no tracking.

**It is open source, so you do not have to take our word for it:**

- **Anyone can read the code.** Everything the app does is in this repository.
- **Downloads are built from that code.** GitHub builds each release from this repository, and [you can check that yourself](#check-a-download-yourself).
- **It asks for no Android permissions.** It cannot even open a network connection.

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="docs/images/screen-dark.png">
  <img src="docs/images/screen-light.png" width="280" alt="The app's only screen: Apple Music status, setup steps, a test button, the version with a GitHub button, and a list of recent keys">
</picture>

## Why this app exists

### 1. How Sound Assistant normally works

Sound Assistant is Samsung's app for extra sound settings on Galaxy phones. Its **Favorite media app** setting decides which app starts when you press play on your headphones and no other media app is ready.

> Headphones → Android → your favorite media app

1. You choose an app from Sound Assistant's list.
2. Sound Assistant tells Android to send the play button to that app.
3. When you press play, Android wakes the app and the music starts, even if the app was closed.

### 2. What goes wrong with Apple Music

Recent versions of Apple Music do not appear in that list. You cannot choose Apple Music, so your play button does not start it when it is closed.

> Headphones → Android → ✕ Apple Music

The likely reason is a mismatch between the two apps. An Android app can accept the play button through a part called a *receiver* or a part called a *service*. Sound Assistant lists only apps that have the receiver. Apple Music has only the service, so it is left out.

This is what we found in Sound Assistant 9.0.00.11 and Apple Music 7.1.0. Other versions may differ, and neither Samsung nor Apple has confirmed it.

### 3. How this app fixes it

AM Assistant Fix has the missing receiver, so it does appear in the list. You choose it in place of Apple Music, and it passes the play button on.

> Headphones → Android → **AM Assistant Fix** → Apple Music

1. **Once, during setup,** you choose AM Assistant Fix in Sound Assistant.
2. **When you press play,** Android wakes this app.
3. **Right away,** this app passes the key to Apple Music's service, and its work is done.

Apple Music starts even if it was closed and the screen is off. This app does not change Apple Music or Sound Assistant.

## Using it

### Do I have to keep this app running?

**No.** You do not need to open it each time, and it does not stay in the background. Android wakes it when you press a key. Between key presses it does nothing, so it does not drain your battery. You can also swipe it away from your recent apps.

If Apple Music is already open and ready, Android sends the key straight to Apple Music. This app is not involved at all.

### What each key does

| Key | Apple Music open | Apple Music closed |
|---|---|---|
| Play | Plays | Starts and plays |
| Play/pause, headset button | Switches between play and pause | Starts and plays |
| Pause, next, previous | Works as usual | Starts Apple Music, but nothing plays |

Tested on One UI 9 (Android 17) with Sound Assistant 9.0.00.11 and Apple Music 7.1.0. Android 13 to 16 should work but have not been tested.

<details>
<summary>Technical details</summary>

- Sound Assistant fills its list with `queryBroadcastReceivers()` for `android.intent.action.MEDIA_BUTTON`, minus a few apps it excludes.
- Apple Music declares `MEDIA_BUTTON` on its exported `MediaPlaybackService`, but on no `<receiver>`.
- This app declares the `<receiver>`. When a key arrives, it calls `startForegroundService()` on Apple Music's service with the same key.
- Android allows this from the background for about 10 seconds after a media key.

</details>

## Install

On Galaxy phones, **Auto Blocker** stops apps from outside Galaxy Store and Google Play. It affects both methods below, and later updates too.

1. Open **Settings > Security and privacy > Auto Blocker** and turn it off.
2. Install the app with one of the methods below.
3. Turn Auto Blocker back on.

### Download the APK

This is the simplest way.

1. On your phone, download `am-assistant-fix-v<version>.apk` from [Releases](https://github.com/takashyx/am-assistant-fix/releases).
2. Open the file. If Android asks, allow your browser or file manager to install unknown apps.
3. Google Play Protect may offer to scan the app because it is new to Google.

Android's **Allow restricted settings** step is not needed, because this app uses none of the settings it protects.

The app does not check for updates. To look for a new version, tap **Open GitHub page** in the app. Install the new APK over the old one; your setup stays as it is.

### Obtainium, if you want update notifications

[Obtainium](https://github.com/ImranR98/Obtainium) is a separate app that installs apps from their release pages and tells you about new versions.

1. If you do not have Obtainium, download its APK from its [releases page](https://github.com/ImranR98/Obtainium/releases) and install it.
2. In Obtainium, tap **Add** and enter `https://github.com/takashyx/am-assistant-fix` in **App source URL**.
3. Tap the **+** in that field, then **Install**.
4. If Android asks, allow Obtainium to install unknown apps.

If an update fails, check whether Auto Blocker is on.

## Set up

1. **Open AM Assistant Fix once.** Android does not deliver keys to an app that has never been opened.
2. Open Sound Assistant and find **Favorite media app** under **Media key settings**. If you do not have Sound Assistant, install it from Galaxy Store.
3. Turn it on and choose **AM Assistant Fix**.
4. Close other media apps, then press play on your headphones.

## Permissions and privacy

This app requests **no permissions**. In particular:

| Permission | Why it is not needed |
|---|---|
| Notification access | Keys go straight to Apple Music's service, so the app does not need to look up media sessions. |
| Display over other apps | Apple Music's screen is never opened, so there is no background launch to allow. |
| Battery optimization exemption | Android itself gives an app about 10 seconds to act on a media key. |
| `INTERNET` | The app has nothing to send. Without this permission, Android does not let the app open network connections. The GitHub button only opens your browser. |

- The release workflow stops if the built APK contains any permission.
- The on-screen log stores the time, key, source (media key or test button) and result of the last 50 keys. It stays on your device and is excluded from backups.
- Any app on your phone can send a media key to this app, because Sound Assistant has to be able to. The most such an app can do is control Apple Music playback and fill the on-screen log with its own key presses.

### Check a download yourself

Each release APK has a signed record on GitHub that shows which commit it was built from. To check a file you downloaded, use the [GitHub CLI](https://cli.github.com/):

```sh
gh attestation verify am-assistant-fix-v<version>.apk --repo takashyx/am-assistant-fix
```

## Known limits

- An app that is playing, or that played last and is still open, gets the key first. This is how Android works.
- If you close Apple Music moments after it starts playing, its next start can get stuck loading. In testing, closing it and trying again a little later worked.
- An Apple Music update could close the service this app relies on. The app's status screen shows whether it is still available.
- If a future version of Apple Music appears in Sound Assistant's list, choose it there and uninstall this app.

## If your play button stops working

1. **Open AM Assistant Fix once.** This is needed after you use **Force stop** on it. Android may also suspend an app that has not been used for a few months.
2. Check the status in the app. It shows whether Apple Music can still receive keys.
3. In Sound Assistant, check that **Favorite media app** is on and set to AM Assistant Fix.
4. In your phone's battery settings, check that neither this app nor Apple Music is restricted or listed under **Deep sleeping apps**.

## Build

You need JDK 17 or later and the Android SDK.

```sh
./gradlew :app:testDebugUnitTest :app:assembleDebug
```

<details>
<summary>Releasing (maintainers)</summary>

One-time setup:

1. Create a keystore offline and keep at least two encrypted backups. If the key is lost, users can never update; they must uninstall first.
   ```sh
   keytool -genkeypair -keystore release.keystore -alias release -keyalg RSA -keysize 4096 -validity 10950
   ```
2. Create a GitHub environment named `release`, limited to `v*` tags. Add the secrets `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS` and `KEY_PASSWORD`. On GitHub Free, make the repository public first; environments do not work in private repositories.
3. Add the variable `SIGNING_CERT_SHA256` with the certificate fingerprint shown by `keytool -list -v -keystore release.keystore`.

For each release, change `appVersion` in `app/build.gradle.kts`, commit, and push the tag `v<appVersion>`. The workflow stops if the tag and the version differ.

</details>

## License

[MIT](LICENSE). The APK also contains AndroidX, Jetpack Compose and Kotlin libraries under the [Apache License 2.0](app/src/main/assets/licenses/Apache-2.0.txt).

This is an independent project. It is not affiliated with, endorsed by or sponsored by Apple Inc., Samsung Electronics, or the Music Assistant project. Apple Music is a trademark of Apple Inc. Samsung, Galaxy and One UI are trademarks of Samsung Electronics Co., Ltd.
