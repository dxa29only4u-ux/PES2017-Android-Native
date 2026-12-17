cmake_minimum_required(VERSION 3.22.1)
project(pesnative LANGUAGES CXX)

add_library(pes_core STATIC pe_image.cpp)
target_include_directories(pes_core PUBLIC include)
target_compile_features(pes_core PUBLIC cxx_std_20)
target_compile_options(pes_core PRIVATE -Wall -Wextra -Wpedantic)
set_target_properties(pes_core PROPERTIES POSITION_INDEPENDENT_CODE ON)

add_library(pesnative SHARED native-lib.cpp)
target_compile_features(pesnative PRIVATE cxx_std_20)
target_compile_options(pesnative PRIVATE -Wall -Wextra -Wpedantic)
target_link_libraries(pesnative PRIVATE pes_core)
