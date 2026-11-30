cmake_minimum_required(VERSION 3.22.1)

project(JustPlay64)

add_subdirectory(../../../../third_party/SDL2 third_party/SDL2_build)
add_subdirectory(../../../../third_party/mupen64plus-core third_party/mupen64plus_build)
add_subdirectory(../../../../third_party/mupen64plus-rsp-hle third_party/rsp_hle_build)
add_subdirectory(../../../../third_party/mupen64plus-audio-sdl third_party/audio_sdl_build)
add_subdirectory(../../../../third_party/mupen64plus-input-sdl third_party/input_sdl_build)
add_subdirectory(../../../../third_party/mupen64plus-video-rice third_party/video_rice_build)

add_library(
        justplay64
        SHARED
        native-lib.cpp
)

find_library(log-lib log)
find_library(dl-lib dl)
find_library(m-lib m)
find_library(gles-lib GLESv2)
find_library(egl-lib EGL)

target_link_libraries(
        justplay64
        ${log-lib}
        ${dl-lib}
        ${m-lib}
        ${gles-lib}
        ${egl-lib}
        SDL2::SDL2-static
        mupen64plus-core
        mupen64plus-rsp-hle
        mupen64plus-audio-sdl
        mupen64plus-input-sdl
        mupen64plus-video-rice
)
