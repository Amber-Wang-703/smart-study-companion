# Smart Study Companion

An Android app that helps students plan coursework, remember what to review, and see how they spend their study time. I built it in Kotlin.

## What the app does

- **Plan coursework.** Search an offline sample course catalog, set weekly study goals by course, and break assignments into subtasks.
- **Review on a schedule.** Get deadline reminders and revisit material on days 1, 3, 7, 14, and 30.
- **Track study sessions.** Log Pomodoro sessions and distractions, view study trends, and share a weekly report.
- **Study with classmates.** Join a group through an invite code and view its leaderboard.

## How it was built

- **Kotlin and AndroidX** for the native Android app.
- **Room and WorkManager** for local persistence and scheduled background work.
- **Firebase Authentication and Cloud Firestore** for sign-in and study groups.

## Run locally

1. Open the repository in Android Studio and install Android SDK 34.
2. Register the Android app ID `com.amber.studycompanion` in your own Firebase project and place its `google-services.json` in `app/`.
3. Configure Firebase Authentication and Cloud Firestore for your project before using sign-in or study groups.
4. Sync Gradle and run the app on an emulator or device.

The bundled course catalog uses sample data so you can try offline course search.
