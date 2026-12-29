#!/usr/bin/env bash
# Copyright (C) 2026 Adil Amarsi
# SPDX-License-Identifier: GPL-3.0-only
#
# This file is part of OuiLearn, free software under the GNU General Public License version 3,
# with no warranty (see LICENSE). Keep this notice in every copy (GPL section 7(b)).
#
# Text and data mining rights are reserved under Article 4(3) of EU Directive 2019/790, except as
# the GPL allows.

# Makes the class archive of a Linux package: the app's classes as Java has them in memory, read and checked,
# so that a start only has to map one file. It needs a Linux app folder from createDistributable, Xvfb, and
# the right to mount, so root where the system gives that to nobody else.
#
#     desktop/packaging/class-archive.sh <app folder> <installed path> <classes.jsa>
#
# Java takes the archive only with the very .jar files it was made from, at the path they had then. So the
# app stands at its installed path while the archive is made, in a view of the disk that only this script
# has: an OuiLearn that is installed here isn't touched. The files' dates are set to 0, which has Java leave
# them out of the comparison, since a package gives them new ones. Their names hold a checksum of what is in
# them, so another build's files don't pass for these.
set -euo pipefail

if [ "$1" != --inside ]; then
  installed=$2
  archive=$(realpath -m "$3")
  work=$(mktemp -d)
  trap 'rm -rf "$work"' EXIT
  cp -a "$1" "$work/app"
  find "$work/app" -name '*.jar' -exec touch -d @0 {} +
  cp "$0" "$work/script"
  # The disk as it is, but for the folder at the top of the installed path, which holds only the app.
  mkdir "$work/root"
  root=()
  [ "$(id -u)" = 0 ] || root=(--map-root-user)
  unshare --mount "${root[@]}" bash "$work/script" --inside "$work" "$installed"
  mkdir -p "$(dirname "$archive")"
  install -m 644 "$work/classes.jsa" "$archive"
  exit
fi

work=$2
installed=$3
if [ "${4:-}" != --there ]; then
  mount -t tmpfs tmpfs "$work/root"
  for entry in /*; do
    [ "$entry" != "/$(cut -d / -f 2 <<< "$installed")" ] || continue
    if [ -L "$entry" ]; then
      cp -P "$entry" "$work/root"
    elif [ -d "$entry" ]; then
      mkdir "$work/root$entry"
      mount --rbind "$entry" "$work/root$entry"
    fi
  done
  mkdir -p "$work/root$installed"
  mount --bind "$work/app" "$work/root$installed"
  exec chroot "$work/root" bash "$work/script" --inside "$work" "$installed" --there
fi
cd /

# Runs the app on a data folder of its own, with these Java options.
app() {
  env -u _JAVA_OPTIONS JAVA_TOOL_OPTIONS="-Douilearn.data=$work/data $*" HOME="$work" "$installed/bin/OuiLearn"
}

# The settings of someone who is past setup and hasn't seen the tour. It builds every tab behind its first
# cards, so nearly all of the app's classes are loaded without a click.
mkdir "$work/data"
printf '\n\x0f\n\tonboarded\x12\x02\x08\x01\n\x13\n\rtutorial_seen\x12\x02\x08\x00\n\x10\n\nmoved_seen\x12\x02\x08\x01' > "$work/data/settings.preferences_pb"

Xvfb -displayfd 3 -screen 0 1920x1080x24 3> "$work/display" 2> /dev/null & screen=$!
for _ in $(seq 100); do
  [ -s "$work/display" ] && break
  sleep 0.1
done
DISPLAY=:$(cat "$work/display")
export DISPLAY
app -XX:DumpLoadedClassList="$work/classes.lst" > "$work/app.log" 2>&1 & running=$!
# The app has settled once it loads nothing new for five seconds.
last=0
still=0
for _ in $(seq 90); do
  sleep 1
  size=$(stat -c %s "$work/classes.lst" 2> /dev/null || echo 0)
  if [ "$size" != 0 ] && [ "$size" = "$last" ]; then still=$((still + 1)); else still=0; fi
  last=$size
  [ "$still" -lt 5 ] || break
done
kill "$running" "$screen" || true
wait || true
count=$(wc -l < "$work/classes.lst")
[ "$count" -gt 14000 ] || { cat "$work/app.log"; echo "The app loaded only $count classes." >&2; exit 1; }

app -Xshare:dump -XX:SharedClassListFile="$work/classes.lst" -XX:SharedArchiveFile="$work/classes.jsa" > "$work/dump.log" 2>&1 ||
  { tail -n 40 "$work/dump.log"; exit 1; }
echo "$count lines in the class list, $(du -m "$work/classes.jsa" | cut -f1) MB of archive"
