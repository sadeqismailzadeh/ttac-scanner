<p align="center">
  <img src="screenshots/icon-512.png" alt="TTAC Drug Barcode Scanner Icon" width="96" />
</p>

# TTAC Drug Barcode Scanner (اسکنر قیمت دارو - تیتک)

An open-source, unofficial Android app for scanning Iranian pharmaceutical **DataMatrix** barcodes (GS1 UID) and looking up official drug information and consumer prices from **TTAC** (`ttac.ir` & `nfi.ttac.ir`).

> [!NOTE]
> This is the **TTAC-only** open-source edition (`applicationId: com.drugbarcode.scanner.ttac`), allowing side-by-side installation alongside the full app.

---

## Features

- **Real-time GS1 Barcode Scanning**: Uses CameraX + Google ML Kit to scan DataMatrix, QR, and EAN-13 barcodes, extracting the 16–20 digit TTAC UID (AI `21`).
- **Manual UID Entry**: Supports entering the 20-digit UID manually (Persian, Arabic, and Latin digits normalized automatically).
- **Torch Support**: Toggle the camera flashlight when scanning in low light.
- **Drug Info & Consumer Price**:
  - Queries `https://ttac.ir/api/Inquiry/InquiryByUid/<UID>` for Persian/English names, manufacturer, distributor, importer, GTIN, IRC, and expiration date.
  - Automatically queries `https://nfi.ttac.ir/api/detail/<IRC>` for package consumer price (Rial), generic name, generic code, package count, and product image (with fullscreen tap-to-zoom preview).
- **RTL Persian UI & Dark/Light Theme**: Built with Jetpack Compose and Material 3, adapting to system dark/light mode.
- **Bundled TTAC TLS Certificate**: Includes `res/raw/ttac_ca.cer` via `network_security_config.xml` so older Android devices can validate `ttac.ir` HTTPS connections reliably.

## Screenshots

<p align="center">
  <img src="screenshots/scanner-dark.jpg" alt="Scanner Screen (Dark)" width="250" />
  <img src="screenshots/result-dark.jpg" alt="Result Screen (Dark)" width="250" />
  <img src="screenshots/result-light.jpg" alt="Result Screen (Light)" width="250" />
</p>

## Building from Source

### Requirements
- Android SDK (`compileSdk 35`, `minSdk 24`, `targetSdk 35`)
- JDK 17

### Build Commands
```bash
# Debug APK
./gradlew assembleDebug

# Release APK (unsigned unless keystore.properties is provided)
./gradlew assembleRelease
```

See [gradle-commands.md](gradle-commands.md) for more commands.

*(To sign release builds locally, create a gitignored `keystore.properties` in the project root with `storeFile`, `storePassword`, `keyAlias`, and `keyPassword`.)*

## API Documentation

Sample JSON payloads from `ttac.ir` and `nfi.ttac.ir` are documented in [raw/TTAC.md](raw/TTAC.md).

## Disclaimer

This application is **unofficial** and has no affiliation with **TTAC (سامانه تیتک)** or the **Iran Food and Drug Administration (سازمان غذا و دارو)**. All names, trademarks, images, and drug data belong to their respective owners and the TTAC system.

The app forwards user-initiated requests directly to public TTAC web endpoints and does not store, cache, or redistribute any database. Users are responsible for verifying displayed information; the author assumes no responsibility for pricing discrepancies, errors, or service interruptions.

## Contact

- **Author:** Dr. Sadeq Ismailzadeh (دکتر صادق اسماعیل زاده)
- **Email:** [sadeqismailzadeh@gmail.com](mailto:sadeqismailzadeh@gmail.com)

## License

This project is licensed under the **GNU General Public License v3.0 (GPL-3.0)** — see the [LICENSE](LICENSE) file for details.
