#!/bin/sh
cd "$(dirname "$0")"
mkdir -p out
javac -d out $(find src -name "*.java") || exit 1
if [ "$1" = "test" ]; then
    java -cp out foodrescue.test.TestRunner
elif [ "$1" = "console" ]; then
    java -cp out foodrescue.ui.ConsoleApp
else
    java -cp out foodrescue.ui.WebApp
fi
