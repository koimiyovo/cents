---
name: run-on-emulator
description: Launch the Cents app on the Android emulator and drive it (install, start, tap, type, screenshot). Use whenever asked to run the app, see it working, or check a UI change in the real app.
---

# Run the app on the emulator

Paths below assume the default SDK location. `S=~/Library/Android/sdk`.

## 1. Start the emulator

```bash
S=~/Library/Android/sdk
$S/platform-tools/adb devices          # a line ending in "device" means one is already running
$S/emulator/emulator -list-avds        # AVD used so far: Medium_Phone_API_37.0
```

If no device is listed, start it in the background and wait for the boot to finish:

```bash
nohup $S/emulator/emulator -avd Medium_Phone_API_37.0 -no-snapshot-save -no-audio > emu.log 2>&1 &
$S/platform-tools/adb wait-for-device
until [ "$($S/platform-tools/adb shell getprop sys.boot_completed | tr -d '\r')" = 1 ]; do sleep 3; done
```

`sdkmanager` is not installed: use Android Studio's Device Manager to create an AVD if none exists.

## 2. Install and launch

```bash
./gradlew :app:installDebug
$S/platform-tools/adb shell monkey -p com.kyovo.cents -c android.intent.category.LAUNCHER 1
```

The package is `com.kyovo.cents`. The debug build keeps the data of the previous install.

## 3. Drive it and look

Always take a screenshot and read it: a blank frame means the launch failed.

```bash
$S/platform-tools/adb exec-out screencap -p > shot.png
$S/platform-tools/adb shell input tap X Y              # pixels of the screenshot (1080x2400 on this AVD)
$S/platform-tools/adb shell input text "hello"         # no spaces: use %s
$S/platform-tools/adb shell input keyevent KEYCODE_BACK
$S/platform-tools/adb shell uiautomator dump /sdcard/ui.xml && $S/platform-tools/adb shell cat /sdcard/ui.xml
```

`uiautomator dump` gives the bounds of each element, so use it to find where to tap instead of guessing from the screenshot.

Screens: Comptes, Transactions and Budget in the bottom bar; forms open as bottom sheets (new transaction, account, budget, project, subcategory, recurring).

Write screenshots and logs to the scratchpad, not the repo.

## 4. Crashes

```bash
$S/platform-tools/adb logcat -d -s AndroidRuntime:E | tail -40
```

## Stop

```bash
$S/platform-tools/adb emu kill
```
