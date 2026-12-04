# Seminar 16 · Dependency injection with Hilt

These notes follow the handout. The lecture slides were unavailable. The experiments distinguish the app’s real, sample, and manual builds.

## 1–5 · Fundamentals and manual DI

**Q1.** `HardCar` can be tested with its built-in working petrol engine, but its public API cannot simulate a broken engine. `Car` accepts an `Engine`, so the JVM test supplies a fake returning false and verifies that the failed start propagates.

**Q2.**

| Snippet | Classification | Why |
|---|---|---|
| `Room.databaseBuilder(...).build()` | Construct | The class builds its dependency itself. |
| `ApiInstance.service` | Grab | The class looks up a shared value. |
| `Repo(api: Api)` | Supplied | A caller provides the dependency in the constructor. |
| `LocalContext.current` | Grab | The composable reads a composition-provided value by looking it up. |
| `by viewModels()` with a custom factory | Supplied | The framework uses the caller’s factory to supply the ViewModel. |
| `@Inject lateinit var logger` | Supplied | Hilt sets the field on the Android-created object. |

**Q3.** The `:manual` application exposes a lazily initialized `AppContainer`. Its Notes, GitHub, and Objects tabs reuse the same captured dependencies. The Objects tab shows individual creation counters. After visiting all three tabs on API 37, the Objects tab showed a count of 1 for the client, Retrofit, GitHub service, database, DAO, and both repositories. These objects belong to the application lifetime in this example. [Manual construction counters](evidence/manual-counters.png)

**Q4.** The manual implementation has its own app module so it can run alongside the Hilt version and the earlier Room project. Its activity reads one container from the application and uses constructor arguments and explicit factories for the rest. The two implementations share the feature screens and data layer. The standalone manual module adds three files and 160 lines, counting its Kotlin source, manifest, and Gradle script.

**Q5.** The [dependency diagram](README.md#app-dependencies) shows the same paths for notes and cached users. Adding a dependency by hand requires changes to factory wiring, a lifetime decision, and care to avoid duplicate expensive objects. Hilt generates the construction and factory glue. Choosing lifetimes, qualifying keys, and keeping dependencies within the correct lifetime remain design decisions.

## 6–10 · Hilt setup

**Q6.** The root declares the Hilt plugin with `apply false`. The app and relevant libraries apply it and KSP, with runtime and compiler dependencies in the version catalog. The installed AGP 9 setup uses Hilt 2.60.1. Removing the app compiler or plugin in isolated builds produced these messages.

```text
The Hilt Android Gradle plugin is applied but no com.google.dagger:hilt-compiler dependency was found.
[Hilt] Expected @HiltAndroidApp to have a value. Did you forget to apply the Gradle Plugin? (com.google.dagger.hilt.android)
```

The first message points to the app’s KSP dependency. The second points to the Gradle plugin that configures Hilt’s generated superclass. [Hilt Gradle setup](https://dagger.dev/hilt/gradle-setup.html)

**Q7.** The manifest names the `@HiltAndroidApp` class `App`. The generated `app/build/generated/hilt/component_sources/realDebug/uz/ttpu/hiltnotes/Hilt_App.java` extends `Application`, builds the singleton component with `ApplicationContextModule`, and calls `injectApp` in `onCreate` before forwarding to `super.onCreate`. Removing the manifest registration would make Android create the default `Application`. An activity then cannot find the Hilt component manager it expects. Removing the annotation similarly removes the generated application host.

**Q8.** `MainActivity` receives a non-private `@Inject lateinit var logger`. The private-field build failed with `Dagger does not support injection into private fields`. If the activity annotation is removed while the code still reads that field, Kotlin throws `UninitializedPropertyAccessException`. Android constructs its framework components, so Hilt injects their fields after construction. Constructor injection is preferred for classes the app owns because it makes required dependencies explicit and is easy to exercise with fakes.

**Q9.** Two fields request the chain `A → B → C`. Each chain is unscoped, so each request constructs `C`, then `B`, then `A`. On API 37 the log showed `C, B, A, C, B, A` and `A references are equal: false`.

**Q10.** Start with the line naming the missing key or circular dependencies. Read the request path in order through each constructor or provider until the final injection site. Provide an interface binding with `@Binds` or a third-party construction with `@Provides`. Resolve a cycle by splitting the responsibilities, or defer one truly late lookup with a provider where appropriate.

## 11–15 · Modules and qualifiers

**Q11.** `LoggingModule` binds `Logger` to `LogcatLogger`. Changing the implementation parameter to `FileLogger` redirects all consumers to an app-private file. The file implementation queues writes off the caller’s thread.

**Q12.** `NetworkModule` provides the API client, the download client, Retrofit, and `GitHubService`. Provider messages show when those objects are first requested. On API 37, the real app showed one `created Retrofit` and one `created GitHubService` entry in the same process while visiting Notes, GitHub and DI lab. The first visit to GitHub requested them.

**Q13.** `DatabaseModule` binds one Room database using `@ApplicationContext` and supplies the DAO from it. Plain `Context` is an unsatisfied key here. There are separately qualified application and activity contexts, and their lifetimes differ. The isolated build reported this error.

```text
[Dagger/MissingBinding] android.content.Context cannot be provided without an @Provides-annotated method.
```

**Q14.** The API uses a client with a 10-second call timeout. `DownloadConnection` receives the 60-second client. `@Named("api")` and `@Named("download")` could distinguish the same two keys. Custom qualifier types make refactoring safer and spelling mistakes visible to the compiler. Removing one qualifier asks for an unqualified client. The isolated build reported this error.

```text
[Dagger/MissingBinding] okhttp3.OkHttpClient cannot be provided without an @Inject constructor or an @Provides-annotated method.
```

**Q15.** The base URL and I/O dispatcher use their own qualifiers in `ConfigurationModule`. The offline repository takes the dispatcher in its constructor and moves the refresh into `withContext`. A JVM test supplies `StandardTestDispatcher`, a fake remote, and an in-memory cache.

## 16–20 · Components and scopes

**Q16.** Prediction before the device run. The after-recreation column refers to the first activity and its retained ViewModel.

| Object | Activity 1 | Activity 2 | ViewModel in Activity 1 | After recreation |
|---|---|---|---|---|
| Unscoped | First instance | Different | Different again | New activity instance, original ViewModel instance |
| Singleton | Shared | Same | Same | Same |
| Activity retained | First activity’s instance | Different | Same as Activity 1 | Activity 1’s original instance |
| ViewModel scoped | Unavailable | Unavailable | One per ViewModel | The same ViewModel instance and dependency |

API 37 observation. All applicable predictions matched.

| Object | Activity 1 | Activity 2 | ViewModel in Activity 1 | After recreation |
|---|---|---|---|---|
| Unscoped | 6 | 9 | 7 | Activity 8, ViewModel 7 |
| Singleton | 3 | 3 | 3 | 3 |
| Activity retained | 3 | 4 | 3 | 3 |
| ViewModel scoped | Unavailable | Unavailable | 3 | 3 |

**Q17.** See the [component diagram](README.md#hilt-components). A singleton cannot request an activity-scoped object from a child component. An activity can request a singleton from its parent. An activity cannot inject a ViewModel-scoped dependency because the activity and ViewModel components are siblings. Activity-retained and ViewModel state can survive configuration changes, while the activity and its direct scope are recreated. [Hilt components](https://dagger.dev/hilt/components.html)

**Q18.** A singleton depending on an activity-scoped object could keep a destroyed activity and its views alive. A singleton depending on `@ActivityContext` would similarly store an activity’s context beyond its intended lifetime. The isolated builds reported one error for each invalid request.

```text
[Dagger/IncompatiblyScopedBindings] uz.ttpu.hiltnotes.App_HiltComponents.SingletonC scoped with @Singleton @jakarta.inject.Singleton may not reference bindings with different scopes:
[Dagger/MissingBinding] @dagger.hilt.android.qualifiers.ActivityContext android.content.Context cannot be provided without an @Provides-annotated method.
```

**Q19.** The app depends directly on `:data` and `:feature-notes`. The database module lives in `:data`, and the ViewModels and screens live in `:feature-notes`. The app supplies the selected repository binding and owns the Hilt application. Removing `:data` from the app’s configuration produced these KSP messages.

```text
InjectProcessingStep was unable to process 'downloads' because 'DownloadConnection' could not be resolved.
ModuleProcessingStep was unable to process 'uz.ttpu.hiltnotes.NotesBinding' because 'RoomNoteRepository' could not be resolved.
```

Both types are supplied by the data module. The app needs that module on its compile classpath for the Hilt aggregating build.

**Q20.** Use an app-scoped session manager for one launch, a ViewModel or ViewModel scope for screen state, and a singleton for an expensive thread-safe HTTP client. Leave a cheap stateless formatter unscoped. Read the current token from the session for each authenticated request so a singleton never captures a stale token. Scope is a lifetime and ownership decision.

## 21–25 · Android entry points and navigation

**Q21.** The Hilt app uses the flavor repository module, Hilt constructors, and `hiltViewModel()` at the navigation destinations. Its application contains no manual container. The paired `:manual` app keeps the explicit wiring visible. Its source declares one application container and two explicit factory blocks. The Hilt app uses zero manual containers and zero handwritten ViewModel factories.

**Q22.** The route `note/{noteId}` declares a `Long` argument. The detail ViewModel reads that argument from `SavedStateHandle` and observes the selected row. A JVM test constructs its handle with `noteId = 7L`. The device test reopened the same detail and verified its body after `ActivityScenario.recreate()`. A separate cold-launch attempt after backgrounding the app returned to the list, so recreation of the original task after process death remains unverified.

**Q23.** `realDebug` binds the Room implementation. `fakeDebug` gets a different application ID and supplies a fake with two sample notes. Writes in the sample build affect its in-memory state. Both modes were opened on API 37. The real build displayed a newly saved note and the sample build displayed the seeded notes. [Real Room build](evidence/real-notes.png) · [Sample build](evidence/sample-notes.png)

**Q24.** The app sends an explicit broadcast to its own unexported receiver. Hilt injects receiver members through the generated superclass’s `onReceive()`, so the receiver calls `super.onReceive()` before reading its injected logger. The device test sent the broadcast and verified `Lab broadcast received and logged.` in the DI lab. Removing that call skips the injection point for this receiver.

**Q25.** Title and Body use the `edit` graph’s back stack entry to obtain the same draft ViewModel. The second screen displays the title from the first, and saving exits the graph. `DraftViewModel.onCleared()` logs when the graph’s store is cleared.

The device run logged `DraftViewModel cleared` after saving and leaving the edit graph.

## 26–30 · Testing and capstone

**Q26.** `@TestInstallIn` removes a named production module from the test component and installs a test replacement. `@HiltAndroidTest` defines the test component, `HiltAndroidRule` prepares and injects it, and the custom runner supplies `HiltTestApplication`. A unit test that calls an injected constructor directly needs none of that infrastructure. [Hilt testing](https://dagger.dev/hilt/testing.html)

**Q27.** The plain Kotlin tests exercise Cars and Engines. The local JVM suites exercise the offline repository, notes ViewModel, detail ViewModel, and draft ViewModel by constructing them with hand-made fakes. The scheduler and dependencies can be replaced without the Hilt runner or an emulator. A warm `test` invocation that forced all three JVM test tasks to run again took 6.42 seconds on this machine.

**Q28.** The instrumented runner installs `HiltTestApplication`. The first test calls `hilt.inject()` and reads the repository backed by the replaced database. The rule must run before the component is used. Omitting the runner selects the normal app class, omitting the rule leaves the component unprepared, and omitting `inject()` leaves the test fields uninitialized.

**Q29.** `TestDatabaseModule` replaces the production database provider. Two Compose tests each require the empty-state text before creating and asserting a distinct visible note. Both tests passed on API 37. Each used its own Room instance and saw the empty state before adding its note. The initial run failed during Espresso startup with `NoSuchMethodException: android.hardware.input.InputManager.getInstance`. Adding Espresso 3.7.0 to the instrumented test dependencies fixed it.

**Q30.** See the [project and diagrams](README.md). The network replacement runs Retrofit against local MockWebServer and verifies that a 404 leaves the successful cache intact. The three app APKs built, the 10 JVM tests passed, and all 8 instrumented tests passed on the API 37 emulator.

The separate comparison branches and per-question commits remain pending. The alternate logger, `@Named` comparison, and deliberate runtime failure variants are described above. The recorded diagnostic errors came from builds run during this lab.
