#!/bin/bash
# Usage: export.sh <folder of the RekaClient repository>
set -euo pipefail
source=$(realpath "$1")
here=$(cd "$(dirname "$0")" && pwd)
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT

# The same file as the one that CMake makes there
python3 - "$source/cosmetics/models" "$work/KnifeFiles.cpp" <<'P'
import pathlib, sys
files = sorted(pathlib.Path(sys.argv[1]).glob("*.knife"))
with open(sys.argv[2], "w") as out:
    out.write("#include <cstddef>\nnamespace Cosmetics {\nstruct KnifeFile { const char* name; const unsigned char* data; size_t size; };\n")
    for file in files:
        out.write(f"static const unsigned char {file.stem}[] = {{{','.join(map(str, file.read_bytes()))}}};\n")
    names = ",".join(f'{{"{file.stem}", {file.stem}, sizeof({file.stem})}}' for file in files)
    out.write(f"extern const KnifeFile knifeFiles[] = {{{names}}};\nextern const size_t knifeFileCount = {len(files)};\n}}\n")
P
export source work
printf '%s\n' "$source"/cosmetics/*.cpp "$work/KnifeFiles.cpp" "$here/export.cpp" | xargs -P "$(nproc)" -I{} sh -c \
    'g++ -std=c++23 -O2 -I"$source/cosmetics" -I"$source/lib" -c "$1" -o "$work/$(basename "$1").o"' _ {}
gcc -O2 -I"$source/lib" -I"$source/lib/miniz" -c "$source/lib/miniz/miniz.c" -o "$work/miniz.o"
g++ "$work"/*.o -o "$work/export"
"$work/export" "$source/cosmetics/models" "$here/../../core/src/main/resources" "$here/../../core/src/test/resources/golden"
