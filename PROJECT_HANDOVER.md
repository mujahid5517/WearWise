# WearWise — Project Development Handover

> Snapshot date: 2026-12-20  
> Scope inspected: main checkout on `AI-Personal-Color-Analysis` plus `.github-main-preview` at `96a407c` (detached HEAD). Their working trees contain separate uncommitted changes.  
> Secrets: this document intentionally omits API keys, tokens, and the actual Supabase client key.

## 1. Project overview and objectives

WearWise is an Android fashion and wardrobe assistant. Its intended product areas are:

- Personal color analysis from a user-selected photo.
- Wardrobe management and outfit recommendations/planning.
- Virtual try-on/avatar flow.
- Shopping suggestions and a conversational fashion assistant.
- AI-assisted trip packing.
- A fashion community with photo sharing and engagement.
- Clothing availability/laundry tracking.

The recent development objective is to complete the community/sharing feature using Firebase Authentication and Firestore for community metadata and Supabase Storage for community photos, avoiding Firebase Blaze-dependent community photo storage.

The working tree currently used for the GitHub preview is:

```
C:\Users\user\StudioProjects\WearWise\.github-main-preview
```

It is a separate checkout from the main workspace. Its Gradle application ID is `com.aistudio.wearwise.kxmpzq.githubpreview`, which distinguishes its installed app from the regular WearWise package. The preview currently identifies itself as “WearWise GitHub Preview.”

## 2. Features implemented

### Existing app features visible in this checkout

The source tree includes screens and implementation areas for:

- Firebase account creation/sign-in.
- Onboarding and profile.
- Wardrobe/closet.
- Outfit home/recommendation and feedback.
- Avatar/virtual try-on.
- Planner and weather.
- Shopping wishlist/recommendations and assistant chat.
- Trip list, trip creation, detail, and packing workflow.
- Personal color analysis.
- Floating assistant button and navigation.

Presence in the source tree does not prove every workflow is production-ready or fully tested. The percentages below are the latest figures the user supplied in the conversation, not a fresh code audit:

| Feature | User-reported progress |
|---|---:|
| Personal color analysis | 65% |
| Fashion community and sharing | 45% |
| Conversational fashion assistant | 40% |
| AI travel packing assistant | 90% |
| Laundry and clothing availability | 15% |

### Community work present in the current preview checkout

The preview now has a first usable UI and local integration for the community flow:

- `CommunityModels.kt` defines post and comment data classes.
- `CommunityRepository.kt` supports a live Firestore feed, post creation, per-user likes, comments, and owner post deletion. Post deletion marks the post `DELETING`, deletes likes/comments in batches of 400, deletes the parent, then attempts photo cleanup.
- `SupabaseCommunityPhotoStore.kt` uploads JPEG, PNG, or WebP images up to 8 MiB to the `community-posts` bucket using the signed-in Firebase user's ID token.
- `CommunityViewModel.kt` manages feed, publishing, likes, and comments. The live listener starts when the screen opens, and cancellation is rethrown.
- `CommunityScreen.kt` provides photo selection, caption entry, a feed, likes, comments, and Android share intents. A community entry button is on the home screen.
- `WearWiseNavigation.kt` has a community destination; `AppContainer.kt` constructs the repository and photo store.
- `firestore.rules` includes authenticated community access, create validators, and owner-scoped deletion/rollback permissions; `firestore.indexes.json` defines the feed index and is referenced by `firebase.json`. Rules loaded in the Firestore Emulator using demo project ID `demo-wearwise`; they have not been deployed to the live project.
- `app/build.gradle.kts` injects Supabase settings from ignored `local.properties`.
- `.community-firestore-audit.md` records current Firestore paths, queries, rules assumptions, and a static threat review.

The latest preview debug build succeeded and the preview launched on the connected emulator. Authenticated end-to-end delete verification remains outstanding. Supabase bucket/provider/RLS configuration and live Firestore rules/index deployment still need verification.

## 3. Technologies, frameworks, and libraries

Observed in the preview checkout:

- Kotlin and Android Gradle Plugin; version catalog lists AGP 9.1.1 and Kotlin 2.2.10.
- Jetpack Compose, Material 3, Navigation Compose.
- AndroidX Lifecycle/ViewModel and Kotlin coroutines/Flow.
- Room for local persistence; KSP for Room/code generation.
- Firebase Authentication, Cloud Firestore, Firebase Storage, Firebase Functions, Firebase AI, and Firebase App Check dependencies.
- Supabase Storage REST API called directly with OkHttp; no Supabase Kotlin SDK is used.
- Retrofit, Moshi, and OkHttp for network APIs.
- Gemini API integration.
- Open-Meteo forecast and geocoding APIs.
- Coil Compose for image loading.
- CameraX dependencies, Android location APIs, and Accompanist permissions.
- JUnit, AndroidX test libraries, Robolectric, and coroutine test dependencies are declared.

The Android module targets compile SDK 36.1, minimum SDK 24, target SDK 36. Java source/target compatibility is 11. These values describe the inspected preview snapshot and may differ from the separate main checkout.

## 4. Database structure and API endpoints

### Local database

Room is accessed through `AppDatabase` and DAO/entity classes. The app uses local storage for wardrobe/planning and other feature data, with repositories coordinating local and remote data. The exact Room table inventory and current schema version should be rechecked before migration work; the conversation included earlier edits and reversions to the trip schema.

### Firebase / Firestore

Firebase project ID in the preview `google-services.json`: `wearwise-37b7c`. The audit records the default Firestore Native database in `africa-south1`.

Existing paths recorded by the audit:

- `users/{uid}`: user profile/private data.
- `wardrobe_items/{uid}`: owner-scoped wardrobe data.
- `shopping_items/{uid}`: owner-scoped shopping data.

Community paths proposed by the repository:

```
community_posts/{postId}
  authorUid: string
  authorName: string
  caption: string
  imageUrl: string
  imagePath: string
  visibility: "PUBLIC"
  createdAt: server timestamp

community_posts/{postId}/likes/{uid}
  uid: string
  createdAt: server timestamp

community_posts/{postId}/comments/{commentId}
  authorUid: string
  authorName: string
  text: string
  createdAt: server timestamp
```

The feed query filters `visibility == "PUBLIC"`, orders by `createdAt DESC`, and limits the live feed to 30 posts. Comments are ordered ascending and limited to 50. The post caption limit is 500 characters; comment limit is 300; display name limit is 60.

Current `firestore.rules` retains the existing owner rules and adds authenticated community access plus create validators. Post updates are limited to the owner's `PUBLIC -> DELETING` and rollback transition; likes/comments are listable/deletable by the post owner only while that post is `DELETING`. Feed queries must include `visibility == "PUBLIC"`. `firebase.json` references both `firestore.rules` and `firestore.indexes.json`. The rules loaded in a local emulator with a demo project ID but are not deployed to live Firebase.

### Supabase Storage

The Supabase project URL was supplied by the user in the conversation and configured locally. The document omits the URL and publishable key to avoid copying configuration credentials into handover material. The key is read locally using these property names:

```properties
supabase.url=...
supabase.publishableKey=...
```

The upload code uses the Storage REST routes:

```
POST {SUPABASE_URL}/storage/v1/object/community-posts/{uid}/{uuid}.{jpg|png|webp}
GET  {SUPABASE_URL}/storage/v1/object/public/community-posts/{uid}/{uuid}.{jpg|png|webp}
```

Headers include `apikey: <publishable key>` and `Authorization: Bearer <Firebase ID token>`. The bucket must exist and be configured as public for the generated public URL to work. The code comment requires Supabase to trust the Firebase project as a third-party auth provider and requires restrictive bucket RLS policies. Those Supabase-side settings have not been independently verified in the repository.

### Other external APIs

- Gemini base URL: `https://generativelanguage.googleapis.com/`; the checked-in client calls `v1beta/models/{model}` and `v1beta/interactions`. Current model constants in this preview checkout are `gemini-3.8-flash` and `gemini-nano-banana-2.1`. API key is supplied at runtime by app key handling; do not commit it.
- Open-Meteo forecast: `https://api.open-meteo.com/v1/forecast`.
- Open-Meteo geocoding: `https://geocoding-api.open-meteo.com/v1/search`.

## 5. Important architectural decisions

- The app follows a lightweight container/repository/view-model/Compose structure. `AppContainer` manually constructs repositories and dependencies; this checkout does not use Hilt.
- Community image bytes are intended to live in Supabase Storage; post metadata and engagement records live in Firestore.
- The community uploader uses Firebase Authentication credentials as the Supabase bearer credential. This requires configuring Supabase to accept Firebase JWTs and setting bucket RLS policies; a publishable key alone does not authorize a user-specific upload.
- Community uploads are stored under a UID prefix and random UUID object name, with an 8 MiB cap and MIME allowlist.
- Firestore user profile data is private and should not be copied into public community documents. The audit explicitly keeps profile email/style data owner-only.
- The preview checkout was separated from the main install by a distinct application ID so an old installed app would not be confused with the GitHub preview.
- `local.properties` is ignored by Git in this checkout. Keep local SDK paths and Supabase settings there; do not put keys in tracked source files.

## 6. Files created or modified

### Community work / configuration in the current preview checkout

Created:

- `app/src/main/java/com/example/domain/model/CommunityModels.kt`
- `app/src/main/java/com/example/data/remote/community/CommunityRepository.kt`
- `app/src/main/java/com/example/data/remote/community/SupabaseCommunityPhotoStore.kt`
- `app/src/main/java/com/example/presentation/community/CommunityViewModel.kt`
- `app/src/main/java/com/example/presentation/community/CommunityScreen.kt`
- `firestore.indexes.json`
- `.community-firestore-audit.md`

Modified (currently reported by Git as changed):

- `app/build.gradle.kts`
- `app/google-services.json`
- `app/src/main/java/com/example/di/AppContainer.kt`
- `app/src/main/java/com/example/presentation/home/HomeScreen.kt`
- `app/src/main/java/com/example/presentation/navigation/WearWiseNavigation.kt`
- `firebase.json`
- `firestore.rules`
- `app/src/main/java/com/example/presentation/coloranalysis/ColorAnalysisScreen.kt`
- `app/src/main/java/com/example/presentation/coloranalysis/ColorAnalysisViewModel.kt`
- `app/src/main/res/values/strings.xml`

Also present as untracked in Git status:

- `app/src/main/java/com/example/data/repository/ShoppingRecommendationEngine.kt`

The preview Git status showed a detached checkout at `96a407c`; current changes are not committed. `local.properties` is ignored and did not appear in status. Other generated/local state may not be represented by the list above.

### Community integration files now changed

- `app/src/main/java/com/example/presentation/navigation/WearWiseNavigation.kt`: community route, ViewModel, and screen destination.
- `app/src/main/java/com/example/presentation/home/HomeScreen.kt`: home entry point.
- `app/src/main/java/com/example/di/AppContainer.kt`: repository and photo-store construction.
- `firestore.rules`, `firestore.indexes.json`, and `firebase.json`: local rules and feed index configuration.

## 7. Bugs encountered and solutions recorded in the conversation

- **Gradle toolchain download was not a full JDK.** Foojay returned a toolchain lacking `javac`, `javadoc`, and `jar`. The generated daemon JVM configuration was changed to a JDK download URL/version. Later preview builds succeeded, but the current checked-in properties now point to version 21. If this problem recurs, verify the installed/downloaded toolchain is a full JDK and check Gradle’s daemon JVM selection.
- **Old app launched instead of the GitHub preview.** The main and preview checkouts install as different packages: `com.aistudio.wearwise.kxmpzq` and `com.aistudio.wearwise.kxmpzq.githubpreview`. Android Studio ran the root checkout. The latest APK was explicitly built from `.github-main-preview`, installed on the connected emulator, and verified foreground under the preview package. At that launch, only the emulator was connected; the physical phone was not available.
- **Shopping recommendation source missing from preview.** `ShoppingRecommendationEngine.kt` was added to this checkout to satisfy referenced shopping recommendation logic.
- **Community screen generation attempt failed initially.** The first creation attempt had a tool interpolation error; the screen has since been created and wired into navigation.
- **Preview has no Gradle wrapper.** A direct build succeeded using the cached Gradle 9.3.1 distribution and provisioned JDK 21. The rebuilt debug APK is at `.github-main-preview/app/build/outputs/apk/debug/app-debug.apk`.
- **Community feed had a prior timeout on the phone.** Firestore Logcat once reported a backend timeout and offline mode. The latest launch verified the app package/UI only; authenticated live feed access still needs a fresh check.
- **Previous trip schema and API/model edits were accepted/reverted during earlier work.** Re-check current schema and migration history before changing Room database versions; do not infer the old accepted diff as current state.
- **Personal color analysis completion was estimated inconsistently earlier.** The user’s current tracked estimate is 65%; prior 80% was acknowledged as an unreliable estimate. Use the user’s stated baseline until a systematic audit is requested.

The latest preview APK was rebuilt successfully, installed, and launched on the emulator. The active package was verified as `com.aistudio.wearwise.kxmpzq.githubpreview`.

## 8. Current project status

- The preview checkout remains detached at `96a407c` with uncommitted work. The main checkout is on `AI-Personal-Color-Analysis` and has its own uncommitted app changes.
- The latest GitHub Preview APK was built from the preview checkout and installed/launched on `emulator-5554`; the foreground package was verified as `com.aistudio.wearwise.kxmpzq.githubpreview`. The physical phone was not connected in this pass.
- Community has a Compose feed/composer, home entry, navigation route, repository injection, Supabase uploader, Firestore repository, local rules, and feed index configuration.
- A prior phone session logged a Firestore backend timeout. The current pass verified launch only, not live feed operations.
- The user's earlier feature baseline remains color analysis 65%, community 45%, assistant 40%, travel packing 90%, laundry/availability 15%; community progress has not been re-estimated.
- Build completed successfully. Authenticated end-to-end verification is still outstanding.
- Supabase bucket/JWT/RLS and live Firestore rules/index deployment are unverified.

## 9. Remaining tasks and known issues

### Required before a community beta

1. Diagnose the Firestore timeout on the phone (connectivity, Firebase project configuration, and Logcat details), then retry feed loading.
2. Rules syntax loaded in the Firestore Emulator using `demo-wearwise`; permission scenarios have a static review but have not been exercised as automated rule tests.
3. Confirm the Supabase bucket, Firebase trusted JWT provider, UID-scoped Storage RLS, and public-photo access configuration.
4. Verify upload/feed/like/unlike/comment paths with a signed-in account against real project configuration.
5. Deploy the updated `firestore.rules` to `wearwise-37b7c` and verify post, likes, comments, and Supabase photo deletion with a signed-in test post. If Firestore cleanup fails, the client attempts to restore the post; if Supabase cleanup fails, its photo may remain.
6. Add report/block/moderation controls before broad public launch.
7. Add exact like/comment counts if desired; current UI only reflects whether the local state says a post is liked.
8. Add pagination beyond the first 30 posts and 50 comments if needed.
9. Review photo consent and removal copy/behavior before public release.

### Other product work

- Continue the remaining work against the user’s feature priorities; do not present the historical progress values as audited completion.
- Review personal color analysis end to end (image selection, API-key/error paths, model response, saved result, permissions/privacy).
- Review conversational assistant integration, trip packing and wardrobe availability workflows separately.
- Confirm which checkout/branch is authoritative before merging preview changes back to the main workspace or GitHub. The preview currently has detached HEAD and uncommitted work.

## 10. Exact next steps to continue development

1. Open `C:\Users\user\StudioProjects\WearWise\.github-main-preview` as the active Android Studio project, or configure Android Studio's Run configuration to target that checkout. Keep the main checkout and its uncommitted changes separate.
2. The latest preview `app:assembleDebug` build succeeded using cached Gradle 9.3.1 and JDK 21. Rebuild after future source edits.
3. Verify the Supabase `community-posts` bucket, Firebase trusted JWT provider, UID-scoped Storage RLS, and public photo URL behavior.
4. The updated rules loaded in the Firestore Emulator with demo project ID `demo-wearwise`. Deploy the rules to the selected `wearwise-37b7c` database, then verify the live cleanup flow. The feed's earlier phone timeout still needs a fresh authenticated check.
5. Verify upload, feed, like/unlike persistence, comments, and denied-access cases with a signed-in user.
6. Post/engagement deletion is implemented locally. Continue with reporting/blocking and feed pagination before broad public release.
7. The latest APK is installed and launched on the emulator as `com.aistudio.wearwise.kxmpzq.githubpreview`. For a physical phone, connect it and install the preview APK; Android Studio's Run configuration may still target the root checkout.

### Useful paths

- Preview Gradle module: `C:\Users\user\StudioProjects\WearWise\.github-main-preview\app\build.gradle.kts`
- Preview navigation: `C:\Users\user\StudioProjects\WearWise\.github-main-preview\app\src\main\java\com\example\presentation\navigation\WearWiseNavigation.kt`
- Community repository: `C:\Users\user\StudioProjects\WearWise\.github-main-preview\app\src\main\java\com\example\data\remote\community\CommunityRepository.kt`
- Supabase uploader: `C:\Users\user\StudioProjects\WearWise\.github-main-preview\app\src\main\java\com\example\data\remote\community\SupabaseCommunityPhotoStore.kt`
- Community Firestore audit: `C:\Users\user\StudioProjects\WearWise\.github-main-preview\.community-firestore-audit.md`
- Firestore rules: `C:\Users\user\StudioProjects\WearWise\.github-main-preview\firestore.rules`
- Local untracked/ignored configuration: `C:\Users\user\StudioProjects\WearWise\.github-main-preview\local.properties` (do not commit)
