#!/bin/bash
set -eu
cd "$(dirname "$0")"
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
java com.sun.tools.javac.Main -d "$out" src/{Input,Engine}.java tests/Check.java
java -cp "$out" offline.kings.Check
