# DI with Hilt

A standalone Android project for Seminar 16. The app lets you save notes, open their details, write a two-step draft, and browse a Room-backed cache of GitHub users. Open this folder in Android Studio with the Studio JDK and Android SDK 37.

## Run and test

| Target | Windows command from this folder |
|---|---|
| Real Room app | `.\gradlew.bat :app:assembleRealDebug` |
| Sample notes app | `.\gradlew.bat :app:assembleFakeDebug` |
| Manual DI comparison | `.\gradlew.bat :manual:assembleDebug` |
| JVM tests | `.\gradlew.bat test` |
| Hilt device tests | `.\gradlew.bat :app:connectedRealDebugAndroidTest` |

On Linux and macOS, use `./gradlew`. Select `realDebug` or `fakeDebug` in Android Studio’s Build Variants window. The sample app has its own package ID and stores its notes in memory. The GitHub screen reads its cache before the network responds. If refresh fails, any cached users remain available.

## Modules

| Module | Responsibility |
|---|---|
| `:core` | Plain Kotlin contracts, fake repository, and constructor-injection exercise |
| `:data` | Room, Retrofit, repositories, and qualified network and dispatcher bindings |
| `:feature-notes` | Compose screens and Hilt ViewModels |
| `:app` | Android entry points, Navigation, flavor bindings, scope lab, and Hilt instrumentation |
| `:manual` | A separately runnable application with an `AppContainer` and explicit ViewModel factories |

## Hilt components

```mermaid
flowchart TD
    Singleton["SingletonComponent · database, network clients, repositories"]
    Retained["ActivityRetainedComponent · configuration-change lifetime"]
    Activity["ActivityComponent · activity injection"]
    ViewModel["ViewModelComponent · SavedStateHandle and scoped objects"]
    Fragment["FragmentComponent"]
    Receiver["Broadcast receiver injection"]
    Singleton --> Retained
    Singleton --> Receiver
    Retained --> Activity
    Retained --> ViewModel
    Activity --> Fragment
```

## App dependencies

```mermaid
flowchart LR
    Notes["Notes, detail and draft screens"] --> VMs["Hilt ViewModels"]
    VMs --> NoteRepo["NoteRepository"]
    VMs --> Handle["SavedStateHandle"]
    NoteRepo --> DAO["RoomNoteRepository → NoteDao"]
    NoteRepo --> Fake["FakeNoteRepository in sample variant"]
    DAO --> DB["AppDatabase"]
    DB --> Context["ApplicationContext"]
    Users["GitHub screen"] --> UsersVM["UsersViewModel"]
    UsersVM --> Repository["OfflineUserRepository"]
    Repository --> Cache["RoomUserCache"]
    Cache --> DB
    Repository --> Dispatcher["IoDispatcher"]
    Repository --> Remote["GitHubService"]
    Remote --> Retrofit
    Retrofit --> BaseUrl
    Retrofit --> API["ApiClient · 10 seconds"]
    Download["DownloadConnection"] --> Client["DownloadClient · 60 seconds"]
```

The handout specifies Dagger Hilt 2.57.1. This project uses 2.60.1 with Android Gradle Plugin 9.5.3 and KSP because AGP 9 support started in Hilt 2.59. Device tests replace the production providers with an in-memory database and MockWebServer. See [NOTES.md](NOTES.md) for the 30 exercises and observations. [Hilt Gradle setup](https://dagger.dev/hilt/gradle-setup.html) · [Dagger 2.59 release](https://github.com/google/dagger/releases/tag/dagger-2.59)
