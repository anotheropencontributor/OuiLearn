#!/usr/bin/env bash
# Copyright (C) 2026 Adil Amarsi
# SPDX-License-Identifier: GPL-3.0-only
#
# This file is part of OuiLearn, free software under the GNU General Public License version 3,
# with no warranty (see LICENSE). Keep this notice in every copy (GPL section 7(b)).
#
# Text and data mining rights are reserved under Article 4(3) of EU Directive 2019/790, except as
# the GPL allows.

# Builds the French voice of the Linux packages, or of the portable Windows version, into the folder given:
# Siwis, read by Piper. Siwis is in siwis/, and the sources of Piper are downloaded.
#
#     desktop/packaging/french-voice/build.sh <folder>
#     desktop/packaging/french-voice/build.sh <folder> windows [<folder of ONNX Runtime>]
#
# Both run on Linux, and need git, curl, CMake 3.28, and a C++ compiler. The first also needs PulseAudio's
# headers (libpulse-dev), and its program runs on systems whose C and C++ libraries are at least as new as
# those it is built with. The second needs what onnxruntime-windows.sh does. That script builds ONNX Runtime
# into the folder given last, if it isn't there yet.
set -euo pipefail

here=$(cd "$(dirname "$0")" && pwd)
target=${2:-linux}
case "$target" in linux | windows) ;; *) echo "Unknown system: $target" >&2; exit 2 ;; esac
mkdir -p "$1"
out=$(cd "$1" && pwd)
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
runtime=${3:-$work/runtime}
mkdir -p "$runtime"
runtime=$(cd "$runtime" && pwd)
cd "$work"

source_of() { # folder, repository, commit
  git init -q "$1"
  git -C "$1" fetch -q --depth 1 "$2" "$3"
  git -C "$1" -c advice.detachedHead=false checkout -q FETCH_HEAD
}
download() { # file, address, SHA-256
  curl -sSfL --retry 6 -o "$1" "$2"
  echo "$3  $1" | sha256sum -c --quiet
}

# Piper 1.9.3, and the two sources that its libpiper/CMakeLists.txt names, at the commits it names.
source_of piper https://github.com/OHF-Voice/piper1-gpl.git 1b1c60ceee4f1c861f1159aaae03d05050c2999c
source_of espeak-ng https://github.com/espeak-ng/espeak-ng.git 212928b394a96e8fd2096616bfd54e17845c48f6
source_of open_jtalk https://github.com/tsukumijima/open_jtalk.git 4a1ef70897689d2ee6b8f9be35454a3a4b15b289

mkdir onnxruntime
if [ "$target" = linux ]; then
  # ONNX Runtime comes as Microsoft builds it.
  download onnxruntime.tgz https://github.com/microsoft/onnxruntime/releases/download/v1.22.0/onnxruntime-linux-x64-1.22.0.tgz \
    8344d55f93d5bc5021ce342db50f62079daf39aaafb5d311a451846228be49b3
  tar -xzf onnxruntime.tgz -C onnxruntime --strip-components=1 --no-same-owner
else
  # It is built from its source, unless the folder given has it already.
  [ -f "$runtime/lib/onnxruntime.dll" ] || "$here/onnxruntime-windows.sh" "$runtime"
  cp -r "$runtime/." onnxruntime
fi

# The sources above stand in for what Piper's build would download. It also looks for Sonic, which its
# eSpeak NG is built without. The large word lists for Russian and Chinese (10 MB) stay out. The other
# languages' data stays, because eSpeak NG turns to it for a word or a sign that isn't French.
sed -i -E \
  -e 's|GIT_REPOSITORY https://github.com/espeak-ng/espeak-ng.git|URL ${CMAKE_SOURCE_DIR}/../../espeak-ng|' \
  -e 's|GIT_REPOSITORY https://github.com/tsukumijima/open_jtalk.git|URL ${CMAKE_SOURCE_DIR}/../../open_jtalk|' \
  -e '/^ *GIT_TAG /d' \
  -e 's|-DUSE_LIBSONIC:BOOL=OFF|& -DSONIC_LIB=none -DSONIC_INC=none|' \
  -e 's/-DEXTRA_(cmn|ru):BOOL=ON/-DEXTRA_\1:BOOL=OFF/' \
  piper/libpiper/CMakeLists.txt
piper() { # build folder, CMake target, more options
  cmake -S piper/libpiper -B "$1" -DCMAKE_BUILD_TYPE=Release -DONNXRUNTIME_DIR="$work/onnxruntime" "${@:3}"
  cmake --build "$1" --target "$2" -j "$(nproc)"
}
rm -rf "${out:?}"/*
if [ "$target" = linux ]; then
  piper build piper -DCMAKE_SKIP_RPATH=ON
  install -s -m 755 build/libpiper.so "$out"
  install -m 755 onnxruntime/lib/libonnxruntime.so.1 "$out"
  # The libraries are found beside the program, also by one another.
  c++ -std=c++17 -O2 -Wall -Wextra -s "$here/french-voice.cpp" -o "$out/ouilearn-french-voice" \
    -Ipiper/libpiper/include -L"$out" -lpiper -l:libonnxruntime.so.1 \
    -Wl,-rpath,'$ORIGIN' -Wl,--disable-new-dtags
else
  # eSpeak NG makes its data with its own program, so that part is built for this system.
  piper build espeak_ng_external -DONNXRUNTIME_LIB="$work/onnxruntime/lib/onnxruntime.dll"
  # The parts that Piper's build starts take the compiler from the environment.
  export CMAKE_TOOLCHAIN_FILE=$here/windows.cmake
  # ONNX Runtime's headers use a note for Microsoft's compiler that Ubuntu's MinGW-w64 doesn't know.
  piper windows piper -DONNXRUNTIME_LIB="$work/onnxruntime/lib/onnxruntime.dll" -DCMAKE_CXX_FLAGS=-D_Frees_ptr_opt_=
  install -m 755 windows/libpiper.dll onnxruntime/lib/onnxruntime.dll "$out"
  x86_64-w64-mingw32-strip "$out/libpiper.dll"
  x86_64-w64-mingw32-windres "$here/windows.rc" windows.o
  x86_64-w64-mingw32-g++-posix -std=c++17 -O2 -Wall -Wextra -s "$here/french-voice.cpp" windows.o -o "$out/ouilearn-french-voice.exe" \
    -Ipiper/libpiper/include "$out/libpiper.dll" -lwinmm -static
  # A library that isn't in every Windows 10 has to come along, or the program doesn't start.
  for file in "$out"/*.{exe,dll}; do
    x86_64-w64-mingw32-objdump -p "$file" | sed -n 's/.*DLL Name: //p' | tr '[:upper:]' '[:lower:]' | while read -r library; do
      case "$library" in
        kernel32.dll | advapi32.dll | dbghelp.dll | msvcrt.dll | winmm.dll | api-ms-win-core-path-l1-1-0.dll) ;;
        *) [ -f "$out/$library" ] || { echo "$(basename "$file") needs $library, which isn't here." >&2; exit 1; } ;;
      esac
    done
  done
fi
install -m 644 "$here/siwis/fr_FR-siwis-medium.onnx" "$out/siwis.onnx"
install -m 644 "$here/siwis/fr_FR-siwis-medium.onnx.json" "$out/siwis.onnx.json"
cp -r build/espeak_ng-install/share/espeak-ng-data "$out"

mkdir "$out/licences"
cp piper/COPYING "$out/licences/piper-and-espeak-ng.txt"
cat espeak-ng/COPYING.{APACHE,BSD2,UCD} > "$out/licences/parts-of-espeak-ng.txt"
{
  echo 'JSON for Modern C++, copyright 2013-2022 Niels Lohmann <https://nlohmann.me>, and uni-algo:'
  sed -n '/^ \* MIT License$/,/^ \* SOFTWARE\.$/s/^ \* \{0,1\}//p' piper/libpiper/include/uni_algo.h
} > "$out/licences/json-and-uni-algo.txt"
cp open_jtalk/src/COPYING "$out/licences/open-jtalk.txt"
cat onnxruntime/LICENSE onnxruntime/ThirdPartyNotices.txt > "$out/licences/onnxruntime.txt"
if [ "$target" = windows ]; then
  cp /usr/share/doc/mingw-w64-common/copyright "$out/licences/mingw-w64.txt"
  # For the changes to ONNX Runtime that onnxruntime-windows.sh takes from there.
  download "$out/licences/msys2.txt" https://raw.githubusercontent.com/msys2/MINGW-packages/391312e78f0c48be50f8a581944db0ba591fc58d/LICENSE \
    e08ac31ef517ea449b7f402ab7940c750127c1de0566458d8e80635be9fa4055
fi
cat "$here/siwis/README.md" "$here/siwis/MODEL_CARD" "$here/siwis/CC-BY-4.0.txt" > "$out/licences/siwis.txt"
