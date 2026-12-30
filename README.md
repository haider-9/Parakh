# Parakh

An Android inspection app for buying a used phone. Run one check or work through all eight. The results put problems and incomplete checks first. Tap a result to review it or retry, and use Share to send a plain-text report.

[View the design concept](design/inspection.png)

## What it checks

| Check | How it works |
| --- | --- |
| Display | Inspect six full-screen colours for dead pixels, lines and tint. Tap to advance. |
| Touchscreen | Trace a 98-cell grid. Only sampled touches count. Use Android Back if a square is unreachable. |
| Buttons | Parakh listens for both volume keys. Confirm the power button after locking and unlocking the phone. |
| Cameras | Use the system camera to check a rear and a front picture. Select the correct lens yourself. |
| Speaker and mic | Record three seconds of speech and listen to it through the speaker. Disconnect Bluetooth and headphones first. |
| Battery and charging | Read Android’s charge level, temperature, health status and charger state. This does not measure battery capacity or wear. |
| Software integrity | Review Android’s security update date, build type and signing tags. Confirm model information, SIM calls and data manually. |
| PTA / IMEI | Compare each IMEI and model against the [PTA verification response](https://tipp.gov.pk/site/display/153). The SMS shortcut opens a draft addressed to 8484. You enter and send each IMEI yourself. |

Build labels can be altered. A successful SIM test or PTA reply cannot establish that an IMEI is original, identify every unofficial patch or predict what happens after an update or reset. A passing report records the checks performed. It is not a warranty.

## Privacy

The only runtime permission is microphone access. Recording starts when you tap Record after granting permission. The sample and camera previews stay in memory. The system camera and messaging app have their own storage policies. Parakh has no internet permission and does not read IMEIs or messages.

The last 30 reports stay in private app storage. Retrying updates the selected report. Open History and tap the trash icon to clear all reports. A shared report includes the device model, test time and findings.

## Build

Use JDK 17, Android SDK 35 and the included Gradle wrapper. Android 10 or later is required on the phone.

```sh
./tests/check.sh
./gradlew :app:testDebugUnitTest :app:assembleDebug
```

Install `app/build/outputs/apk/debug/app-debug.apk` for development. GitHub Actions also tests and builds an unsigned release on pushes to main and pull requests.

On Linux x86-64, `./build-local.sh` sets up missing tools, runs the checks, builds the release and signs it locally. Find the APK and its SHA-256 file in `release/`. Securely back up both files in `${XDG_DATA_HOME:-$HOME/.local/share}/parakh-signing`. Keep them out of Git. Android updates require the original signing key.

## Device smoke test

Run the full inspection in portrait and rotate during a test. Confirm that denying microphone access and cancelling the camera allow a retry or skip. Leave a touch square blank, test both volume keys, plug and unplug a charger, and verify that the status changes. Skip PTA, check that it remains pending, retry a finding and reopen the report from History. Confirm the text in the Android share sheet before sending.
