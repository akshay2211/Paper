# Running Paper on each platform

The Android app (`:app`) is unchanged. All other platforms are driven by the
`:composeApp` module, which shares the KMP feature modules (`feature:home`,
`feature:search`, `feature:settings`) plus a shared text-only note editor.
Doodles, camera and image attachments remain Android-only until `feature:note`
is converted (Phase 4).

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

Web storage is **in-memory only** (Room/DataStore publish no js/wasmJs
artifacts): notes live for the lifetime of the tab. localStorage/IndexedDB
persistence is a follow-up; the implementations live in
`composeApp/src/webMain/kotlin/io/ak1/paper/data/InMemoryData.kt`.

## Version alignment gotcha

`:composeApp` pins individual CMP artifacts (`runtime`, `foundation`, `ui`,
`components-resources`, `material3`) in the version catalog. These MUST match
the versions the `composeMultiplatform` plugin itself resolves (material3 is
on its own release train — 1.9.0 for CMP 1.11.x). A newer generation (e.g.
1.12.x while the plugin is 1.11.1) compiles fine but fails at runtime on
js/wasm with a `WebAssembly LinkError` from `skiko.mjs`, because the Skiko web
runtime ships with the plugin. Bump them together with `composeMultiplatform`;
verify the aligned set with
`./gradlew :core:ui:dependencies --configuration desktopCompileClasspath`.
