# Study AI
Android starter project for Study AI.

## Package
`com.studyai.app`

## Build
GitHub Actions runs on every push to `main` and can also be started manually from Actions.
The APK artifact is named `Study-AI-debug-apk`.

## Current scope
This is an initial buildable Android/Compose scaffold. Gemini, Firebase authentication/database, document processing, analytics, and app-blocking are not yet connected. Do not treat these features as implemented until credentials, backend/configuration, permissions, and tests are added.

## Gemini setup
Use Firebase AI Logic with the official Gemini Developer API integration. Add the Android app in Firebase using package name `com.studyai.app`, download `google-services.json`, configure the required Gradle plugins/dependencies, and enable App Check. Never commit private API keys or secrets.
