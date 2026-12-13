#!/bin/sh
# Compiles the framework and all players into the directory out.
set -e
rm -rf out
javac -Xlint:all -d out $(find src -name '*.java')
cp src/plbadugi/players/tt.gz out/plbadugi/players/
