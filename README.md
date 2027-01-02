<p align="center">
  <img src="assets/icon.png" alt="OpenScanner icon" width="96" height="96">
</p>

<h1 align="center">OpenScanner</h1>

<p align="center">
  A free, open source alternative to paid scanner apps, for Android and iOS.<br>
  No account. No ads. Your files stay on your phone.
</p>

<p align="center">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="assets/screenshots/home-dark.png">
    <img src="assets/screenshots/home-light.png" alt="Home with recent documents" width="23%">
  </picture>
  <img src="assets/screenshots/crop.png" alt="Page edges found on a photo" width="23%">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="assets/screenshots/document-dark.png">
    <img src="assets/screenshots/document-light.png" alt="A scanned invoice" width="23%">
  </picture>
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="assets/screenshots/share-dark.png">
    <img src="assets/screenshots/share-light.png" alt="Ways to share a document" width="23%">
  </picture>
</p>

Point your camera at a page and OpenScanner does the rest: it finds the edges, straightens the page and makes it
easy to read. Save it, edit it or share it, all without an internet connection.

## Download

<a href="https://github.com/chayanforyou/OpenScanner/releases/latest"><img src="assets/get-it-on-github.svg" alt="Get it on GitHub" width="200"></a>

On Android, `OpenScanner-<version>.apk` works on every phone. The one ending in `arm64-v8a` is much smaller and fits most phones of today.

> [!IMPORTANT]
> **Have version 1.3 or older on Android?** Version 1.4 will not install over it.
>
> 1. Save the scans you need. Uninstalling deletes them.
> 2. Uninstall the old version.
> 3. Install the new one.
>
> Only needed once. Later updates work normally.

## Features

- **Scan** papers, ID cards and books. The camera finds the page and can take the photo for you
- **Import** photos and PDF files you already have
- **Clean up** pages with 11 filters, such as Magic Pro, No Shadow, B&W and Grayscale
- **Copy text** from a page, in 22 languages, English, Bangla, Hindi, Arabic and Chinese among them
- **Convert to Word** and keep editing on your computer
- **Edit** pages: sign, draw, erase, add or change text, and add a watermark
- **Manage PDFs**: merge, compress, reorder or extract pages, and turn them into images
- **Stay organised** with folders, tags, search and sorting
- **Share** as PDF, Word, images or one long image, or save to your gallery
- **Light and dark** themes that follow your phone

## Privacy

- Scanning, filters and text reading all happen on your phone
- The Android app never asks for internet access, so it cannot send your files anywhere
- No account and no tracking

## Build

First get the code:

```
git clone https://github.com/chayanforyou/OpenScanner.git
cd OpenScanner
```

The first build downloads OpenCV and compiles Tesseract, so it takes a while. Later builds are much faster.

### Android

Runs on Android 7.0 and newer.

1. Install JDK 21 and Android Studio.
2. In the SDK Manager, add NDK 28.2.13676358 and CMake 3.22.1.
3. Connect your phone with USB debugging on.
4. Run:

   ```
   ./gradlew :androidApp:installDebug
   ```

### iOS

Runs on iOS 18.2 and newer. You need a Mac.

1. Install JDK 21, Xcode and the Android SDK.
2. Open `iosApp/iosApp.xcodeproj` in Xcode.
3. Under Signing & Capabilities, choose your own team.
4. Select your iPhone or iPad and press Run.

## Built with

- [Kotlin Multiplatform](https://kotlinlang.org/docs/multiplatform.html) and
  [Compose Multiplatform](https://github.com/JetBrains/compose-multiplatform) for the app
- [OpenCV](https://opencv.org) for finding and cleaning pages
- [Tesseract](https://github.com/tesseract-ocr/tesseract) for reading text

## License

Copyright (C) 2027 Chayan Mistry

OpenScanner is released under the [GPL-3.0 License](LICENSE).
