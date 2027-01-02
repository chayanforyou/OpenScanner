#!/bin/sh
# Builds Tesseract and Leptonica as static libraries into third_party/tesseract/<target>.
# Usage: build-tesseract.sh <target>...   Targets that are already built are skipped.
# Targets: arm64-v8a armeabi-v7a x86_64 (need ANDROID_NDK), iphoneos iphonesimulator (need Xcode), host (for tests on this machine)
set -eu

TESSERACT=5.5.6
TESSERACT_SHA256=0344a7f4dee60cb59aa3898537db71e704657e7ed5d1ab3d4abf21f15c8a6cdd
LEPTONICA=1.87.0
LEPTONICA_SHA256=c73363397f96eb1295602bf44d708a994ad42046c791bf03ea0505d829bdb6a7
STAMP="tesseract $TESSERACT leptonica $LEPTONICA"

root=$(cd "$(dirname "$0")/.." && pwd)
home="$root/third_party/tesseract"

# Android Studio and Xcode start Gradle without the PATH of a terminal.
cmake=${CMAKE:-}
for found in "$(command -v cmake || true)" /opt/homebrew/bin/cmake /usr/local/bin/cmake; do
    if [ -z "$cmake" ] && [ -x "$found" ]; then cmake=$found; fi
done
if [ -z "$cmake" ]; then echo "CMake is needed to build Tesseract. Install it or set CMAKE to its path." >&2; exit 1; fi
# Set by Xcode for the app it is building, and followed by compilers meant for something else.
unset SDKROOT MACOSX_DEPLOYMENT_TARGET IPHONEOS_DEPLOYMENT_TARGET LIBRARY_PATH CPATH

missing=
for target in "$@"; do
    if [ "$(cat "$home/$target/VERSION" 2>/dev/null || true)" != "$STAMP" ]; then missing="$missing $target"; fi
done
if [ -z "$missing" ]; then exit 0; fi

work=$(mktemp -d)
finish() {
    status=$?
    if [ $status != 0 ] && [ -f "$work/log" ]; then grep -A 12 -E "CMake Error|error:" "$work/log" | head -60 >&3 || tail -40 "$work/log" >&3; echo "Tesseract build for $target failed" >&3; fi
    rm -rf "$work"
    exit $status
}
# The build's own output goes to the log, so a failure needs the original stderr.
exec 3>&2
trap finish EXIT

fetch() { # name url sha256
    curl -fsSL --retry 3 -o "$work/$1.tar.gz" "$2"
    echo "$3  $work/$1.tar.gz" | shasum -a 256 -c - >/dev/null || { echo "$1 checksum mismatch, nothing installed" >&2; exit 1; }
    mkdir "$work/$1"
    tar xzf "$work/$1.tar.gz" -C "$work/$1" --strip-components 1
}
echo "Downloading Tesseract $TESSERACT and Leptonica $LEPTONICA"
fetch leptonica "https://github.com/DanBloomberg/leptonica/releases/download/$LEPTONICA/leptonica-$LEPTONICA.tar.gz" $LEPTONICA_SHA256
fetch tesseract "https://github.com/tesseract-ocr/tesseract/archive/refs/tags/$TESSERACT.tar.gz" $TESSERACT_SHA256

# Tesseract asks for this package on Android but does not use it: the system tells it about the processor.
mkdir -p "$work/cpu/lib/cmake/CpuFeaturesNdkCompat" "$work/cpu/include/ndk_compat"
echo 'add_library(CpuFeatures::ndk_compat INTERFACE IMPORTED)' > "$work/cpu/lib/cmake/CpuFeaturesNdkCompat/CpuFeaturesNdkCompatConfig.cmake"

configure() { # name target options...
    name=$1 target=$2
    shift 2
    case $target in
        host) ;;
        iphone*) set -- "$@" -DCMAKE_SYSTEM_NAME=iOS -DCMAKE_OSX_SYSROOT="$target" -DCMAKE_SYSTEM_PROCESSOR=arm64 -DCMAKE_OSX_ARCHITECTURES=arm64 -DCMAKE_OSX_DEPLOYMENT_TARGET=15.0 \
            -DCMAKE_TRY_COMPILE_TARGET_TYPE=STATIC_LIBRARY -DCMAKE_MACOSX_BUNDLE=OFF ;;
        *) set -- "$@" -DCMAKE_TOOLCHAIN_FILE="$ANDROID_NDK/build/cmake/android.toolchain.cmake" -DANDROID_ABI="$target" -DANDROID_PLATFORM=android-24 \
            -DANDROID_STL=c++_shared
            # Keeps the folder names of this machine out of the library.
            same="-ffile-prefix-map=$work=. -ffile-prefix-map=$ANDROID_NDK=ndk"
            set -- "$@" -DCMAKE_C_FLAGS="$same" -DCMAKE_CXX_FLAGS="$same" ;;
    esac
    "$cmake" -S "$work/$name" -B "$work/build/$target/$name" -DCMAKE_BUILD_TYPE=Release -DBUILD_SHARED_LIBS=OFF -DCMAKE_POLICY_VERSION_MINIMUM=3.5 \
        -DCMAKE_FIND_ROOT_PATH_MODE_PACKAGE=BOTH -DCMAKE_DISABLE_FIND_PACKAGE_PkgConfig=ON "$@"
}

build() { # target
    out="$work/out/$1"
    configure leptonica "$1" -DCMAKE_INSTALL_PREFIX="$out" -DSW_BUILD=OFF -DENABLE_ZLIB=OFF -DENABLE_PNG=OFF -DENABLE_GIF=OFF -DENABLE_JPEG=OFF \
        -DENABLE_TIFF=OFF -DENABLE_WEBP=OFF -DENABLE_OPENJPEG=OFF
    "$cmake" --build "$work/build/$1/leptonica" --target install --parallel "$jobs"
    configure tesseract "$1" -DLeptonica_DIR="$out/lib/cmake/leptonica" -DCpuFeaturesNdkCompat_DIR="$work/cpu/lib/cmake/CpuFeaturesNdkCompat" \
        -DBUILD_TRAINING_TOOLS=OFF -DGRAPHICS_DISABLED=ON -DDISABLED_LEGACY_ENGINE=ON -DDISABLE_TIFF=ON -DDISABLE_ARCHIVE=ON -DDISABLE_CURL=ON -DENABLE_NATIVE=OFF \
        -DLEPT_TIFF_RESULT=1 -DLEPT_TIFF_RESULT__TRYRUN_OUTPUT=
    "$cmake" --build "$work/build/$1/tesseract" --target libtesseract --parallel "$jobs"
    rm -rf "${home:?}/$1"
    mkdir -p "$home/$1/lib" "$home/$1/include/tesseract"
    cp "$out"/lib/libleptonica.a "$work/build/$1/tesseract/libtesseract.a" "$home/$1/lib/"
    cp "$work"/tesseract/include/tesseract/*.h "$work/build/$1/tesseract/include/tesseract/version.h" "$home/$1/include/tesseract/"
    echo "$STAMP" > "$home/$1/VERSION"
}

jobs=$(getconf _NPROCESSORS_ONLN)
for target in $missing; do
    echo "Building Tesseract for $target"
    build "$target" > "$work/log" 2>&1
done
