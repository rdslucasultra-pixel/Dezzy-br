# AGENTS.md

Android YouTube Music client (`com.dezzy.music`), Kotlin + Jetpack Compose + Media3.
GPL-3.0 derivative of InnerTune/OpenTune lineage — keep derivative work GPL-compatible.

## Toolchain (trust build files, not the docs)

- JDK **21**, Gradle wrapper **9.4.1**, AGP **9.1.0**, Kotlin **2.3.20**, Compose **1.11.0-rc01**, `compileSdk 37` / `targetSdk 36` / `minSdk 26`.
- `README.md`, `CONTRIBUTING.md` and `docs/` list older versions (JDK 11, SDK 33, Gradle 7.5). They are stale; `gradle/libs.versions.toml`, `app/build.gradle.kts` and CI win.
- Don't copy snippets from older InnerTune/Metrolist forks; several APIs here are pre-release versions.

## Build & verify

There is **no JDK or Android SDK in this dev container**, so `./gradlew` fails/hangs. Builds happen in GitHub Actions; validate code by reading/reasoning, not by compiling.

Canonical CI commands (`.github/workflows/`):
- `./gradlew assembleUniversalDebug` — PR debug APK (universal ABI).
- `./gradlew assembleArm64Debug` — ARM64 debug APK.

Every app variant is ABI-flavored (`universal`, `arm64`, `armeabi`, `x86`, `x86_64`); use the explicit flavor instead of bare `assembleDebug`.
- Single unit test: `./gradlew :app:testUniversalDebugUnitTest --tests "com.dezzy.music.audio.DezzyDspEngineTest"`
- Standalone JVM module tests: `./gradlew :innertube:test`

Tests live only in `app/src/test` — pure-JVM logic tests, no `androidTest`, no emulator, JUnit only.
`ktlint` runs on all subprojects with `ignoreFailures = true`, and Android lint has `abortOnError = false` — neither will fail a build, so don't treat a green lint as proof.

## Modules

`:app` is the whole UI/service layer. Supporting modules are mostly self-contained HTTP/lyrics/DSP clients wired in `app/build.gradle.kts`:
- `:innertube` — pure **JVM** library (YouTube API client, NewPipeExtractor). Not an Android module; don't add Android APIs here.
- `:kugou`, `:lrclib`, `:lastfm`, `:simpmusic`, `:betterlyrics` — lyrics/metadata providers.
- `:kizzy` (Discord RPC), `:canvas` (Spotify-style canvas video), `:shazamkit` (recognition), `:artistvideo` — Android/Compose libraries.
- `resolver/` (Node/Vercel lossless backend), `supabase/` (SQL migrations + edge functions), `native/dezzy_video_resolver` (Rust JNI) and `website/`, `cast-receiver/` are separate deployables — not part of the Gradle build.

Key app entrypoints: `MainActivity.kt`, `App.kt`, `playback/MusicService.kt`, `playback/PlayerConnection.kt`, `db/MusicDatabase.kt`, DI in `di/`.

## Repo-specific gotchas

- **Strings**: Dezzy-specific copy goes in `res/values/dezzymusic_strings.xml` + per-locale copies. `res/values/strings.xml` is the Crowdin-managed upstream file; don't add features there.
- **Version**: releases bump `versionCode` + `versionName` in `app/build.gradle.kts`; CI regex-parses `versionName` from that file, so don't move it. Don't bump for ordinary PRs unless asked. Debug builds append `.<git-sha>-debug` and use app id suffix `.debug` (installs alongside release).
- **Build-time network**: the root Gradle script shells out to `git rev-parse` and falls back to `api.github.com` when that fails, so offline builds can stall on the GitHub call.
- **Secrets**: `LASTFM_API_KEY`/`LASTFM_SECRET`/`TOGETHER_BEARER_TOKEN` come from `local.properties` or env. Release signing reads `app/keystore/keystore.properties` or `STORE_PASSWORD`/`KEY_ALIAS`/`KEY_PASSWORD`. Never commit keystores or `.properties` files.
- **Room**: schema version is `CURRENT_VERSION` (private const in `db/MusicDatabase.kt`), not in the `@Database` annotation. Schemas export to `app/schemas/`; changing entities without bumping the version (and committing the new schema JSON) breaks migration checks. The DB also uses `fallbackToDestructiveMigration`, so bad migrations silently wipe user data.
- **Native code**: C++ DSP (`app/src/main/cpp/`, `libdezzy_dsp.so`) is built by CMake per ABI. The Rust `libdezzy_video_resolver.so` is a **prebuilt binary committed** in `app/src/main/jniLibs/<abi>/`; editing `native/dezzy_video_resolver/src/lib.rs` has no effect until you rebuild and replace the `.so` for all four ABIs.
- **Docs trap**: `docs/migracion-kmp/` is a plan for a separate, private KMP rewrite in another folder. Its clean-room/licensing rules do not apply to this repo.
- Ignore `temp_home.kt` and `temp_home_diff.txt` at repo root — they are UTF-16 scratch dumps of an old commit, not source.

## Workflow

- Default branch is `dev`; open PRs against `dev`, use Conventional Commits (`feat(player): ...`).
- A code graph is committed at `graphify-out/graph.json` (symbols and call edges). If the `graphify` CLI is installed, prefer `graphify explain <Symbol>` / `graphify query "<question>" --budget 600` over broad grep; it is **not installed in this container**, so fall back to `rg`. Never read `graphify-out/GRAPH_REPORT.md` in full (~70 KB); at most the first ~60 lines.
