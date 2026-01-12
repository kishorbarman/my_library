# Folio - Personal Book Catalog

A cross-platform personal book cataloging system with an Android app and web application. Organize your book collection digitally, add books via photo recognition or manual entry, track reading progress, and sync across devices.

## Features

- **Add Books**: Manual entry or AI-powered photo recognition
- **Organize**: Auto-categorization by genre, custom locations
- **Track**: Reading status, ratings, notes, lending tracker
- **Sync**: Google Drive backup with offline support
- **Statistics**: Reading insights and library analytics
- **Share**: Generate public link to share your collection

## Tech Stack

| Platform | Technology |
|----------|------------|
| **Android** | Kotlin, Jetpack Compose, Hilt, Coil |
| **Web** | Next.js 14, React, TypeScript, Tailwind CSS |
| **Backend** | Firebase (Firestore, Auth, Storage, Functions) |
| **AI** | Google Cloud Vision API, Gemini API |

## Project Structure

```
my_library/
├── android/          # Android app (Kotlin + Jetpack Compose)
├── web/              # Next.js web application
├── functions/        # Firebase Cloud Functions
└── README.md
```

## Setup Instructions

### Prerequisites

- Node.js 18+
- Android Studio (for Android development)
- Firebase project with:
  - Firestore Database
  - Authentication (Google provider)
  - Storage
  - Cloud Functions
- Google Cloud project with:
  - Cloud Vision API enabled
  - Gemini API enabled

### 1. Firebase Setup

1. Create a new Firebase project at [console.firebase.google.com](https://console.firebase.google.com)
2. Enable the following services:
   - **Authentication**: Enable Google Sign-In provider
   - **Firestore Database**: Create in production mode
   - **Storage**: Enable Cloud Storage
3. Download configuration files:
   - **Web**: Get config from Project Settings → General → Your apps → Web app
   - **Android**: Download `google-services.json` from Project Settings → General → Your apps → Android app

### 2. Web App Setup

```bash
cd web

# Install dependencies
npm install

# Copy environment template
cp .env.local.example .env.local

# Edit .env.local with your Firebase config
# NEXT_PUBLIC_FIREBASE_API_KEY=your_api_key
# NEXT_PUBLIC_FIREBASE_AUTH_DOMAIN=your_project.firebaseapp.com
# etc.

# Run development server
npm run dev
```

Visit [http://localhost:3000](http://localhost:3000)

### 3. Android App Setup

1. Open the `android/` folder in Android Studio
2. Copy `google-services.json` to `android/app/`
3. Update `AuthRepository.kt` with your Web Client ID:
   ```kotlin
   const val WEB_CLIENT_ID = "YOUR_WEB_CLIENT_ID.apps.googleusercontent.com"
   ```
4. Sync Gradle and run on device/emulator

### 4. Cloud Functions Setup

```bash
cd functions

# Install dependencies
npm install

# Login to Firebase
firebase login

# Initialize Firebase in the project root
firebase init functions

# Set environment variables
firebase functions:config:set gemini.api_key="YOUR_GEMINI_API_KEY"

# Deploy functions
npm run deploy
```

## Firestore Security Rules

Add these rules to your Firestore:

```javascript
rules_version = '2';
service cloud.firestore {
  match /databases/{database}/documents {
    // Users can only access their own data
    match /users/{userId} {
      allow read, write: if request.auth != null && request.auth.uid == userId;
    }

    // Books are scoped to users
    match /books/{bookId} {
      allow read, write: if request.auth != null &&
        request.auth.uid == resource.data.userId;
      allow create: if request.auth != null &&
        request.auth.uid == request.resource.data.userId;
    }
  }
}
```

## Storage Security Rules

```javascript
rules_version = '2';
service firebase.storage {
  match /b/{bucket}/o {
    match /covers/{userId}/{allPaths=**} {
      allow read: if true;
      allow write: if request.auth != null && request.auth.uid == userId;
    }
  }
}
```

## Firestore Indexes

Create these composite indexes:

1. **Books by user and ownership**:
   - Collection: `books`
   - Fields: `userId` (Asc), `ownershipStatus` (Asc), `dateAdded` (Desc)

2. **Books by user and genre**:
   - Collection: `books`
   - Fields: `userId` (Asc), `genre` (Asc), `dateAdded` (Desc)

## Development

### Web

```bash
cd web
npm run dev     # Development server
npm run build   # Production build
npm run lint    # Run ESLint
```

### Android

Open in Android Studio and use the built-in run configurations.

### Functions

```bash
cd functions
npm run build   # Compile TypeScript
npm run serve   # Local emulator
npm run deploy  # Deploy to Firebase
```

## API Reference

### Cloud Functions

#### `recognizeBook`
Analyzes a book image using Cloud Vision and Gemini AI.

```typescript
// Request
{ imageBase64: string }

// Response
{
  title?: string;
  authors?: string[];
  isbn10?: string;
  isbn13?: string;
  publisher?: string;
  publicationYear?: number;
  genre?: string;
  coverImageUrl?: string;
  confidence: number;
}
```

#### `searchBookByIsbn`
Looks up book details from Google Books API.

```typescript
// Request
{ isbn: string }

// Response
// Same as recognizeBook
```

## License

MIT License - See LICENSE file for details.

## Contributing

1. Fork the repository
2. Create a feature branch
3. Commit your changes
4. Push to the branch
5. Open a Pull Request
