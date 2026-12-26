# Baduk KataGo

> [!IMPORTANT]
> This app is no longer needed: since version 0.108 [Baduk](https://github.com/enricodelazzari/baduk-client/releases/latest)
> has KataGo inside. Remove Baduk KataGo, then download the networks again from Baduk. There will be no new versions.

The plugin that lets [Baduk](https://github.com/enricodelazzari/baduk-client) play against
[KataGo](https://github.com/lightvector/KataGo), on the phone and without a connection. It imitates
people of any level, from 20 kyu to 9 dan, or plays at its best. It also reviews finished games.

This repository contains no KataGo files. The build downloads the official sources, checks them
and compiles them for the phone, and the app downloads the neural networks from KataGo's own sites.

## Using it

1. Install the APK. It needs Android 8 or later and a 64-bit ARM processor, like nearly all phones.
   It must be signed with the same key as Baduk.
2. Open it and tap "Download": the networks take 110 MB. A third one, of 38 MB, is optional: it is
   much stronger but slow, and only serves the deep analysis of finished games.
3. In Baduk, tap "Play the AI", or "Analysis" in a finished game.

## Structure

- `engine/`: downloads and builds KataGo, with its Eigen backend, which only needs the processor.
- `app/`: runs KataGo in its own process, talks to it with GTP, the usual protocol of go programs,
  and offers it to Baduk as a service. `GoEngine.aidl` describes the service: any other engine
  could offer the same one.

## Building

You need JDK 21 and the Android SDK, with platform 37.2, NDK 29.0.14206865 and CMake 3.22.1, and
`ANDROID_HOME` set.

```sh
./gradlew :app:testDebugUnitTest    # tests, no phone needed
./gradlew :app:installDebug         # install on the connected phone
```

To update KataGo, change its version and hash in `engine/CMakeLists.txt`, and its version in
`Versions.kt`. The app tells its users when KataGo has a newer release, but cannot install it: Android
only runs programs that come with an app.

One test plays with the real KataGo. It needs a KataGo program for the computer and a folder with
the two networks, and is skipped without them:

```sh
KATAGO=/path/to/katago KATAGO_NETWORKS=/path/to/folder ./gradlew :app:testDebugUnitTest
```

With `DOWNLOAD_NETWORKS=1` the tests also download the networks and check them.

## Releasing

Every push is tested and built by GitHub Actions. To publish a version, write it in
`app/build.gradle.kts`, with a `versionCode` greater than the last one, and push to `main` a commit called
`Release` and the version, such as `Release 0.12`: GitHub Actions creates the tag and the release, and
Baduk offers it to its users. A tag pushed
by hand works too.

The repository needs the same secrets as
[Baduk](https://github.com/enricodelazzari/baduk-client#releasing), with the same key: Baduk ignores
engines signed by others. Without them nothing is published.

## Privacy

The app collects nothing. It only connects when asked: to KataGo's sites, to download the networks,
and to GitHub, to look for a new version of KataGo.

## License

[MIT](LICENSE). KataGo, its networks, the libraries and the font have their own licenses, listed in the app.
