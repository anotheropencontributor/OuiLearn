#!/usr/bin/env bash
# Copyright (C) 2026 Adil Amarsi
# SPDX-License-Identifier: GPL-3.0-only
#
# This file is part of OuiLearn, free software under the GNU General Public License version 3,
# with no warranty (see LICENSE). Keep this notice in every copy (GPL section 7(b)).
#
# Text and data mining rights are reserved under Article 4(3) of EU Directive 2019/790, except as
# the GPL allows.

# Builds ONNX Runtime, on which Piper runs, for Windows into the folder given: its library, headers, and
# licences. It takes most of half an hour, so .github/workflows/french-voice.yml keeps the result.
#
#     desktop/packaging/french-voice/onnxruntime-windows.sh <folder>
#
# Microsoft's own build for Windows reports how it is used to Microsoft, and every build made with Visual C++
# needs libraries that can't be shipped beside a program under the GPL. So this one is made with MinGW-w64, on
# Linux, with the changes that MSYS2 makes for it. The assembly in it is in the language of Microsoft's
# assembler, which UASM understands. It needs git, curl, CMake 3.28, Python, unzip, a C compiler, and
# MinGW-w64 (g++-mingw-w64-x86-64-posix).
set -euo pipefail

here=$(cd "$(dirname "$0")" && pwd)
mkdir -p "$1"
out=$(cd "$1" && pwd)
# The same sources make the same files, byte for byte, so that a release can check kept ones against the list in
# onnxruntime-windows.sha256. The library holds the path it was built in and would hold the time.
work=/tmp/ouilearn-onnxruntime
export SOURCE_DATE_EPOCH=0
rm -rf /tmp/ouilearn-onnxruntime
mkdir "$work"
trap 'rm -rf /tmp/ouilearn-onnxruntime' EXIT
cd "$work"

download() { # file, address, SHA-256
  curl -sSfL --retry 6 -o "$1" "$2"
  echo "$3  $1" | sha256sum -c --quiet
}

download onnxruntime.tar.gz https://github.com/microsoft/onnxruntime/archive/refs/tags/v1.24.4.tar.gz \
  0cf4d2ee4392fbb8aedaabc6b2ba11b4a680d1071fa4f75546c2289ca5b404cf
mkdir onnxruntime-source
tar -xzf onnxruntime.tar.gz -C onnxruntime-source --strip-components=1 --no-same-owner
while read -r sum patch; do
  download "$patch" "https://raw.githubusercontent.com/msys2/MINGW-packages/391312e78f0c48be50f8a581944db0ba591fc58d/mingw-w64-onnxruntime/$patch" "$sum"
  patch -s -p1 -d onnxruntime-source < "$patch"
done <<'PATCHES'
45832cc89281d847af7daad1a09169bfbfdde21d2a3b9372c814fd268a2a629b 0001-mingw-cmake-fixes.patch
af825c41899cda925082d2056e4da8ccffd239f820afa4e2f81e112774801724 0002-mingw-compiler-compat.patch
90123449e068f8e09d914c68f9518a9590eb3bdd8753bfa21bf01a394aa40404 0003-mingw-etw-telemetry-wil-stubs.patch
0217f6f1ee5047adb38681b2768b151cec3d82e79bef0dff623156eb2ac1f051 0004-mingw-fstream-and-logging-sinks-core.patch
3cc6e6840bb6cf05a8f8279157fecc7af16467cd7181beacb7811d17f5d2f722 0005-mingw-mlas-assembly-macros.patch
PATCHES
git init -q uasm
git -C uasm fetch -q --depth 1 https://github.com/Terraspace/UASM.git 77cb377e067a2078ed1dee9e15d24685771a7b98
git -C uasm checkout -q --detach FETCH_HEAD
make -C uasm -f Makefile-Linux-GCC-64.mak -j "$(nproc)"
download protoc.zip https://github.com/protocolbuffers/protobuf/releases/download/v21.12/protoc-21.12-linux-x86_64.zip \
  3a4c1e5f2516c639d3079b1586e703fc7bcfa2136d58bda24d1d54f949c315e8
unzip -q protoc.zip -d protoc
# Linux tells capitals in file names apart, and these headers are asked for with some.
mkdir headers
for name in Windows DbgHelp PathCch SetupAPI Winver; do echo "#include <${name,,}.h>" > "headers/$name.h"; done
# GCC doesn't line up the stack as AVX asks for on Windows, so the moves mustn't rely on it.
flags="-mxsave -Wa,-muse-unaligned-vector-move -w -I$work/headers -DPLATFORM_WINDOWS -DNOGDI -DNOMINMAX"
flags="$flags -D_USE_MATH_DEFINES -D_WIN32_WINNT=0x0A00 -D_NO_W32_PSEUDO_MODIFIERS -D_Frees_ptr_opt_="
# Piper reaches the rest of ONNX Runtime through this one function.
printf 'EXPORTS\n OrtGetApiBase @1\n' > onnxruntime.def
cmake -Wno-dev -S onnxruntime-source/cmake -B onnxruntime-build -DCMAKE_TOOLCHAIN_FILE="$here/windows.cmake" \
  -DCMAKE_BUILD_TYPE=Release -DCMAKE_CXX_FLAGS="$flags" -DCMAKE_DISABLE_FIND_PACKAGE_flatbuffers=ON \
  -DCMAKE_SHARED_LINKER_FLAGS="-static -Wl,--gc-sections,--no-insert-timestamp $work/onnxruntime.def" \
  -DCMAKE_ASM_MASM_COMPILER="$work/uasm/GccUnixR/uasm" -DCMAKE_ASM_MASM_FLAGS=-win64 \
  -DONNX_CUSTOM_PROTOC_EXECUTABLE="$work/protoc/bin/protoc" -Donnxruntime_BUILD_SHARED_LIB=ON \
  -Donnxruntime_BUILD_UNIT_TESTS=OFF -Donnxruntime_ENABLE_DELAY_LOADING_WIN_DLLS=OFF -Donnxruntime_DISABLE_ML_OPS=ON
cmake --build onnxruntime-build --target onnxruntime -j "$(nproc)"
rm -rf "$out/include" "$out/lib"
mkdir "$out/include" "$out/lib"
cp onnxruntime-source/include/onnxruntime/core/session/*.h "$out/include"
cp onnxruntime-source/{LICENSE,ThirdPartyNotices.txt} "$out"
x86_64-w64-mingw32-strip -o "$out/lib/onnxruntime.dll" onnxruntime-build/onnxruntime.dll
