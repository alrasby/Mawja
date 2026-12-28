# AndroidX JNI sources

The two subdirectories are unmodified copies from the AndroidX release commits.
Copyright The Android Open Source Project and contributors, Apache-2.0 (see LICENSE and file headers).

* [graphics-path 1.0.1](https://android.googlesource.com/platform/frameworks/support/+/8a05a22af450d589ef911d772a001a49dcb05b71/graphics/graphics-path/src/main/cpp/)
* [datastore-core-android 1.1.1](https://android.googlesource.com/platform/frameworks/support/+/4e91af5f5597ac6275559f2ce4bc2f5cc852bddb/datastore/datastore-core/src/androidMain/cpp/)

Keep the Maven Java/Kotlin classes and consumer rules. Only these two JNI libraries
are built locally because their published binaries lack DWARF. Keep the resolved
versions synchronized with these sources. When upgrading, refresh the corresponding
directory from the upstream release, compare compiler flags, and verify all four
ABIs with the release checks. Test DataStore persistence across upgrades and
path iteration on API 26–33 and 34+. Never attach new symbols to older builds.
