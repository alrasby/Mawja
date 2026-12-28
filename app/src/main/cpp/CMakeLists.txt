cmake_minimum_required(VERSION 3.22)
project(mawja_androidx LANGUAGES C CXX)

# Keep the original AndroidX target names and JNI registration code.
add_subdirectory(graphics-path)
add_subdirectory(datastore-core)
target_compile_features(androidx.graphics.path PRIVATE cxx_std_17)
target_compile_options(androidx.graphics.path PRIVATE
    -fno-exceptions -fno-rtti -ffast-math -ffp-contract=fast
    -fvisibility-inlines-hidden -fvisibility=hidden
    -ffunction-sections -fdata-sections)
target_link_options(androidx.graphics.path PRIVATE
    # Retain local functions so DWARF ranges do not point at discarded sections.
    -Wl,--no-gc-sections -Wl,-Bsymbolic-functions -nostdlib++)

# DWARF belongs in the bundle metadata. AGP strips the installed copies.
foreach(lib androidx.graphics.path shared_counter datastore_shared_counter)
    target_compile_options(${lib} PRIVATE -g -fdebug-prefix-map=${CMAKE_CURRENT_SOURCE_DIR}=androidx)
endforeach()
