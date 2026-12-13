# Builds ozer.dll for Windows x64 from the SAME C++ files the Android app uses
# (asr_jni.cpp = speech recognition, separator.cpp/sep_jni.cpp = vocal separation).
# Usage (see .github/workflows/build-windows.yml):
#   cmake -S windows/native -B build-native -A x64 -DORT_LIB=<path to onnxruntime.lib>
cmake_minimum_required(VERSION 3.18)
project(ozer CXX)

set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)
# static C++ runtime: ozer.dll then needs nothing but onnxruntime.dll
set(CMAKE_MSVC_RUNTIME_LIBRARY "MultiThreaded")

set(SRC ${CMAKE_CURRENT_SOURCE_DIR}/../../app/src/main/cpp)
set(ORT_LIB "" CACHE FILEPATH "onnxruntime.lib (import library of onnxruntime.dll)")
if(NOT EXISTS "${ORT_LIB}")
    message(FATAL_ERROR "Pass -DORT_LIB=<path>/onnxruntime.lib (the workflow generates it from onnxruntime.dll)")
endif()

find_package(JNI REQUIRED)

add_library(ozer SHARED ${SRC}/asr_jni.cpp ${SRC}/separator.cpp ${SRC}/sep_jni.cpp)
# the header in app/src/main/cpp/ort/include is ONNX Runtime 1.16 (API 16): use the matching 1.16.x onnxruntime.dll
target_include_directories(ozer PRIVATE ${SRC} ${SRC}/ort/include ${JNI_INCLUDE_DIRS})
target_compile_definitions(ozer PRIVATE _CRT_SECURE_NO_WARNINGS NOMINMAX)
target_link_libraries(ozer PRIVATE ${ORT_LIB})
