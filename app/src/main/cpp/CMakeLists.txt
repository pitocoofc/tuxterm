cmake_minimum_required(VERSION 3.22.1)
project(tuxterm_pty C)

add_library(ptybridge SHARED ptybridge.c)

target_compile_options(ptybridge PRIVATE -O2 -Wall -Wextra)

# 16 KB page alignment for devices with 16 KB memory pages (Android 15+).
if(ANDROID_ABI STREQUAL "arm64-v8a")
    target_link_options(ptybridge PRIVATE "-Wl,-z,max-page-size=16384")
endif()
