#!/bin/sh
set -eu
cd "$(dirname "$0")"
mkdir -p out
javac --release 17 -Xlint:all -d out src/lms/*.java test/lms/*.java
java -cp out lms.LibrarySystemTest
