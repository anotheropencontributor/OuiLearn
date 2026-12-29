#!/usr/bin/env bash
# Copyright (C) 2026 Adil Amarsi
# SPDX-License-Identifier: GPL-3.0-only
#
# This file is part of OuiLearn, free software under the GNU General Public License version 3,
# with no warranty (see LICENSE). Keep this notice in every copy (GPL section 7(b)).
#
# Text and data mining rights are reserved under Article 4(3) of EU Directive 2019/790, except as
# the GPL allows.

# Starts an installed OuiLearn for Linux, and fails unless it opens its database, with Java's classes from the
# class archive and SQLite's library from the app's own files. Without them the app starts all the same, only
# slower, so nobody would notice.
#
#     desktop/packaging/check-start.sh <command that starts the app>
#
# Without a display the app ends once the database is open, which is enough here.
set -euo pipefail

work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
# With no temporary folder, an unpacked SQLite could only go into the data folder.
export JAVA_TOOL_OPTIONS="-Douilearn.data=$work/data -Djava.io.tmpdir=$work/none -Xlog:class+load:file=$work/classes.txt"
unset _JAVA_OPTIONS
timeout 20 "$@" < /dev/null > "$work/app.log" 2>&1 || true

failed() {
  cat "$work/app.log"
  echo "::error::$1"
  exit 1
}
[ -s "$work/data/ouilearn.db" ] || failed "OuiLearn didn't open its database"
[ ! -e "$work/data/libsqliteJni.so" ] || failed "SQLite's library was unpacked, not taken from the app"
grep -q 'app\.ouilearn\.desktop\.MainKt source: shared objects file' "$work/classes.txt" || failed "Java didn't take the class archive"
echo "$(grep -c 'source: shared objects file' "$work/classes.txt") classes came from the archive, $(grep -c 'source: file:' "$work/classes.txt" || true) from the .jar files"
