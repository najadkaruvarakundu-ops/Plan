# TripMate — GitHub Actions Android Debug APK Build Guide

Follow these 10 steps to build an installable **TripMate Debug APK** directly on GitHub without needing Android Studio installed locally.

---

### Step 1: Download the Project ZIP from Google AI Studio
Export and download the complete **TripMate** project archive (ZIP) from Google AI Studio and unzip it on your computer.

### Step 2: Create a New GitHub Repository
Sign in to [GitHub](https://github.com), click **New repository**, name it (for example `TripMate`), choose Private or Public, and create it without adding conflicting README or license files.

### Step 3: Upload All Project Files (Including `.github/`)
Push or upload the entire unzipped project directory to your repository. Make sure hidden files and directories are included:
- `.github/workflows/android-apk.yml`
- `.env.example` and `secrets.defaults.properties.example`
- `.gitignore`
- `gradlew`, `gradle/wrapper/gradle-wrapper.properties`, `gradle/wrapper/gradle-wrapper.jar`
- `app/` (including `app/google-services.json` only if you intentionally want Firebase linked in your private repo — otherwise manage it securely)

> **Security Tip:** Never commit `.env`, `secrets.properties`, `*.jks`, or production release keystores. They are already listed in `.gitignore`.

### Step 4: Configure GitHub Actions Secrets for Firebase Google Sign-In (Recommended)
In your GitHub repository, open **Settings → Secrets and variables → Actions → New repository secret**:

- **`GOOGLE_SERVICES_JSON_BASE64`** (recommended if you do not commit `app/google-services.json`):
  Encode your Firebase `app/google-services.json` file to a single-line base64 string:
  ```bash
  base64 -w 0 app/google-services.json
  ```
  (On macOS: `base64 -i app/google-services.json | tr -d '\n'`) and paste the result as the `GOOGLE_SERVICES_JSON_BASE64` secret. Alternatively, paste the raw JSON into `GOOGLE_SERVICES_JSON`.
- Optional future API secrets (not needed in Manual Mode): `MAPS_API_KEY`, `ROUTES_PROXY_BASE_URL`.

If you skip `GOOGLE_SERVICES_JSON_BASE64`, the workflow still compiles and uploads a working debug APK where **Local Guest Mode & Manual Mode** run cleanly, and Google Sign-In displays a helpful configuration notice instead of crashing.

### Step 5: Commit and Push to the `main` Branch
Ensure your default branch is named `main` and commit all files:
```bash
git init
git branch -M main
git add .
git commit -m "Initial TripMate Android app"
git remote add origin https://github.com/<your-username>/<your-repo>.git
git push -u origin main
```

### Step 6: Open the GitHub Actions Tab
Navigate to your repository on GitHub and click the **Actions** tab at the top. You will see the **Build Android Debug APK** workflow running automatically (you can also trigger it anytime via **Run workflow**).

### Step 7: Wait for the Workflow to Complete
The workflow uses:
- `actions/checkout@v6`
- `actions/setup-java@v5` (JDK 17 Temurin)
- `gradle/actions/setup-gradle@v6`
- `./gradlew --no-daemon clean assembleDebug`
- `actions/upload-artifact@v7`

Wait until all steps show a green checkmark.

### Step 8: Download the `TripMate-debug-APK` Artifact
Click the completed workflow run, scroll down to the **Artifacts** section, and click **`TripMate-debug-APK`** to download the ZIP containing `app-debug.apk`.

### Step 9: Transfer and Install on Your Android Phone
1. Unzip the downloaded artifact to extract `app-debug.apk`.
2. Transfer `app-debug.apk` to your Android device (USB, Drive, or direct browser download).
3. Tap `app-debug.apk` on your phone. If prompted, allow **Install unknown apps** for your file manager or browser, then tap **Install**.

### Step 10: Debug Build vs. Production Release Signing
- The APK produced by this workflow is a **debug build** signed with an ephemeral CI debug certificate. It is intended for testing and personal evaluation.
- For **Google Play Store** distribution, generate a secure private upload keystore offline, build a signed Android App Bundle (`./gradlew bundleRelease`), configure Play App Signing, and register your release SHA-1/SHA-256 fingerprints in both Firebase Console and Google Cloud API key restrictions.
