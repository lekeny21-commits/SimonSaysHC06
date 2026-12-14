# Simon Says HC-06 Android app

Native Kotlin Android app for the supplied Arduino Simon Says sketch.

## Features
- Bluetooth Classic SPP connection to an already-paired HC-06.
- Android 12+ `BLUETOOTH_CONNECT` runtime permission.
- Sends the exact single-character commands `A`, `B`, `C`, `D`, `S` expected by the sketch.
- Reads newline-delimited Arduino output and parses `#S,combo,multiplier,points` for live statistics.
- Displays the Arduino text log in a console.

## Build APK
1. Install Android Studio (current stable) and Android SDK Platform 35.
2. Open this folder (`SimonSaysHC06`) in Android Studio.
3. Let Gradle sync and install any requested SDK components.
4. Select **Build → Build Bundle(s) / APK(s) → Build APK(s)**.
5. The debug APK will be at `app/build/outputs/apk/debug/app-debug.apk`.

## Pair and use
1. Power the Arduino and HC-06.
2. On Android, open Settings → Bluetooth and pair with the HC-06. PIN is commonly `1234` or `0000` (module firmware may vary).
3. Open the app, grant the nearby Bluetooth permission, tap **SELECT PAIRED DEVICE & CONNECT**, and select HC-06.
4. Select A/B/C/D and tap Start. The app sends the exact characters with no newline, matching `handleIdleChar()` in the sketch.

## Wiring / protocol assumptions
The supplied sketch uses `SoftwareSerial bt(10, 11)` at 9600 baud. HC-06 TXD → Arduino D10 (RX); HC-06 RXD ← Arduino D11 (TX), using a suitable voltage divider on the HC-06 RX input. Common HC-06 default pairing PINs are 1234 or 0000.
