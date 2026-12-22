# Baduk KataGo

> [!WARNING]
> This is a prototype: it only measures how fast [KataGo](https://github.com/lightvector/KataGo)
> plays on a phone. It is not ready for use.

It will become the plugin that lets [Baduk](https://github.com/enricodelazzari/baduk-client) play
against KataGo.

This repository contains no KataGo files. The build downloads the official sources, checks them
and compiles them for the phone, and the app downloads the neural networks from KataGo's own sites:

- **Fast**, `b10c128`: small and old, from the KataGo repository.
- **Strong**, `tf2-b10c384`: modern and slower, from katagotraining.org.

## Trying it

1. Install the APK. It needs Android 8 or later and a 64-bit ARM processor, like nearly all phones.
2. Tap one of the "Download" buttons. "Choose a file" takes any other `.bin.gz` network, for
   example from [katagotraining.org](https://katagotraining.org/networks/).
3. Tap "Time a move".

The app times one move with a single visit, which is KataGo's first instinct, and then with 50
visits, using half of the processor's cores and all of them.

## Structure

- `engine/`: downloads and builds KataGo, with its Eigen backend, which only needs the processor.
- `app/`: runs KataGo in its own process and talks to it with GTP, the usual protocol of go
  programs.

## Building

You need JDK 21 and the Android SDK, with platform 37.2, NDK 29.0.14206865 and CMake 3.22.1, and
`ANDROID_HOME` set.

```sh
./gradlew :app:testDebugUnitTest    # tests, no phone needed
./gradlew :app:installDebug         # install on the connected phone
```

To update KataGo, change its version and hash in `engine/CMakeLists.txt`.

One test plays with the real KataGo. It needs a KataGo program for the computer and a network, and
is skipped without them:

```sh
KATAGO=/path/to/katago KATAGO_NETWORK=/path/to/network.bin.gz ./gradlew :app:testDebugUnitTest
```

With `DOWNLOAD_NETWORKS=1` the tests also download the networks and check them.

## License

[MIT](LICENSE). KataGo and the libraries it uses have
[their own licenses](https://github.com/lightvector/KataGo/blob/master/LICENSE), and so do the
[networks](https://katagotraining.org/network_license/).
