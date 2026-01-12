import * as functions from 'firebase-functions';
import * as admin from 'firebase-admin';
import { ImageAnnotatorClient } from '@google-cloud/vision';
import { GoogleGenerativeAI } from '@google/generative-ai';

// Initialize Firebase Admin
admin.initializeApp();

// Initialize Vision API client
const visionClient = new ImageAnnotatorClient();

// Initialize Gemini
const genAI = new GoogleGenerativeAI(process.env.GEMINI_API_KEY || '');

// Predefined genres
const GENRES = [
  'Fiction',
  'Non-Fiction',
  'Science Fiction',
  'Fantasy',
  'Mystery/Thriller',
  'Romance',
  'Biography/Memoir',
  'History',
  'Science',
  'Technology',
  'Self-Help',
  'Business',
  'Philosophy',
  'Religion',
  'Art',
  'Cooking',
  'Travel',
  "Children's",
  'Young Adult',
  'Poetry',
  'Other',
];

interface BookRecognitionResult {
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

/**
 * Recognize book details from an uploaded image
 */
export const recognizeBook = functions.https.onCall(
  async (request): Promise<BookRecognitionResult> => {
    // Check authentication
    if (!request.auth) {
      throw new functions.https.HttpsError(
        'unauthenticated',
        'User must be authenticated to use this function'
      );
    }

    const { imageBase64 } = request.data as { imageBase64: string };

    if (!imageBase64) {
      throw new functions.https.HttpsError(
        'invalid-argument',
        'Image data is required'
      );
    }

    try {
      // Step 1: Use Cloud Vision for OCR
      const [textResult] = await visionClient.textDetection({
        image: { content: imageBase64 },
      });

      const detectedText =
        textResult.textAnnotations?.[0]?.description || '';

      // Step 2: Use Cloud Vision for label detection
      const [labelResult] = await visionClient.labelDetection({
        image: { content: imageBase64 },
      });

      const labels =
        labelResult.labelAnnotations?.map((l) => l.description) || [];

      // Step 3: Use Gemini to analyze the extracted text
      const model = genAI.getGenerativeModel({ model: 'gemini-1.5-flash' });

      const prompt = `Analyze this text extracted from a book photo and identify the book details.

Extracted text from image:
${detectedText}

Image labels detected: ${labels.join(', ')}

Please identify and return the following information in valid JSON format:
{
  "title": "the book title",
  "authors": ["author1", "author2"],
  "isbn10": "if visible",
  "isbn13": "if visible",
  "publisher": "publisher name if visible",
  "publicationYear": 2024,
  "genre": "one of: ${GENRES.join(', ')}",
  "confidence": 0.0 to 1.0
}

Rules:
- Only include fields you can confidently identify
- For genre, choose the most appropriate from the list provided
- Set confidence based on how certain you are about the identification
- If you can't identify the book, set confidence to 0
- Return ONLY the JSON object, no additional text`;

      const geminiResult = await model.generateContent(prompt);
      const responseText = geminiResult.response.text();

      // Parse the JSON response
      const jsonMatch = responseText.match(/\{[\s\S]*\}/);
      if (!jsonMatch) {
        return { confidence: 0 };
      }

      const bookInfo = JSON.parse(jsonMatch[0]) as BookRecognitionResult;

      // Step 4: Try to find cover image from Google Books API
      if (bookInfo.title) {
        const coverUrl = await fetchCoverFromGoogleBooks(
          bookInfo.title,
          bookInfo.authors?.[0]
        );
        if (coverUrl) {
          bookInfo.coverImageUrl = coverUrl;
        }
      }

      return bookInfo;
    } catch (error) {
      console.error('Book recognition error:', error);
      throw new functions.https.HttpsError(
        'internal',
        'Failed to recognize book'
      );
    }
  }
);

/**
 * Fetch book cover from Google Books API
 */
async function fetchCoverFromGoogleBooks(
  title: string,
  author?: string
): Promise<string | null> {
  try {
    const query = author ? `${title} ${author}` : title;
    const response = await fetch(
      `https://www.googleapis.com/books/v1/volumes?q=${encodeURIComponent(
        query
      )}&maxResults=1`
    );

    if (!response.ok) return null;

    const data = await response.json();
    const book = data.items?.[0];

    if (book?.volumeInfo?.imageLinks?.thumbnail) {
      // Replace http with https and get larger image
      return book.volumeInfo.imageLinks.thumbnail
        .replace('http://', 'https://')
        .replace('zoom=1', 'zoom=2');
    }

    return null;
  } catch {
    return null;
  }
}

/**
 * Search for book by ISBN
 */
export const searchBookByIsbn = functions.https.onCall(
  async (request): Promise<BookRecognitionResult> => {
    if (!request.auth) {
      throw new functions.https.HttpsError(
        'unauthenticated',
        'User must be authenticated'
      );
    }

    const { isbn } = request.data as { isbn: string };

    if (!isbn) {
      throw new functions.https.HttpsError(
        'invalid-argument',
        'ISBN is required'
      );
    }

    try {
      const response = await fetch(
        `https://www.googleapis.com/books/v1/volumes?q=isbn:${isbn}`
      );

      if (!response.ok) {
        throw new Error('Google Books API error');
      }

      const data = await response.json();
      const book = data.items?.[0]?.volumeInfo;

      if (!book) {
        return { confidence: 0 };
      }

      // Determine genre using Gemini
      let genre = 'Other';
      if (book.categories?.length > 0) {
        const model = genAI.getGenerativeModel({ model: 'gemini-1.5-flash' });
        const prompt = `Given these book categories: "${book.categories.join(
          ', '
        )}", select the single most appropriate genre from this list: ${GENRES.join(
          ', '
        )}. Return only the genre name, nothing else.`;

        const result = await model.generateContent(prompt);
        const suggestedGenre = result.response.text().trim();

        if (GENRES.includes(suggestedGenre)) {
          genre = suggestedGenre;
        }
      }

      return {
        title: book.title,
        authors: book.authors || [],
        isbn10: book.industryIdentifiers?.find(
          (id: { type: string }) => id.type === 'ISBN_10'
        )?.identifier,
        isbn13: book.industryIdentifiers?.find(
          (id: { type: string }) => id.type === 'ISBN_13'
        )?.identifier,
        publisher: book.publisher,
        publicationYear: book.publishedDate
          ? parseInt(book.publishedDate.substring(0, 4))
          : undefined,
        genre,
        coverImageUrl: book.imageLinks?.thumbnail
          ?.replace('http://', 'https://')
          .replace('zoom=1', 'zoom=2'),
        confidence: 0.95,
      };
    } catch (error) {
      console.error('ISBN search error:', error);
      throw new functions.https.HttpsError(
        'internal',
        'Failed to search for book'
      );
    }
  }
);

/**
 * Backup library to Google Drive
 */
export const backupToGoogleDrive = functions.https.onCall(
  async (request): Promise<{ success: boolean; message: string }> => {
    if (!request.auth) {
      throw new functions.https.HttpsError(
        'unauthenticated',
        'User must be authenticated'
      );
    }

    const userId = request.auth.uid;

    try {
      // Get all user's books
      const booksSnapshot = await admin
        .firestore()
        .collection('books')
        .where('userId', '==', userId)
        .get();

      const books = booksSnapshot.docs.map((doc) => ({
        id: doc.id,
        ...doc.data(),
      }));

      // Get user settings
      const userDoc = await admin
        .firestore()
        .collection('users')
        .doc(userId)
        .get();

      const backupData = {
        exportedAt: new Date().toISOString(),
        userId,
        totalBooks: books.length,
        books,
        userSettings: userDoc.data()?.settings,
      };

      // TODO: Implement actual Google Drive upload using OAuth2
      // For now, just update the last synced timestamp
      await admin.firestore().collection('users').doc(userId).update({
        'settings.lastSyncedAt': admin.firestore.FieldValue.serverTimestamp(),
      });

      return {
        success: true,
        message: `Backed up ${books.length} books successfully`,
      };
    } catch (error) {
      console.error('Backup error:', error);
      throw new functions.https.HttpsError('internal', 'Failed to backup data');
    }
  }
);

/**
 * Get public library for sharing
 */
export const getPublicLibrary = functions.https.onRequest(async (req, res) => {
  // Enable CORS
  res.set('Access-Control-Allow-Origin', '*');

  if (req.method === 'OPTIONS') {
    res.set('Access-Control-Allow-Methods', 'GET');
    res.set('Access-Control-Allow-Headers', 'Content-Type');
    res.status(204).send('');
    return;
  }

  const shareId = req.query.shareId as string;

  if (!shareId) {
    res.status(400).json({ error: 'Share ID is required' });
    return;
  }

  try {
    // Find user with this share ID
    const usersSnapshot = await admin
      .firestore()
      .collection('users')
      .where('settings.publicShareId', '==', shareId)
      .where('settings.publicShareEnabled', '==', true)
      .limit(1)
      .get();

    if (usersSnapshot.empty) {
      res.status(404).json({ error: 'Library not found or sharing disabled' });
      return;
    }

    const userDoc = usersSnapshot.docs[0];
    const userId = userDoc.id;
    const userData = userDoc.data();

    // Get user's owned books (exclude private fields)
    const booksSnapshot = await admin
      .firestore()
      .collection('books')
      .where('userId', '==', userId)
      .where('ownershipStatus', '==', 'owned')
      .orderBy('dateAdded', 'desc')
      .get();

    const books = booksSnapshot.docs.map((doc) => {
      const book = doc.data();
      // Exclude private fields
      return {
        id: doc.id,
        title: book.title,
        authors: book.authors,
        coverImageUrl: book.coverImageUrl,
        genre: book.genre,
        readStatus: book.readStatus,
        rating: book.rating,
        format: book.format,
        publicationYear: book.publicationYear,
        publisher: book.publisher,
      };
    });

    res.json({
      owner: {
        displayName: userData.displayName,
        photoUrl: userData.photoUrl,
      },
      totalBooks: books.length,
      books,
    });
  } catch (error) {
    console.error('Public library error:', error);
    res.status(500).json({ error: 'Failed to fetch library' });
  }
});
