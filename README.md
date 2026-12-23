# FPPuck Community

An unofficial Android app for following the Federal Prospects Hockey League: schedules, scores, standings, teams, player statistics, shots on goal, live play-by-play, achievements, award ribbons, and team alerts.

This is the open-source edition of FPPuck 1.0. It is the same app as the official release, with private keys, private server addresses, signing files and team logos left out. Its application ID is `org.fppuck.community`, so it installs alongside the official app.

## Build

Install JDK 21 or newer and Android SDK Platform 37. Open the project in Android Studio, or set `JAVA_HOME` and `ANDROID_HOME` for your machine. Do not commit `local.properties`.

The official Gradle 9.6.0 wrapper is included. Its distribution checksum is pinned in `gradle/wrapper/gradle-wrapper.properties`.

```sh
./gradlew :app:assembleDebug :app:lintDebug :app:testDebugUnitTest
```

On Windows use `./gradlew.bat`. The debug APK is written to `app/build/outputs/apk/debug/app-debug.apk` and uses your local Android debug signing key.

Out of the box, scores, schedules, standings, teams, players, favorites, themes and achievements all work from public league data. Sign-in, ribbons, alerts, the news feed and update reminders stay switched off until you connect your own services.

## Connecting your own services

Nothing in this repository points at the official FPPuck servers or Firebase project.

**Firebase (Google sign-in and push alerts).** Create a Firebase project, add an Android app with the ID `org.fppuck.community`, and put its `google-services.json` in `app/`. The build turns sign-in and alerts on when that file is present. The file is ignored by git; never commit it.

**Account server and news feed.** Add these to `~/.gradle/gradle.properties` (or pass them with `-P`):

```properties
fppuck.accountApiBaseUrl=https://accounts.example.com/api
fppuck.newsBaseUrl=https://news.example.com
```

The account server handles sign-in sessions, account names, ribbons, synced favorites, account deletion (its site's `/account` page) and the public update check (`GET /api/version`). The news service serves `/v1/news`. These servers are not part of this repository. Left empty, the app skips them.

Push alerts are sent to Firebase Cloud Messaging topics: `fppuck_team_<ABBR>` for each team and `fppuck_all_puck_drops` for every puck drop. You need your own sender to use them.

**Release signing.** Point the `FPPUCK_SIGNING_PROPERTIES` environment variable at a private properties file with `storeFile`, `storePassword`, `keyAlias` and `keyPassword`. Keep that file and the keystore out of the repository.

## Data and privacy

Sports information and media are fetched from public FPHL/HockeyShift and linked league media services, which receive ordinary network metadata such as your IP address. With no services connected, favorites and settings stay on the device and nothing is sent to a developer server. If you connect Firebase or your own servers and publish a build, you are responsible for its privacy policy; replace the in-app Privacy Policy text with your own.

Do not add production credentials or private endpoints to a public fork. See [SECURITY.md](SECURITY.md) and [CONTRIBUTING.md](CONTRIBUTING.md).

## Attribution

This project is not affiliated with or endorsed by the FPHL or its teams. League names, marks, statistics, and media remain subject to their owners' rights. The source-code license does not grant rights to third-party content. See [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md).

## License

Original project code is licensed under the [MIT License](LICENSE). Third-party rights and notices remain separate.
