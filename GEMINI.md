# Folio - Project Context

## Project Overview
**Folio** is a cross-platform personal book cataloging system. It allows users to organize their book collections, track reading progress, and add books via manual entry or AI-powered photo recognition.

**Key Features:**
- **Cross-Platform:** Android (Native) and Web (Next.js).
- **AI Integration:** Uses Google Cloud Vision and Gemini API for book recognition from photos.
- **Backend:** Firebase ecosystem (Auth, Firestore, Storage, Cloud Functions).
- **Data Sync:** Syncs across devices using Firebase.

## Tech Stack

### Web Application (`/web`)
- **Framework:** Next.js 16.1.1 (App Router inferred)
- **Language:** TypeScript
- **UI Library:** React 19
- **Styling:** Tailwind CSS v4, `clsx`, `tailwind-merge`, `lucide-react` (icons)
- **State/Data:** Firebase SDK v12

### Android Application (`/android`)
- **Language:** Kotlin
- **UI Toolkit:** Jetpack Compose
- **Architecture:** MVVM (inferred), Hilt (DI), Coil (Image loading)

### Backend Services
- **Serverless:** Firebase Cloud Functions (Node.js 18)
- **Database:**
  - **Primary:** Cloud Firestore (NoSQL)
  - **Experimental/Planned:** Firebase Data Connect (PostgreSQL) - configuration found in `web/dataconnect/`
- **Auth:** Firebase Authentication (Google Sign-In)
- **Storage:** Cloud Storage for Firebase (Book covers)

## Key Commands

### Web (`/web`)
Run these commands from the `web/` directory:

- **Install Dependencies:**
  ```bash
  npm install
  ```
- **Start Development Server:**
  ```bash
  npm run dev
  ```
  (Runs on `http://localhost:3000`)
- **Build for Production:**
  ```bash
  npm run build
  ```
- **Lint Code:**
  ```bash
  npm run lint
  ```

### Cloud Functions (`/functions`)
Run these commands from the `functions/` directory:

- **Build (Compile TypeScript):**
  ```bash
  npm run build
  ```
- **Run Locally (Emulator):**
  ```bash
  npm run serve
  ```
- **Deploy to Firebase:**
  ```bash
  npm run deploy
  ```

### Android (`/android`)
- Open in **Android Studio**.
- Standard Gradle commands apply (e.g., `./gradlew assembleDebug`).

## Directory Structure

```text
my_library/
├── android/          # Native Android application source code
├── web/              # Next.js web application
│   ├── src/          # Source code (app, components, lib)
│   ├── dataconnect/  # Firebase Data Connect (PostgreSQL) configuration
│   └── public/       # Static assets
├── functions/        # Firebase Cloud Functions (TypeScript)
└── README.md         # General project documentation
```

## Configuration & Setup

### Environment Variables
- **Web:** Requires `.env.local` (based on `.env.local.example`).
  - Keys: `NEXT_PUBLIC_FIREBASE_API_KEY`, `NEXT_PUBLIC_FIREBASE_AUTH_DOMAIN`, etc.
- **Functions:** Uses `firebase functions:config:set` for sensitive keys (e.g., `gemini.api_key`).

### Firebase Security
- **Firestore:** Rules defined for `users/{userId}` and `books/{bookId}` collections to ensure user data privacy.
- **Storage:** Rules allow public read for covers but restricted write access.

## Development Conventions
- **Language:** Strict TypeScript for Web/Functions; Kotlin for Android.
- **Formatting:** Prettier/ESLint likely used (implied by `package.json` scripts).
- **Styling:** Utility-first CSS using Tailwind.
