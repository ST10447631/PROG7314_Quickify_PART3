# Quickify

Quickify is a reverse-marketplace app for home services. A customer posts one request, nearby verified providers see it and send a quote, the customer accepts one, and the job runs through a time handshake, address release, and an en-route tracker to completion.

Built for PROG7314 Part 2 (App Prototype Development).

Request lifecyclee: `REQUESTED to→ QUOTED to→ ACCEPTED to→ CONFIRMED to→ EN_ROUTE to→ COMPLETED to→ Create New `

## Team
| Imraan Moolla 
| Kaveer Lala 
| Takalani Nemuhuyuni 

## Architecture

- **Androidd:** Kotlin, MVVM, Hilt for DI, Retrofit + kottlinx.serialization for the API client, MapLibre (OpenStreetMap tiles) for the location screens.
- **API:** ASP.NET Core Version .NET 10, EF Core, hosted on Azure App Service .
- **Database:** Azure SQL.
- **Auth:** Firebase (Google SSO). The app sends `Authorization: Bearer <Firebase ID token>` with each abnd every request; a 401 signs the user out and forces a fresh sign-in.
- **Geocoding:**  is done ohn server-side (Nominatim). The app only ever sends address strings, never coordinates.

The Android app never talks to any third-party service directly — everything goes through our own API, which the assignment brief requires.

## User-defined features

1. **Structured request intake** — category-specific questions drive the request form instead of one free-text box, so providers get relevant detail up front.
2. **Structured quoting** — providers respond with a typed price and message rather than a phone-call negotiation; a customer can compare and accept one quote.
3. **Live status tracking** — the customer sees the request move through its lifecycle in real time, including an en-route map view once a provider is on the way.

## What changed from the Part 1 design

| Planned | Built |
| --- | --- |
| Email + password sign-in | Google SSO only |
| Address screen with a draggable map pin | Typed address, geocoded server-side |
| Nav tabs: Home / Requests / Services / Account | Customer: Home / Requests / Account. Provider: Home / Sign out |
| Azure SQL + Cosmos DB | Azure SQL only |
| Room offline cache, push notifications, biometrics | Not built — outside Part 2 scope |

MapLibre was built as planned: a privacy-circle map on the "confirm location" screen and a live-feeling en-route tracker on the customer side.

## API overview

Base contract, all endpoints behind Firebase auth unless noted:

```
POST   /auth/session
PUT    /users/me/role          (write-once)
GET/PUT /users/me
PUT    /users/me/address
GET    /categories
POST   /requests
GET    /requests/{id}
GET    /requests/mine
GET/POST /requests/{id}/quotes
POST   /requests/{id}/accept
POST   /requests/{id}/confirm-time
POST   /requests/{id}/en-route
POST   /requests/{id}/complete
POST   /requests/{id}/cancel
GET/PUT /provider/profile
GET    /provider/feed
GET    /provider/jobs
GET /categories/{id} 
PUT /provider/availability
DELETE /quotes/{id} 
```

Thera are nine service categories, four of them are regulated (plumbing, electrical, security, gas) and fivea rae not (locksmith, vehicle, aircon, handyman, painting).

## Running it

**API:** open `api/Quickify.Api` in Visual Studio or `dotnet run` from that folder. Needs a `ConnectionStrings:Default` pointing at an Azure SQL (or local SQL Server) instance and EF migrations applied.

**Android:** open `android/` in Android Studio. Needs a `google-services.json` from the Firebase project and `default_web_client_id` set in `strings.xml`. Target a physical device — the video and testing were done on one.

Toolchain: AGP 8.3.2, Kotlin 1.9.23, KSP 1.9.23-1.0.20, compileSdk/targetSdk 34, minSdk 26. Don't bump these mid-project; as it may cause the stability of the program to break.

## CI

Two GitHub Actions workflows, `android-ci.yml` and `api-ci.yml`, run on push: build plus unit tests for each half of the repo.

## Known issues

- A debug-only "16 KB page size" dialog appears on launch from `libmaplibre.so` not being 16 KB-aligned. It's a build warning, not a crash, and doesn't affect release behaviour.
- Regulated categories are expected to require manual verification before a provider can quote; not exercised in the demo, which uses a non-regulated test provider.

## Demo video

[NOT YET CREATED]


