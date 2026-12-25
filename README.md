<p align="center">
  <img src="art/banner.png" alt="Reel Reps" width="600">
</p>

Reel Reps is a gym logger for Android with a fishing collection game on top. It is a personal app, built for one person and one phone, and it works entirely offline.

The idea is "the more you gym, the more you fish". A finished set is a cast. What bites depends on which muscles you trained and on how the set went compared with last time. Walking counts too: steps earn casts into the open sea.

## Screenshots

All data in these pictures is invented.

<table>
  <tr>
    <td align="center" valign="top"><img src="art/screens/today.png" width="240" alt="The Today screen: a row of routines, a Start Push day button, today's steps and catches, and an island map with a skill level on each water"><br>Today, with the map of the waters</td>
    <td align="center" valign="top"><img src="art/screens/workout.png" width="240" alt="A workout in progress: a rest countdown over a fishing pier, and a table of chest press sets with the first one ticked"><br>A workout, during a rest</td>
    <td align="center" valign="top"><img src="art/screens/catch.png" width="240" alt="A catch: a pixel-art cuckoo wrasse, 31 cm, rare, under a banner that says New fish"><br>A new catch</td>
  </tr>
  <tr>
    <td align="center" valign="top"><img src="art/screens/summary.png" width="240" alt="The summary of a finished workout: the exercises, the sets that beat the previous best, two fish caught and the weeks kept up"><br>The summary after a workout</td>
    <td align="center" valign="top"><img src="art/screens/journal.png" width="240" alt="The journal page of the Coast: a grid of numbered fish, caught ones in colour and the others as silhouettes"><br>The journal</td>
    <td align="center" valign="top"><img src="art/screens/fish.png" width="240" alt="The page of the Atlantic mackerel: a shiny one in the water, its three stamps, best length and the exercise that caught it"><br>A fish page</td>
  </tr>
  <tr>
    <td align="center" valign="top"><img src="art/screens/aquarium.png" width="240" alt="The aquarium: favourite catches swimming among weeds and a sunken kettlebell, with a list of them below"><br>The aquarium</td>
    <td align="center" valign="top"><img src="art/screens/steps.png" width="240" alt="The steps page: today's steps, progress to the next bait, what steps bring and where the step data goes"><br>Steps</td>
    <td align="center" valign="top"><img src="art/screens/records.png" width="240" alt="The records screen: estimated one-rep max, a trend chart, the heaviest set and the best set for each exercise"><br>Records</td>
  </tr>
</table>

## Features

### The logger

- **Logging a set.** Sets are filled in from earlier sessions. If nothing changed, one tap logs the set. Otherwise, change the weight or reps on a keypad first.
- **Kinds of set.** Weight and reps, bodyweight reps with optional added weight, timed holds, and assisted reps. Weights are in kilograms. Sets can be marked as warm-ups.
- **Rest timer.** It starts when a set is ticked. The default is 3 minutes, and each exercise can have its own time or none. A silent notification counts down and another says when the rest is over, also while the app is closed.
- **During a workout.** Add, swap or remove exercises, add or remove sets, and keep a note of the machine settings for each exercise. An unfinished workout is stored on the phone and is still there after the app has been closed.
- **Routines.** Create, edit, reorder, duplicate and delete them, or save a past workout as a routine. A workout can also start empty.
- **Exercise library.** 694 exercises are built in, searchable and grouped by muscle. You can add your own.
- **Records.** For each exercise: the best figure (estimated one-rep max, most reps, longest hold or least assistance, depending on the kind of set), its trend over time, and the best results by set, by session and at each weight.
- **History.** Every finished workout can be opened, edited or deleted.
- **Body measurements.** Bodyweight, body fat and tape measurements, each with a date.
- **Import and export.** Imports workouts and measurements from Hevy's CSV exports, with a preview of the workouts before anything is stored. Exports workouts as a CSV file that Hevy's importer accepts.
- **Backup and restore.** One file holds your workouts, routines, own exercises, exercise settings, measurements, steps, casts, catches and aquarium. Restoring replaces what is in the app.

### The game

- **Casts.** The first 3 working sets of each exercise in a workout are casts. Warm-ups are not. Up to 12 fish a day can come from sets; after that, sets are logged as usual.
- **Bites.** The first cast of the day from a set always catches something. After that, a bite is more likely when you match or beat your recent best, and most likely on a personal record. A higher skill level in that water helps too. Sitting out the full rest makes the fish slightly bigger.
- **Waters.** Each muscle group feeds one water, and walking feeds the last:

  | Water | Fed by |
  |---|---|
  | River | Legs |
  | Lake | Back |
  | Coast | Chest |
  | Reef | Shoulders |
  | Stream | Arms |
  | Mangrove | Core |
  | Open sea | Walking |
  | ??? | It opens at skill level 10 in all seven waters above |

- **600 animals.** Each of the seven waters has 80 real animals, 560 in all: fish, but also other water animals such as crabs and jellyfish. The hidden water has 40 creatures invented for this app.
- **Six rarities.** Common, uncommon, rare, epic, legendary and abyssal. Epic animals need a skill level in their water. Legendary and abyssal ones need a personal record or several weeks of training kept up; abyssal ones need a high skill level as well. In the open sea, only weeks kept up count, never a record number of steps.
- **Weeks, not days.** Three working sets for a muscle group keep its week. A missed week takes some of the count away but never resets it to zero.
- **Journal.** Each animal has a page and three stamps: caught, shiny (a rare colouring) and trophy (a very large one). Animals you have not caught are shown as silhouettes.
- **Aquarium.** Your favourite catches swim here, drawn at relative sizes. It starts with 4 places and grows with the number of species caught, up to 24.
- **Steps.** With your permission, the app reads the daily step count from Health Connect. Every 2,500 steps make a cast into the open sea, up to 3 a day. Every 2,000 steps earn a bait, up to 5 a day, and a bait improves the odds of a rarer fish on one cast. Days when the app was not opened are caught up, for up to 7 days. Everything else works without steps.

## Privacy

Everything stays on the phone, except the backup and export files you choose to save elsewhere. There is no account and no server, and the app does not ask for the internet permission. Android's cloud backup is switched off, so your own backup file is the only copy of your data.

The app declares three permissions:

| Permission | What it is for |
|---|---|
| `USE_EXACT_ALARM` | Ending a rest on time, also while the app is closed |
| `POST_NOTIFICATIONS` | The rest countdown and the notice that a rest is over |
| `health.READ_STEPS` | Reading steps from Health Connect while the app is open |

Android asks you about notifications and steps. You can refuse either one and still log workouts.

## Requirements

- Android 14 (API level 34) or newer
- A phone held upright: the app is portrait only
- For the open sea, an app that writes your steps to Health Connect

## Build and install

You need the Android SDK and a JDK. The JDK that comes with Android Studio works. Set `JAVA_HOME` to the JDK and `ANDROID_HOME` to the SDK, or open the project in Android Studio.

Clone this repository, then run this in its folder:

```sh
./gradlew :app:assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

On Windows, use `.\gradlew.bat` in place of `./gradlew`.

Android accepts an update only if it is signed with the same key as the installed app. A debug build made on another computer usually has a different key. Save a backup in the app before you update, because uninstalling deletes all of its data.

### Tests

The tests that need no device:

```sh
./gradlew :core:test :app:testDebugUnitTest
```

The tests that need an emulator:

```sh
ANDROID_SERIAL=emulator-5554 ./gradlew :app:connectedDebugAndroidTest
```

In PowerShell, set the variable first with `$env:ANDROID_SERIAL = "emulator-5554"`. These tests erase the app's data, so the build refuses to run them on anything but an emulator.

## Project layout

- `core/`: the rules, in plain Kotlin without Android. Casting, skill, weeks and steps, records and set comparison, the file formats, and the code that draws the animals. All the numbers of the game are in `GameConfig.kt`.
- `app/`: the Android app. Jetpack Compose screens, the Room database, the rest timer and the Health Connect reader. The animals and the exercise library are data files in `app/src/main/assets/`.
- `tools/exercise-source/`: the source of the exercise library, with its licence.
- `art/`: the pictures on this page.

## Status and limits

The logger and the game are both built. This is a private project for one phone, not a store release.

- The rules in `core/` have unit tests, including a simulation of how fast the journal fills up. The database, backup, import, rest timer and screens have tests that run on an emulator.
- The automated tests use made-up step counts, not a real step counter.
- Some phone makers stop background apps aggressively. That can delay or block the notice that a rest is over, and no test here covers it.
- After the phone restarts during a rest, the notice comes back only once the app is opened again.
- The Hevy exchange was tried by hand with real files in both directions: the app imports Hevy's CSV exports, and Hevy's importer accepts the app's export.
- The app is in English, and gym weights are in kilograms only.

## Credits

- **Animal facts.** Most names, sizes and habitats of the fish come from FishBase, edited by R. Froese and D. Pauly. Its data is licensed under Creative Commons Attribution-NonCommercial 4.0 and is used here without any commercial purpose. Some sizes are rounded or estimated from it. Facts on the other animals, and some on fish, come from the sources listed in [`NOTICE`](NOTICE). Every real animal also lists its own sources in the roster files. The descriptions and drawings were made for this app.
- **Exercise library.** From free-exercise-db by yuhonas on GitHub, a re-worked version of wrkout/exercises.json, with some exercises added for this app. The exercise data is in the public domain under The Unlicense. Its pictures are not used.
- **Fonts.** Jersey 10 and Jersey 15, by The Soft Type Project Authors, under the SIL Open Font License 1.1. The licence texts are in `app/src/main/assets/licenses/`.
- **Colours.** The ENDESGA 32 palette.

See [`NOTICE`](NOTICE) for the full list of data sources and links to them.
