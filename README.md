# NEURAL

NEURAL is a native Android app built with Kotlin and Jetpack Compose.

## Download the APK

Every successful build on `main` publishes an installable debug APK:

1. Open the repository's **Actions** tab and select **Build Android APK**.
2. Open a successful run and download the **NEURAL-debug-apk** artifact.
3. Extract `app-debug.apk` and install it on an Android device. You may need to allow installs from your browser or file manager.

You can also start a build from **Actions → Build Android APK → Run workflow**. Workflow artifacts are retained for 30 days.

## Build locally

Install JDK 21, Gradle 9.3.1, and Android SDK platform 36. Create a local debug signing key named `debug.keystore` in the repository root, then run:

```sh
gradle assembleDebug
```

The APK is written to `app/build/outputs/apk/debug/app-debug.apk`.

The downloadable CI APK builds without Firebase credentials and opens to a setup notice. Add your Firebase project's `app/google-services.json` to enable Google Sign-In and vault access, then build again.
