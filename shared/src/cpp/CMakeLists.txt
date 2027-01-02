cmake_minimum_required(VERSION 3.22.1)
project(scanner_core CXX)

find_package(OpenCV REQUIRED CONFIG)
# Built by scripts/build-tesseract.sh before CMake runs.
set(TESSERACT ${CMAKE_CURRENT_SOURCE_DIR}/../../../third_party/tesseract/${ANDROID_ABI})

add_library(scanner_core SHARED scan_core.cpp text_reader.cpp jni_bridge.cpp)
target_compile_options(scanner_core PRIVATE -Wall -Wextra -O2)
# F-Droid publishes our own APK only if its build comes out identical, so nothing may depend on the folder it is built in.
get_filename_component(PROJECT_ROOT ${CMAKE_CURRENT_SOURCE_DIR}/../../.. ABSOLUTE)
target_compile_options(scanner_core PRIVATE -ffile-prefix-map=${GRADLE_HOME}=gradle -ffile-prefix-map=${PROJECT_ROOT}=. -ffile-prefix-map=${ANDROID_NDK}=ndk)
target_include_directories(scanner_core PRIVATE ${TESSERACT}/include)
target_link_libraries(scanner_core PRIVATE OpenCV::opencv_java4 ${TESSERACT}/lib/libtesseract.a ${TESSERACT}/lib/libleptonica.a log)
# Without this the library would export every function of the two static ones.
target_link_options(scanner_core PRIVATE -Wl,--exclude-libs,ALL -Wl,--gc-sections -Wl,--build-id=none)
