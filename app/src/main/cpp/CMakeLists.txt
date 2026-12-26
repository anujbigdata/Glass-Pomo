cmake_minimum_required(VERSION 3.22.1)
project(amarpomo_glass LANGUAGES CXX)

set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)
set(CMAKE_CXX_EXTENSIONS OFF)

add_library(amarpomo_glass SHARED
    jni_bridge.cpp
    glass_optics.cpp
    glass_spring.cpp
    glass_governor.cpp
)

target_include_directories(amarpomo_glass PRIVATE ${CMAKE_CURRENT_SOURCE_DIR})
target_compile_options(amarpomo_glass PRIVATE -O3 -fvisibility=hidden -Wall -Wextra -Wno-unused-parameter)

# 16 KB page-size support (Android 15+ devices): a superset of 4 KB alignment.
target_link_options(amarpomo_glass PRIVATE "-Wl,-z,max-page-size=16384")

find_library(log-lib log)
target_link_libraries(amarpomo_glass ${log-lib})
