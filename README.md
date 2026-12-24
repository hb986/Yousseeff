# إشارة — Eshara AI

Android starter app for an Arabic-first Egyptian Sign Language communication project.

Included:
- Arabic black-and-white Jetpack Compose interface.
- Front camera preview using CameraX.
- Arabic text entry and Android TextToSpeech playback.
- GitHub Actions workflow to build a debug APK.

Important limitation:
This starter does not yet recognize Egyptian Sign Language. Real recognition requires a legally usable, representative, annotated dataset, a trained model, secure inference integration, and validation with Deaf signers and language specialists. A camera preview alone is not translation.

Build:
GitHub Actions runs gradle assembleDebug and uploads app-debug.apk as the Eshara-AI-debug-apk artifact.
