#!/bin/sh
set -eu
cd "$(dirname "$0")"
mkdir -p build
javac --release 17 -d build src/main/java/*.java src/test/java/*.java
java -cp build ExternalSortTest
