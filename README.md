# Diamond House

Rent and building management for a commercial building in Rwanda. It covers tenants, rooms, agreements, rent payments and receipts, reminders, expenses, maintenance and monthly reports. Amounts are in RWF.

## Layout

| Folder | What it holds |
|---|---|
| `design/` | Reference screens. `Diamond-House-Screens.pdf` has all 63 screens in 21 groups. `Diamond-House.html` is the clickable prototype. Open it in a browser. |
| `prototype/` | Source for the HTML prototype (plain JS). See `prototype/README.md` for how to build and test it. |
| `app/` | The Android app: Kotlin and Jetpack Compose. Everything is kept on the phone. |
| `supabase/` | The optional online backup: the database script, its test and how to set it up. |

## Running the Android app

Requirements: JDK 21 (`JAVA_HOME`) and the Android SDK (`ANDROID_HOME`). Android Studio installs both.

```sh
./gradlew assembleDebug        # builds app/build/outputs/apk/debug/app-debug.apk
./gradlew installDebug         # installs it on a running emulator or a USB-connected phone
```

There are three ways to see the app:
1. **Emulator:** open Android Studio, go to *Device Manager*, start a phone, then run `./gradlew installDebug`. You can also open the project and press ▶ Run.
2. **Your own phone over USB:** turn on *Developer options* and *USB debugging*, plug the phone in, then run `./gradlew installDebug`.
3. **Your own phone without a cable:** copy `app-debug.apk` to the phone and open it. Android will ask you to allow installs from that source.

## Production app decisions

- **Platform:** native Android, Kotlin and Jetpack Compose, with an online backup in Supabase. The phone holds the main copy and works without internet.
- **Users:** a single manager login. Only the manager can record, change or reverse payments.
- **Reminders:** the app opens WhatsApp or SMS on the phone with each tenant's message already filled in. It does not send messages through an SMS service.
- **Money rules:** a receipt is never deleted. A reversal adds a correction entry instead. Reports show both *Received* (by payment date) and *Rent covered* (by the period the payment settles). Closed months are read-only.

All names and amounts in the prototype are fictional.
