cmake_minimum_required(VERSION 3.18.1)
project(ozer)

# ONNX Runtime נבנה ב-CI ומועתק לכאן (ort/include, ort/lib/<abi>)
set(ORT_DIR ${CMAKE_CURRENT_SOURCE_DIR}/ort)

# בדיקה מוקדמת: אם ONNX Runtime חסר, מקבלים הודעה ברורה במקום כשל ninja עלום
if(NOT EXISTS ${ORT_DIR}/include/onnxruntime_c_api.h)
    message(FATAL_ERROR
        "ONNX Runtime חסר: לא נמצא ${ORT_DIR}/include/onnxruntime_c_api.h. "
        "יש להוריד את ort-armeabi-v7a ו-ort-arm64-v8a מה-Artifacts של GitHub Actions "
        "ולהעתיק לתוך app/src/main/cpp/ort/ (include/ ו-lib/<abi>/libonnxruntime.so).")
endif()
if(NOT EXISTS ${ORT_DIR}/lib/${ANDROID_ABI}/libonnxruntime.so)
    message(FATAL_ERROR
        "חסר ${ORT_DIR}/lib/${ANDROID_ABI}/libonnxruntime.so עבור ABI=${ANDROID_ABI}.")
endif()

add_library(onnxruntime SHARED IMPORTED)
set_target_properties(onnxruntime PROPERTIES
        IMPORTED_LOCATION ${ORT_DIR}/lib/${ANDROID_ABI}/libonnxruntime.so)

# גרסת debug של AGP מקמפלת ב--O0 - בלי אופטימיזציה ה-FFT של הפרדת הקול איטי פי כמה
set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_FLAGS_DEBUG "-O3 -DNDEBUG")

add_library(ozer SHARED asr_jni.cpp separator.cpp sep_jni.cpp)
target_include_directories(ozer PRIVATE ${ORT_DIR}/include)
target_link_libraries(ozer onnxruntime log)
