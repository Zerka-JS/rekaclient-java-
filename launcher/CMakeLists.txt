# The launcher for Windows: one file, which contains the client for each version of Minecraft.
# It is made on Linux, with MinGW: see README.md.
cmake_minimum_required(VERSION 3.24)
project(RekaclientJava VERSION 2.3.0 LANGUAGES C CXX RC)

# Where the players find the source code of this version, as the license requires. The new versions are its releases.
set(CLIENT_SOURCE_URL "https://github.com/Zerka-JS/rekaclient-java-")

# The number of our application at Microsoft, once Mojang has approved it: the players then sign in with it, and this launcher starts the game
# itself. Without a number, the launcher of Minecraft does it. It is not a secret.
set(CLIENT_MICROSOFT_ID "" CACHE STRING "Application (client) ID")

if (NOT CMAKE_BUILD_TYPE)
    set(CMAKE_BUILD_TYPE Release)
endif ()
set(CMAKE_CXX_STANDARD 23)
set(CMAKE_CXX_STANDARD_REQUIRED ON)
set(CMAKE_RUNTIME_OUTPUT_DIRECTORY "${CMAKE_BINARY_DIR}")
add_compile_options("-ffile-prefix-map=${CMAKE_SOURCE_DIR}=." "-ffile-prefix-map=${CMAKE_BINARY_DIR}=build")

# ---- The cosmetics and their pictures: the code of the Bedrock version, as it is

include(FetchContent)
FetchContent_Declare(
        rekaclient
        GIT_REPOSITORY https://github.com/1337133713377/RekaClient.git
        GIT_TAG        cdfc6f3f55cb6f44ae7bd2a23679ea1f11d65932 # 1.9.0, the same as in tools/export-cosmetics
        SOURCE_SUBDIR  none # Only its files, not its own programs
)
FetchContent_MakeAvailable(rekaclient)

# The knives are written as numbers in a source file, to be inside of the program
file(GLOB KNIFE_FILES "${rekaclient_SOURCE_DIR}/cosmetics/models/*.knife")
set(KNIFE_SOURCE "// Made by CMakeLists.txt\n#include <cstddef>\nnamespace Cosmetics {\nstruct KnifeFile { const char* name; const unsigned char* data; size_t size; };\n")
set(KNIFE_LIST "")
foreach (KNIFE_FILE ${KNIFE_FILES})
    get_filename_component(KNIFE_NAME "${KNIFE_FILE}" NAME_WE)
    file(READ "${KNIFE_FILE}" KNIFE_BYTES HEX)
    string(REGEX REPLACE "(................................)" "\\1\n" KNIFE_BYTES "${KNIFE_BYTES}")
    string(REGEX REPLACE "([0-9a-f][0-9a-f])" "0x\\1," KNIFE_BYTES "${KNIFE_BYTES}")
    string(APPEND KNIFE_SOURCE "static const unsigned char ${KNIFE_NAME}[] = {\n${KNIFE_BYTES}};\n")
    string(APPEND KNIFE_LIST "{\"${KNIFE_NAME}\", ${KNIFE_NAME}, sizeof(${KNIFE_NAME})}, ")
endforeach ()
string(APPEND KNIFE_SOURCE "extern const KnifeFile knifeFiles[] = {${KNIFE_LIST}};\nextern const size_t knifeFileCount = sizeof(knifeFiles) / sizeof(KnifeFile);\n}\n")
file(CONFIGURE OUTPUT "${CMAKE_BINARY_DIR}/KnifeFiles.cpp" CONTENT "${KNIFE_SOURCE}" @ONLY)

file(GLOB COSMETICS_FILES "${rekaclient_SOURCE_DIR}/cosmetics/*.cpp")
add_library(Cosmetics STATIC ${COSMETICS_FILES} "${CMAKE_BINARY_DIR}/KnifeFiles.cpp" "${rekaclient_SOURCE_DIR}/lib/miniz/miniz.c")
target_include_directories(Cosmetics SYSTEM PUBLIC "${rekaclient_SOURCE_DIR}" "${rekaclient_SOURCE_DIR}/lib")
target_compile_definitions(Cosmetics PRIVATE MINIZ_NO_STDIO MINIZ_NO_TIME MINIZ_NO_ZLIB_COMPATIBLE_NAMES)

# ---- The client for each version of Minecraft, made before by Gradle

set(CLIENT_RESOURCES "")
foreach (MINECRAFT 26.4.1 1.8.9)
    string(REPLACE "." "_" NAME "${MINECRAFT}")
    file(GLOB CLIENT "${CMAKE_SOURCE_DIR}/../versions/${MINECRAFT}/build/libs/rekaclient-mc${MINECRAFT}-*.jar")
    set(DESCRIPTION "${CMAKE_SOURCE_DIR}/versions/${MINECRAFT}.json")
    list(LENGTH CLIENT COUNT)
    if (NOT EXISTS "${DESCRIPTION}")
        message(STATUS "Minecraft ${MINECRAFT}: not ready yet")
        continue()
    elseif (NOT COUNT EQUAL 1)
        message(FATAL_ERROR "Make the client first: gradle :versions:${MINECRAFT}:build. Found: ${CLIENT}")
    endif ()
    string(APPEND CLIENT_RESOURCES "IDR_CLIENT_${NAME} RCDATA \"${CLIENT}\"\nIDR_DESCRIPTION_${NAME} RCDATA \"${DESCRIPTION}\"\n")
    list(APPEND CLIENT_FILES "${CLIENT}" "${DESCRIPTION}")
endforeach ()

# ---- The launcher

configure_file(Version.hpp.in Version.hpp @ONLY)
configure_file(launcher.rc.in launcher.rc @ONLY)
set_source_files_properties("${CMAKE_BINARY_DIR}/launcher.rc" PROPERTIES OBJECT_DEPENDS "${CLIENT_FILES};${CMAKE_SOURCE_DIR}/launcher.manifest;${CMAKE_SOURCE_DIR}/rekaclient.ico")

file(GLOB LAUNCHER_FILES "*.cpp")
add_executable(launcher WIN32 ${LAUNCHER_FILES} "${CMAKE_BINARY_DIR}/launcher.rc")
set_target_properties(launcher PROPERTIES OUTPUT_NAME RekaclientJava)
target_include_directories(launcher PRIVATE "${CMAKE_SOURCE_DIR}" "${CMAKE_BINARY_DIR}")
target_compile_definitions(launcher PRIVATE UNICODE _UNICODE NOMINMAX WINVER=0x0A00 _WIN32_WINNT=0x0A00 NTDDI_VERSION=0x0A000006)
target_compile_options(launcher PRIVATE $<$<COMPILE_LANGUAGE:CXX>:-Wall -Wextra -Wno-missing-field-initializers -Wno-cast-function-type>)
target_link_libraries(launcher PRIVATE Cosmetics bcrypt comctl32 crypt32 comdlg32 dwmapi gdi32 gdiplus ole32 oleaut32 shell32 user32 uuid winhttp ws2_32)
target_link_options(launcher PRIVATE -static -municode -s) # Nothing else to install
