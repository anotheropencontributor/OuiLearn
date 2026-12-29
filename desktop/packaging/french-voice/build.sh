#!/usr/bin/env bash
# Copyright (C) 2026 Adil Amarsi
# SPDX-License-Identifier: GPL-3.0-only
#
# This file is part of OuiLearn, free software under the GNU General Public License version 3,
# with no warranty (see LICENSE). Keep this notice in every copy (GPL section 7(b)).
#
# Text and data mining rights are reserved under Article 4(3) of EU Directive 2019/790, except as
# the GPL allows.

# Builds the French voice of the Linux packages into the folder given: Siwis, read by Piper. It needs
# git, curl, CMake 3.26, a C++ compiler, and PulseAudio's headers (libpulse-dev). Siwis is in siwis/, and
# the sources of Piper are downloaded.
#
#     desktop/packaging/french-voice/build.sh <folder>
#
# The program runs on systems whose C and C++ libraries are at least as new as those it is built with.
set -euo pipefail

here=$(cd "$(dirname "$0")" && pwd)
mkdir -p "$1"
out=$(cd "$1" && pwd)
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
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

# ONNX Runtime comes as Microsoft builds it.
download onnxruntime.tgz https://github.com/microsoft/onnxruntime/releases/download/v1.22.0/onnxruntime-linux-x64-1.22.0.tgz \
  8344d55f93d5bc5021ce342db50f62079daf39aaafb5d311a451846228be49b3
mkdir onnxruntime
tar -xzf onnxruntime.tgz -C onnxruntime --strip-components=1 --no-same-owner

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
cmake -S piper/libpiper -B build -DCMAKE_BUILD_TYPE=Release -DCMAKE_SKIP_RPATH=ON -DONNXRUNTIME_DIR="$work/onnxruntime"
cmake --build build --target piper -j "$(nproc)"

rm -rf "${out:?}"/*
install -s -m 755 build/libpiper.so "$out"
install -m 755 onnxruntime/lib/libonnxruntime.so.1 "$out"
# The libraries are found beside the program, also by one another.
c++ -std=c++17 -O2 -Wall -Wextra -s "$here/french-voice.cpp" -o "$out/ouilearn-french-voice" \
  -Ipiper/libpiper/include -L"$out" -lpiper -l:libonnxruntime.so.1 \
  -Wl,-rpath,'$ORIGIN' -Wl,--disable-new-dtags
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
cat "$here/siwis/README.md" "$here/siwis/MODEL_CARD" "$here/siwis/CC-BY-4.0.txt" > "$out/licences/siwis.txt"
