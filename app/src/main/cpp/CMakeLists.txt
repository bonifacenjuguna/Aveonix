cmake_minimum_required(VERSION 3.22.1)
project(aveonix C)
file(GLOB LAME lame/libmp3lame/*.c)
# LAME stays a separate shared library, as the LGPL asks.
add_library(mp3lame SHARED ${LAME})
target_include_directories(mp3lame PUBLIC lame/include PRIVATE lame/libmp3lame .)
target_compile_definitions(mp3lame PRIVATE HAVE_CONFIG_H)
add_library(aveonix_mp3 SHARED mp3.c)
target_link_libraries(aveonix_mp3 mp3lame)
