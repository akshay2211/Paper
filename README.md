![Preview image](media/banner.webp)

# Paper — A Minimal Notes App
[![](https://androidweekly.net/issues/issue-496/badge?style=flat-square)](https://androidweekly.net/issues/issue-496)
[![](https://img.shields.io/badge/APK-1.0.0-black?style=flat-square&logo=googleplay)](https://play.google.com/store/apps/details?id=io.ak1.paper)
[![Android Arsenal](https://img.shields.io/badge/Android%20Arsenal-Paper-green.svg?style=flat-square)](https://android-arsenal.com/details/3/8296)

A minimal, local-first notes app built with [Kotlin Multiplatform](https://kotlinlang.org/docs/multiplatform.html) and
[Compose Multiplatform](https://www.jetbrains.com/compose-multiplatform/), running from a single codebase on
**Android, iOS, Desktop (JVM) and Web (Wasm/JS)**.

Under the hood: Room (KMP), DataStore, Coroutines/Flow, Navigation-Compose, Koin, Coil and
[DrawBox](https://github.com/akshay2211/DrawBox).

## Features

* **Block editor** — headings, lists, quotes, to-dos and a `/` slash menu
* **Nested pages** — pages inside pages, with breadcrumbs and a page-tree sidebar on wide screens
* **Folders** — organise notes into folders
* **Doodles & images** — sketch on canvas (DrawBox) and attach photos
* **Version history** — snapshot, browse, preview and restore earlier versions of a note
* **Search** across all notes
* **Light & dark themes** — a GoodNotes-inspired card-sheet home with a coral · lime · sky palette
* **AI assistant** *(optional)* — text transforms and ask-your-notes chat; bring your own Anthropic API key

Everything works fully offline; notes live on-device in Room.

## Screenshots

<img src="media/home_light.png" alt="Home" width="23%"/> <img src="media/home_checklist.png" alt="Checklist card" width="23%"/> <img src="media/editor_light.png" alt="Editor" width="23%"/> <img src="media/settings_dark.png" alt="Settings in dark mode" width="23%"/>

## Running it

| Target | Command |
|---|---|
| Android | open in Android Studio and run `app`, or `./gradlew :app:installDebug` |
| Desktop (JVM) | `./gradlew :composeApp:run` |
| Web (Wasm) | `./gradlew :composeApp:wasmJsBrowserDevelopmentRun` |
| iOS | open `iosApp/iosApp.xcodeproj` in Xcode and run (set your team; the project uses a `$(TEAM_ID)` placeholder) |

## Project structure

```
app/              Android app (Views-free, Compose)
composeApp/       Desktop, Web and iOS entry points
iosApp/           Xcode wrapper project
core/             design system + shared UI
domain/           models, repositories, use-cases (and open-core seams)
data/             Room database, DataStore, sync port
feature/          home, note editor, search, settings
local-modules/    OPTIONAL private add-ons (ignored by git, absent in OSS builds)
```

Paper is **open-core**: this repository is the complete, fully functional app. Optional cloud
features (sync, account, AI proxy) plug in through small interfaces in `domain/` that default to
no-ops; dropping a module into `local-modules/` binds real implementations, and
`-Ppaper.localModules=false` reproduces the pure open configuration.

## Testing

```bash
./gradlew :app:testDebugUnitTest            # unit + UI tests (Robolectric)
./gradlew :app:verifyRoborazziDebug         # screenshot regression tests
./gradlew :app:recordRoborazziDebug         # (re)record screenshot goldens
```

Record and verify screenshots with `-Ppaper.localModules=false` if you keep private modules in
`local-modules/` — goldens capture the open configuration that CI builds.

## Roadmap

* Share notes & real-time collaboration (seams already in `domain/share`, `domain/collab`)
* Publish a note to the web
* Cloud sync & accounts
* Streaming AI responses

Thanks to
----------
[DrawBox](https://github.com/akshay2211/DrawBox) for providing the ability to create dynamic doodles on canvas.

Contribute
----------
Interested in seeing a particular feature implemented in this app?
Please open a new [issue](https://github.com/akshay2211/paper/issues).

License
-----------------
Licensed under the Apache License, Version 2.0, [click here for the full license](/LICENSE).

Bundled assets: the [Outfit](https://github.com/Outfitio/Outfit-Fonts) typeface is licensed under the
[SIL OFL 1.1](/OFL.txt); in-app icons are derived from [Tabler Icons](https://tabler.io/icons) (MIT).

Author & support
-----------------
This project was created by [Akshay Sharma](https://akshay2211.github.io/).

If this project helps you reduce time to develop, you can give me a cup of coffee :)

[![paypal](https://www.paypalobjects.com/en_US/i/btn/btn_donateCC_LG.gif)](https://www.paypal.me/akshay2211)
