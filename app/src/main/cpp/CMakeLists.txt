cmake_minimum_required(VERSION 3.22)
project(mawja_transcript LANGUAGES C CXX)

include(FetchContent)
set(BUILD_SHARED_LIBS OFF CACHE BOOL "" FORCE)
set(CMAKE_POSITION_INDEPENDENT_CODE ON)
set(WHISPER_BUILD_TESTS OFF CACHE BOOL "" FORCE)
set(WHISPER_BUILD_EXAMPLES OFF CACHE BOOL "" FORCE)
set(WHISPER_BUILD_SERVER OFF CACHE BOOL "" FORCE)
set(GGML_NATIVE OFF CACHE BOOL "" FORCE)
set(GGML_OPENMP OFF CACHE BOOL "" FORCE)
set(GGML_AVX OFF CACHE BOOL "" FORCE)
set(GGML_AVX2 OFF CACHE BOOL "" FORCE)
set(GGML_FMA OFF CACHE BOOL "" FORCE)
set(GGML_F16C OFF CACHE BOOL "" FORCE)
set(GGML_BMI2 OFF CACHE BOOL "" FORCE)
set(GGML_SSE42 OFF CACHE BOOL "" FORCE)

FetchContent_Declare(whisper
    URL https://codeload.github.com/ggml-org/whisper.cpp/tar.gz/2eeeba56e9edd762b4b38467bab96c2517163158
    URL_HASH SHA256=089b898aa83b24a8321e0fd554eeb0967fb03dd687e27f6374c72d3363b5b429
)
FetchContent_MakeAvailable(whisper)

# Keep offline inference practical in debug builds, including emulator tests.
foreach(engine_target whisper ggml-base ggml-cpu)
    target_compile_options(${engine_target} PRIVATE $<$<CONFIG:Debug>:-O2>)
endforeach()

add_library(mawja_transcript SHARED transcript.cpp)
target_compile_features(mawja_transcript PRIVATE cxx_std_17)
target_link_libraries(mawja_transcript PRIVATE whisper)
if(NOT ANDROID)
    find_package(JNI REQUIRED COMPONENTS JVM)
    target_include_directories(mawja_transcript PRIVATE ${JNI_INCLUDE_DIRS})
endif()
