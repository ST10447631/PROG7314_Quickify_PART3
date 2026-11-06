# Quickify

Quickify is a reverse-marketplace app for home services. A customer posts one structured request, nearby providers see it and send a quote, the customer compares and accepts one, and the job runs through a time handshake, a staged address release and an en-route tracker to completion and rating.

Built for **PROG7314 / OPSC7312 — Portfolio of Evidence (Final)**.

Request lifecycle: `REQUESTED → QUOTED → ACCEPTED → CONFIRMED → EN_ROUTE → COMPLETED`, with `CANCELLED` and `EXPIRED` as terminal side-exits.

## Download

Signed APK, Play Store icon and screenshots: [Final POE release](https://github.com/ST10447631/PROG7314_Quickify_PART3/releases/tag/final-poe)

## Demo video

https://youtu.be/wGcaXSF0RbI


## Team

| Name | Student number | Main areas |
| --- | --- | --- |
| Kaveer Lala | ST10442012 | REST API, database, offline sync, reliability tiers, double-blind ratings |
| Imraan Moolla | ST10447631 | Structured quoting, BIotmetric Authentication/ Google Sign in, provider verification, blob storage, photo upload, APK Release |
| Takalani Nemuhuyuni | ST10440111 | Push notifications, job lifecycle, localisation |

## Architecture

- **Android:** Kotlin, MVVM, Hilt for dependency injection, Retrofit + kotlinx.serialization for the API client, Room for offline storage, WorkManager for background sync, MapLibre (OpenStreetMap tiles) for the location screens.
- **API:** ASP.NET Core (.NET 10), EF Core 10, hosted on Azure App Service.
- **Database:** Azure SQL (serverless tier).
- **Blob storage:** Azure Blob Storage for provider verification documents and customer request photos. The container is private; files are served only through short-lived signed URLs.
- **Auth:** Firebase (Google SSO) with biometric unlock. The app sends `Authorization: Bearer <Firebase ID token>` with every request; a 401 signs the user out and forces a fresh sign-in.
- **Push:** Firebase Cloud Messaging, sent server-side through the Firebase Admin SDK.
- **Geocoding:** server-side (Nominatim). The app only ever sends address strings, never coordinates.

The Android app never talks to a third-party service directly — everything goes through our own API, as the brief requires.

## User-defined features

| ID | Feature | What it enforces |
| --- | --- | --- |
| UD1 | Structured intake | Category-specific questions drive the request form instead of one free-text box, so providers get relevant detail up front. |
| UD2 | Structured quoting | Typed price and arrival window rather than a phone negotiation. Capped at five quotes per request, enforced under a serializable transaction. |
| UD3 | Lifecycle management | A state machine enforced server-side; the app cannot skip or reverse a stage. |
| UD4 | Reliability tiers | Bronze / Silver / Gold earned from completed jobs, completion rate, median quote response time and rating mean. Recalculated whenever a job completes or is cancelled. |
| UD5 | Provider verification | Providers upload ID, qualification or business registration to blob storage. An admin approves or rejects. An unverified provider cannot quote on a category they are not verified for. |
| UD6 | Double-blind ratings | Both parties rate a completed job; neither sees the other until both have rated or fourteen days pass. Only released ratings count toward a provider average. |

Also implemented from the Part 1 design: proximity broadcasting (providers see jobs within their travel radius) and staged location disclosure (suburb plus a coordinate rounded to two decimals before confirmation; exact address, access notes and phone number only at `CONFIRMED`).

## POE feature requirements

| Requirement | Implementation |
| --- | --- |
| Single sign-on | Firebase Google SSO |
| Biometric authentication | AndroidX Biometric, opt-in per device, verified before enabling |
| Settings | Profile, language, notification preferences, biometric toggle and default address — reachable by both customers and providers |
| Offline mode with sync | Room outbox + WorkManager drain. A request submitted offline is queued locally with a device-generated UUID as its idempotency key, then drained in order on reconnect. |
| Real-time notifications | FCM data-only payloads, handled in-app and deep-linked to the relevant screen |
| Multi-language | English, Afrikaans and isiZulu, switchable in Settings |
| Blob storage | Verification documents and request photos |
| Play Store readiness | Signed release APK attached to the final-poe GitHub Release (also in release/), built from a keystore held outside the repository |

## Project structure

```
android/app/src/main/java/com/quickify/app
  auth/          Firebase sign-in, biometrics
  data/          repositories
  data/local/    Room, the offline outbox
  data/sync/     WorkManager drain
  di/            Hilt modules
  network/       Retrofit interfaces and DTOs
  push/          FCM handling
  ui/<feature>/  one folder per screen

api/Quickify.Api
  Controllers/   thin, HTTP only
  Services/      every business rule
  Models/        EF Core entities
  Dtos/          what crosses the wire
  Data/          DbContext and seeding
  Migrations/    EF Core migrations
```

Controllers do no decision-making. Services return a `ServiceResult<T>` carrying an error type, and `ApiControllerBase` maps those types to HTTP status codes in one place, so the same condition always produces the same status across every endpoint. Entities never leave the API; the app only ever sees DTOs.

## API overview

All endpoints sit behind Firebase auth unless noted.

```
POST    /api/v1/auth/session
GET     /api/v1/users/me
PUT     /api/v1/users/me
PUT     /api/v1/users/me/role            (write-once)
PUT     /api/v1/users/me/address

GET     /api/v1/categories
GET     /api/v1/categories/{id}

POST    /api/v1/requests
GET     /api/v1/requests/mine
GET     /api/v1/requests/{id}
POST    /api/v1/requests/{id}/photos

GET     /api/v1/requests/{id}/quotes
POST    /api/v1/requests/{id}/quotes
DELETE  /api/v1/quotes/{id}
POST    /api/v1/requests/{id}/accept

POST    /api/v1/requests/{id}/confirm-time
POST    /api/v1/requests/{id}/en-route
POST    /api/v1/requests/{id}/complete
POST    /api/v1/requests/{id}/cancel

GET     /api/v1/requests/{id}/rating
POST    /api/v1/requests/{id}/rating

GET     /api/v1/provider/profile
PUT     /api/v1/provider/profile
PUT     /api/v1/provider/availability
GET     /api/v1/provider/feed
GET     /api/v1/provider/jobs
POST    /api/v1/provider/documents
GET     /api/v1/provider/documents

GET     /api/v1/admin/documents/pending   (admin only)
POST    /api/v1/admin/documents/{id}/approve
POST    /api/v1/admin/documents/{id}/reject
```

Nine service categories; four regulated — plumbing (IOPSA), electrical (ECB), alarm and security (PSIRA), gas (SAQCC Gas) — and five unregulated: locksmith, vehicle and roadside, aircon and refrigeration, handyman, painting.

## Security

- **Authentication:** Firebase issues the token, the API validates it on every endpoint.
- **Authorisation:** enforced server-side. A provider calling an admin endpoint receives a 403. The admin flag is read from the database on every call rather than from the token, so revoking it takes effect immediately.
- **Staged location disclosure:** before confirmation, providers see only a suburb and a coordinate rounded to two decimals (roughly one kilometre).
- **Secrets:** no connection strings or keys in the repository. `google-services.json` is injected from a GitHub secret at build time; the API uses user-secrets locally and App Service configuration in production; the release keystore is held outside the repository.

## CI

Two GitHub Actions workflows run on every push:

- `api-ci.yml` — restore, build in Release, run the test suite.
- `android-ci.yml` — inject `google-services.json` from a repository secret, run unit tests, build the debug APK.

## Running it

**API:** open `api/Quickify.Api` in Visual Studio, or `dotnet run` from that folder. Needs `ConnectionStrings:Default` pointing at Azure SQL (or a local SQL Server) and EF migrations applied. Push notifications additionally need `firebase-service-account.json` in the project folder.

**Android:** open the `android/` folder in Android Studio — not the repository root. Needs `google-services.json` from the Firebase project and `default_web_client_id` set in `strings.xml`. Target a physical device; the demo video and testing were done on one.

Toolchain: AGP 8.3.2, Kotlin 1.9.23, KSP 1.9.23-1.0.20, compileSdk/targetSdk 34, minSdk 26, JVM 17. These are pinned deliberately; bumping them mid-project destabilises the build.

## Release notes — Part 2 prototype to final POE

Everything below was added or changed after the Part 2 submission.

### New features

- **Offline mode with sync.** Requests submitted without a connection are written to a local Room database and drained in order by a WorkManager worker on reconnect. Each queued row carries a device-generated UUID as an idempotency key so a retry cannot create a duplicate job. Failures are classified: 4xx responses other than 401, 408 and 429 are permanent and stop retrying.
- **Push notifications.** FCM device tokens are stored against the user and cleared on sign-out. The API sends data-only payloads so the app handles them itself and deep-links to the right screen.
- **Biometric authentication.** Opt-in per device, verified with a successful prompt before it is enabled.
- **Multi-language support.** English, Afrikaans and isiZulu, switchable in Settings and applied without restarting.
- **UD4 — Reliability tiers.** Provider tier is now derived from completed jobs, completion rate, median quote response time and rating mean, instead of being fixed at Bronze.
- **UD5 — Provider verification.** Document upload to blob storage, admin review endpoints, and a gate that stops unverified providers quoting on categories they are not verified for.
- **UD6 — Double-blind ratings.** Both parties rate a completed job; ratings are released when both have rated or after fourteen days.
- **Request photos.** Customers attach up to three photos, shrunk on the device and stored in blob storage; providers see them on the Send Quote screen.
- **Provider settings.** Providers can now reach the settings screen, which previously only customers could open.

### Fixes and changes

- Job ratings are posted to the API instead of being held locally.
- The customer home screen shows the live job.
- Completed jobs stay in the provider's job list as history instead of disappearing when marked en route.
- Back controls added to screens that previously had no way out.
- `CancelledBy` is recorded, so a provider abandoning a job counts against their reliability while a customer changing their mind does not.
- The manual `CompletedJobCount` increment was removed; the reliability service derives it from the data.
- The settings loading overlay is now hidden when a save finishes, not only when it starts.
- Empty states added to the category and home screens.
- Fixed a booking time that was displayed before one was confirmed.
- The emergency badge wording now matches what the API actually does.
- Messaging and suggest-time buttons removed — they were not implemented.
- Visual Studio workspace cache removed from version control.
- Get-verified banner.A provider who is not verified yet, or whose regulated trade is still pending, now sees what they must upload on the home screen instead of an empty job list, with a button to the Verification screen.

### Known limitations

- The tracking screen shows the job's destination as a fixed pin. The API has no endpoint for a provider's live position, so this is not live GPS tracking.
- Verification review is done through Swagger with an admin account rather than a dedicated admin screen; an admin portal was out of scope.
- A debug-only "16 KB page size" dialog appears on launch because `libmaplibre.so` is not 16 KB-aligned. It is a build warning, not a crash, and does not affect release behaviour.
