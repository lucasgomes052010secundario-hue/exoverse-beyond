#!/bin/sh
# Compiles and tests the simulation core. Needs only a JDK 17+.
set -e
cd "$(dirname "$0")"
rm -rf build/core && mkdir -p build/core
javac --release 17 -Xlint:all -Werror -d build/core $(find core/src -name '*.java')
java -cp build/core dev.exoverse.core.CoreTests
