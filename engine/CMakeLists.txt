# Downloads the official sources of KataGo and Eigen, and builds KataGo for the phone's processor.
cmake_minimum_required(VERSION 3.22.1)
project(baduk-katago CXX)

include(FetchContent)
FetchContent_Declare(katago_sources
  URL https://codeload.github.com/lightvector/KataGo/tar.gz/refs/tags/v1.19.0
  URL_HASH SHA256=f3f4529fa70a962805bb4e4de544bc447619ea753dfd142b88dc705387c1090b
  DOWNLOAD_NAME katago.tar.gz)
FetchContent_Declare(eigen_sources
  URL https://gitlab.com/libeigen/eigen/-/archive/5.0.1/eigen-5.0.1.tar.gz
  URL_HASH SHA256=e9c326dc8c05cd1e044c71f30f1b2e34a6161a3b6ecf445d56b53ff1669e3dec)
FetchContent_GetProperties(katago_sources)
if(NOT katago_sources_POPULATED)
  FetchContent_Populate(katago_sources)
endif()
FetchContent_GetProperties(eigen_sources)
if(NOT eigen_sources_POPULATED)
  FetchContent_Populate(eigen_sources)
endif()

set(USE_BACKEND EIGEN CACHE STRING "" FORCE)
set(EIGEN3_INCLUDE_DIRS ${eigen_sources_SOURCE_DIR} CACHE PATH "" FORCE)
set(NO_GIT_REVISION 1 CACHE BOOL "" FORCE)
# KataGo expects this header to be included already, as it is on Linux.
set(CMAKE_CXX_FLAGS "${CMAKE_CXX_FLAGS} -include endian.h")
add_subdirectory(${katago_sources_SOURCE_DIR}/cpp katago)

# It is a program, but only the files named like a library end up in the APK.
set_target_properties(katago PROPERTIES PREFIX lib SUFFIX .so)
