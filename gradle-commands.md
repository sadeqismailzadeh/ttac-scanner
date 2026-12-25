Here are the most commonly used `gradlew` (Gradle Wrapper) commands for building and testing this project.

*(Note: On macOS/Linux, prefix commands with `./gradlew`. On Windows Command Prompt/PowerShell, use `gradlew` or `.\gradlew`.)*

---

### 1. Building (APK & App Bundle)
* **`./gradlew assembleDebug`**
  Builds the debug APK (`app/build/outputs/apk/debug/app-debug.apk`).
* **`./gradlew assembleRelease`**
  Builds the release APK (`app/build/outputs/apk/release/`). Signed automatically if `keystore.properties` is present in the project root; otherwise produces an unsigned release APK.
* **`./gradlew bundleRelease`**
  Builds a release Android App Bundle (`.aab`) for Google Play Store.
* **`./gradlew build`**
  Performs a full build of the project, including compiling, creating APKs/bundles, and running unit tests and lint checks.

### 2. Cleaning
* **`./gradlew clean`**
  Deletes the `build` directory and clears previous build outputs.
* **`./gradlew clean assembleDebug`**
  Cleans the project first, then builds the debug APK.

### 3. Installing & Uninstalling (Connected Device / Emulator)
* **`./gradlew installDebug`**
  Builds the debug APK and installs it directly onto a connected device or running emulator.
* **`./gradlew installRelease`**
  Builds and installs the signed release APK onto a connected device or running emulator.
* **`./gradlew uninstallAll`**
  Uninstalls all variants of the app from connected devices.

### 4. Testing & Linting
* **`./gradlew test`**
  Runs local unit tests (`src/test`).
* **`./gradlew lint`**
  Runs Android Lint checks and generates an HTML/XML report.
* **`./gradlew lintDebug`**
  Runs lint checks only for the debug variant.

### 5. Signing & Dependencies
* **`./gradlew signingReport`**
  Prints signing fingerprints (MD5, SHA-1, SHA-256) for your debug and release keystores.
* **`./gradlew app:dependencies`**
  Displays the complete dependency tree for the `:app` module.
