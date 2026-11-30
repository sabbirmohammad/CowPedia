# CowPedia

[![Android build](https://github.com/sabbirmohammad/CowPedia/actions/workflows/android.yml/badge.svg)](https://github.com/sabbirmohammad/CowPedia/actions/workflows/android.yml)
[![Latest release](https://img.shields.io/github/v/release/sabbirmohammad/CowPedia)](https://github.com/sabbirmohammad/CowPedia/releases/latest)

CowPedia is an offline cattle health journal for Android in **বাংলা** and **English**. Farmers can record observations by animal, review changes before a veterinary visit, and search clearly marked sample disease and medicine profiles.

[Download CowPedia for Android](https://github.com/sabbirmohammad/CowPedia/releases/latest/download/CowPedia.apk) · [Release history](https://github.com/sabbirmohammad/CowPedia/releases) · [Report an issue](https://github.com/sabbirmohammad/CowPedia/issues)

<img src="docs/dashboard.png" width="250" alt="CowPedia dashboard with symptoms, reference libraries and farm records">

## Install and update

Download the signed APK on a device running Android 7.0 or later. Open it and follow the Android installation prompts.

The app checks GitHub when opened and periodically in the background, approximately every six hours when Android allows network work. It downloads a newer stable APK into private storage and checks its SHA-256 digest, application ID, version and signing certificate. An in-app prompt appears when the update is ready. Tap **Install update**, allow this source if Android asks, and confirm. Updating in place preserves your Room database and language preference.

If you installed the original 0.1.0 development APK on Android 9 or later, install the [one-time transition APK](https://github.com/sabbirmohammad/CowPedia/releases/download/build-100/CowPedia-transition.apk) over it to retain your records. Then open CowPedia to receive the current release. On Android 7 or 8, keep the development installation if it holds records you need, since those Android versions do not support signing certificate rotation.

## Data and clinical content

Farm records are stored in Room on the device. The update check contacts GitHub and sends no animal identifiers or notes. Removing the app deletes its records. Clinical library entries currently demonstrate the layout pending verified source material and veterinary review. The symptom checklist creates an observation summary for a veterinarian.

## Development

Open the project root in Android Studio. Use JDK 17, Android SDK Platform 35 and Build Tools 34.0.0. The Gradle wrapper pins the build toolchain.

```sh
./gradlew assembleDebug testDebugUnitTest lintDebug
./gradlew connectedDebugAndroidTest
```

The second command requires a test phone or emulator. Native screens use Kotlin, Jetpack Compose and Material 3. Room handles local persistence and WorkManager schedules release checks.

## Releases

Pull requests build the app, compile device tests, run unit tests and lint. Each verified push to main builds a release APK. GitHub Actions signs it with the encrypted repository secrets ANDROID_SIGNING_KEY (base64 PKCS12, alias cowpedia) and ANDROID_SIGNING_PASSWORD. The workflow uploads the APK and its update manifest to a draft before publishing it. The Android version code is 100 plus the Android workflow run number. Preserve that sequence and signing key when maintaining this pipeline.
