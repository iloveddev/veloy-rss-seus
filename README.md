# Veylo

![License](https://img.shields.io/badge/license-Apache%202.0-blue) ![Android](https://img.shields.io/badge/Android-8.0%2B-green) ![Kotlin](https://img.shields.io/badge/Kotlin-Jetpack%20Compose-purple)

**A native, read-only RSS client for the S.EUS community.** Developed by IDE Labs.

[Website](https://veylo.fs.kg) · [APK releases](https://github.com/iloveddev/veylo-releases) · [IDE Labs](https://ide.fs.kg)

## Features

- Public RSS feeds, creator discovery and profiles.
- Guest mode and OAuth 2.0 with PKCE.
- Local subscriptions, offline caching and rich publication rendering.
- Native Android interface with Kotlin and Jetpack Compose.
- Read-only access: no publishing or modification of S.EUS posts.

## Build from source

Requires JDK 17 and Android SDK 35. Open `RSS-IDE` in Android Studio or use Gradle from that directory. Configure your own signing key; never distribute private signing credentials.

```sh
cd RSS-IDE
./gradlew testDebugUnitTest lintDebug assembleDebug
```

See [build guide](RSS-IDE/BUILD.md) for details. Builds have not been verified as part of this documentation update.

## Documentation

- [Android project](RSS-IDE/README.md)
- [API integration](RSS-IDE/API-INTEGRATION.md)
- [OAuth setup](RSS-IDE/OAUTH-SETUP.md)
- [Security](RSS-IDE/SECURITY.md)
- [Versioning](RSS-IDE/VERSIONING-POLICY.md)
- [Contributing](CONTRIBUTING.md)

## License

Copyright 2026 IDE Labs. Licensed under [Apache License 2.0](LICENSE), subject to applicable third-party rights. Commercial use and modifications are permitted under its terms. Preserve required notices; see [NOTICE](NOTICE). No trademark rights are granted by the license.
