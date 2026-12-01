cmake_minimum_required(VERSION 3.22.1)
project(myos_native LANGUAGES CXX)

add_library(myos_native SHARED native_bridge.cpp)

target_compile_features(myos_native PRIVATE cxx_std_17)
target_compile_options(myos_native PRIVATE -Wall -Wextra -Wpedantic)
