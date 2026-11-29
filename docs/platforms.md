# Running Paper on each platform

The Android app (`:app`) is unchanged. All other platforms are driven by the
`:composeApp` module, which shares every KMP feature module (`feature:home`,
`feature:note`, `feature:search`, `feature:settings`) — rich-text notes,
doodles (drawbox 2.x) and media previews run everywhere. Camera/gallery
capture is gated behind `feature:note`'s platform seam
(`platform/Platform.kt`) and currently only Android provides it; other
platforms simply don't show those rows in the options sheet.

## Android

```sh
./gradlew :app:installDebug
```

## Desktop (JVM)

```sh
./gradlew :composeApp:run
```

Packaged installers (`.dmg` / `.msi` / `.deb`):

```sh
./gradlew :composeApp:packageDistributionForCurrentOS
```

Storage: Room (BundledSQLiteDriver) + DataStore under `~/.paper/`.

## iOS

Open `iosApp/iosApp.xcodeproj` in Xcode and run the `iosApp` scheme, or from
the terminal:

```sh
cd iosApp
xcodebuild -project iosApp.xcodeproj -scheme iosApp \
  -destination 'platform=iOS Simulator,name=iPhone 17 Pro' build
```

The Xcode build invokes `:composeApp:embedAndSignAppleFrameworkForXcode` to
build the Kotlin framework. To sign for a device, set `TEAM_ID` in
`iosApp/Configuration/Config.xcconfig`. Storage: Room + DataStore in the app's
Documents directory.

## Web — Wasm (primary) and JS (fallback for older browsers)

Dev server with hot reload:

```sh
./gradlew :composeApp:wasmJsBrowserDevelopmentRun   # modern browsers
./gradlew :composeApp:jsBrowserDevelopmentRun       # Kotlin/JS fallback
```

Production bundles land in `composeApp/build/dist/{wasmJs,js}/productionExecutable`:

```sh
./gradlew :composeApp:wasmJsBrowserDistribution :composeApp:jsBrowserDistribution
```

Room/DataStore publish no js/wasmJs artifacts, so the web targets use their
own data layer: notes and the theme preference are persisted to
`localStorage` as JSON (`composeApp/src/webMain/kotlin/io/ak1/paper/data/
WebPersistence.kt`); doodles drawn on web are kept in-memory for the tab
(previews render from `data:` URIs) — persisting them is a follow-up
(`InMemoryData.kt`). Storage failures (privacy mode, quota) degrade to
in-memory behavior.

## Version alignment gotcha

`:composeApp` pins individual CMP artifacts (`runtime`, `foundation`, `ui`,
`components-resources`, `material3`) in the version catalog. These MUST match
the versions the `composeMultiplatform` plugin itself resolves (material3 is
on its own release train). A mismatched generation (e.g. 1.12.x artifacts
while the plugin is on 1.11.x) compiles fine but fails at runtime on
js/wasm with a `WebAssembly LinkError` from `skiko.mjs`, because the Skiko web
runtime ships with the plugin. Bump them together with `composeMultiplatform`;
verify the aligned set with
`./gradlew :core:ui:dependencies --configuration desktopCompileClasspath`.
