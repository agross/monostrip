# F-Droid distribution

The `fdroid` flavor leaves updates to the F-Droid client. It excludes the [GitHub updater](../app/src/github/), OkHttp, Gson and the permissions for internet access, network state, boot and package installation. Both flavors keep the same notification, overlay and optional lock-screen features.

Both APKs have the same application ID, release certificate and version code. They replace each other. Installing a newer release from another channel can change whether MonoStrip has internet access. Check the filename before switching. The GitHub updater selects only the unsuffixed APK.

## Build and verify

Use the [Android build environment](../README.md#build) and add its Build Tools directory to `PATH` so Python can find `aapt2`. For a tag of the form `0.RUN.0`, set `RUN` to the middle number. For example, to test run 123 locally, use

```sh
./gradlew --project-prop ciRunNumber=123 assembleRelease
python3 tests/distribution.py
```

The [release checks](../tests/distribution.py) inspect the compiled manifests and DEX files. CI signs each APK separately with the same key, verifies the certificate and publishes these assets with a SHA-256 file for each.

- `monostrip-0.RUN.0.apk` includes the GitHub updater.
- `monostrip-0.RUN.0-fdroid.apk` is the offline build.

## Submit to F-Droid

After the first signed offline release is available, fetch its tag locally. Set `TAG` to that tag and `FDROIDDATA` to a checkout of [fdroiddata](https://gitlab.com/fdroid/fdroiddata). From the MonoStrip root, generate the initial recipe once.

```sh
./fdroid/metadata.sh "$TAG" > "$FDROIDDATA/metadata/de.therightstuff.monostrip.yml"
cd "$FDROIDDATA"
fdroid lint de.therightstuff.monostrip
fdroid build --test de.therightstuff.monostrip
```

Check the rebuild against the signed offline asset using [F-Droid's reproducible build process](https://f-droid.org/en/docs/Reproducible_Builds/). Submit the metadata file in an [fdroiddata merge request](https://gitlab.com/fdroid/fdroiddata/-/blob/master/CONTRIBUTING.md). The listing text and icon come from [Fastlane metadata](../fastlane/metadata/android/en-US/).

The initial recipe pins the tag's commit. Later tag checks extract RUN and add 1000 to obtain the version code. The prebuild step reverses that calculation to supply the same Gradle property as CI. After Gradle builds the APK, the recipe uses `zipalign.py --pad-like-apksigner --replace 4` from F-Droid’s `reproducible-apk-tools` to match the ZIP alignment padding written by the release signer. This preserves the contents of each APK entry.

F-Droid verifies the developer-signed APK against its rebuild and the pinned public certificate fingerprint. No private signing material is needed.
