# Maratonador

Maratonador is a native Android app for tracking movies and TV shows. It connects to your [Trakt](https://trakt.tv) account and uses [TMDB](https://www.themoviedb.org) for artwork. You can discover trending titles, manage your watchlist, keep track of the episodes you still have to watch, and browse your watch history.

> **Built with AI.** This app was created entirely with the help of artificial intelligence tools (AI coding assistants), from the architecture and code to the UI layouts and this documentation.

## Screenshots

<p align="center">
  <img src="docs/screenshots/trending_shows.png" width="22%" alt="Trending" />
  <img src="docs/screenshots/watchlist.png" width="22%" alt="Watchlist" />
  <img src="docs/screenshots/history.png" width="22%" alt="History" />
  <img src="docs/screenshots/lists.png" width="22%" alt="Lists" />
</p>
<p align="center">
  <img src="docs/screenshots/to_watch.png" width="22%" alt="To watch" />
  <img src="docs/screenshots/upcoming.png" width="22%" alt="Upcoming" />
  <img src="docs/screenshots/movie_details.png" width="22%" alt="Movie details" />
  <img src="docs/screenshots/show_details.png" width="22%" alt="Show details" />
  <img src="docs/screenshots/episodes.png" width="22%" alt="Episodes" />
  <img src="docs/screenshots/stats.png" width="22%" alt="Stats" />
</p>

_Top: Trending, Watchlist, History, Lists. Bottom: To watch, Upcoming, Movie details, Show details, Episodes, Stats._

## How it works

1. **Sign in with Trakt** - the app uses Trakt's device-code flow: it shows a code, you enter it at the Trakt activation page on any browser, and the app stores the session locally.
2. **Two sections: Movies and TV Shows** - each one has its own set of tabs.
3. **Discover** - the *Trending* tab lists what is popular on Trakt, and the *Search* tab searches all movies or TV shows.
4. **Organize** - add or remove titles from your *Watchlist*, mark them as watched, hide the ones you don't care about, and create or edit custom *Lists*.
5. **Keep up with your shows** - the *To watch* tab shows the next episode of every show you follow, with progress (watched / left) and the total episodes and time left to watch everything. A horizontal *Upcoming* row on top shows the next releases from your shows and the most anticipated new ones (*See more* opens the full list). From there you can mark an episode as watched, hide a show from progress, or *drop* it and resume it later.
6. **Dive into details** - movie and show screens show the overview, rating, runtime, certification, stats, a YouTube trailer, an image gallery (full-screen viewer) and movie collections. Shows also have a season and episode browser, with the option to mark a whole season as watched.
7. **History and timeline** - the *History* tab groups what you watched by date, and each title shows when it was released and when you watched it.

### Features at a glance

- Trakt authentication (device code)
- Trending movies and TV shows
- Search for movies and TV shows
- Watchlist with sorting (release date, rating, title, date added) and in-list search
- Watched history grouped by day
- Custom Trakt lists (create, view, add/remove titles)
- "To watch" next-episode tracker with hide / drop / resume, remaining episodes and total time
- Upcoming releases (your shows plus anticipated new ones) with air time and network
- Season and episode browser
- Movie collections, trailers and image gallery
- Locally hidden titles
- Stats tab (ℹ️) with total time watched, plays, ratings and community numbers

## Main technologies

| Area | Technology |
|---|---|
| Language | [Kotlin](https://kotlinlang.org) |
| Platform | Android (minSdk 31, targetSdk 37), Android Gradle Plugin 9.x |
| UI | Android Views (XML layouts), Material Components, ConstraintLayout, RecyclerView, ViewPager2 |
| Architecture | Activities and Fragments, repositories, local stores (single-module app) |
| Networking | [Retrofit](https://square.github.io/retrofit/), [OkHttp](https://square.github.io/okhttp/) (with logging interceptor), Gson converter |
| Async | Kotlin Coroutines |
| Image loading | [Coil](https://coil-kt.github.io/coil/) |
| Video | [android-youtube-player](https://github.com/PierfrancescoSoffritti/android-youtube-player) for trailers |
| Data sources | [Trakt API](https://trakt.docs.apiary.io) (account, lists, history, trending) and [TMDB API](https://developer.themoviedb.org) (images and extra metadata) |
| Build | Gradle (Kotlin DSL) with version catalog (`gradle/libs.versions.toml`) |
| Testing | JUnit, Espresso |
| Development | Built with AI coding assistants |

## Project structure

```
app/src/main/java/com/example/maratonador/
├── data/
│   ├── auth/       # Trakt device-code authentication and session storage
│   ├── hidden/     # Locally hidden / dropped titles
│   ├── model/      # API and domain models
│   ├── remote/     # Retrofit services and clients (Trakt, TMDB)
│   ├── timeline/   # Release and watch timeline
│   └── watched/    # Watched state cache
├── ui/             # Fragments and adapters (trending, watchlist, to watch, history, lists, search...)
└── *.kt            # Activities (login, movie / show / episode details, collections...)
```

## Getting started

### Requirements

- Android Studio (latest stable) with Android SDK 37
- JDK 11 or newer
- A Trakt application (Client ID and Client Secret): https://trakt.tv/oauth/applications
- A TMDB API Read Access Token: https://www.themoviedb.org/settings/api

### Configuration

Add your credentials to `local.properties` in the project root (this file is not committed), or export them as environment variables:

```properties
TMDB_BEARER_TOKEN=your_tmdb_read_access_token
TRAKT_CLIENT_ID=your_trakt_client_id
TRAKT_CLIENT_SECRET=your_trakt_client_secret
```

### Build and run

```bash
./gradlew assembleDebug
./gradlew installDebug
```

Or open the project in Android Studio and press **Run**.

## About the AI development

Maratonador was designed and written with AI assistance. The AI helped with:

- Project setup and dependency selection
- Integration with the Trakt and TMDB APIs
- UI layouts and navigation
- Feature implementation and bug fixing
- This documentation

All code should be reviewed before being used in production.

## Disclaimer

This product uses the TMDB API but is not endorsed or certified by TMDB. Maratonador is not affiliated with Trakt.
