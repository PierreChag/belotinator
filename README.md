# Belotinator

A small Android application to quickly compute the score when playing Belote Bridgée.

## Features

- Players management, with statistics computed from the finished games
  (win rate, success as taker by trump, declarations, best teammate…).
- Games of 4 players in 2 teams, with a configurable goal (3000 points by default).
- For each round: taker, trump (♣ ♦ ♥ ♠, no trump, all trumps), first player,
  declarations and points. The score of the round is computed live, including
  capot, failed contracts and ties (*litige*: the points are given to the winner of the next round).
- Any round can be deleted (with undo): the whole game is computed again.
- History of all the games, light and dark themes, English and French.

## Build

- Android Studio (recent version), JDK 21+
- `./gradlew assembleDebug` to build, `./gradlew testDebugUnitTest` to run the unit tests of the score engine.

Stack: Java, AGP 9.5, Gradle 9.9, compile/target SDK 37, min SDK 24, Material 3, AndroidX Navigation.
Versions are declared in `gradle/libs.versions.toml`.
