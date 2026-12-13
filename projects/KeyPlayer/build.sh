#!/bin/sh
cd /home/claude/KeyPlayer
rm -rf /tmp/out && mkdir -p /tmp/out
java -m jdk.compiler/com.sun.tools.javac.Main -nowarn -source 8 -target 8 -encoding UTF-8 -cp /tmp/android33.jar -d /tmp/out $(find app/src/main/java -name '*.java') /tmp/stub/com/keyplayer/app/R.java 2>&1 | grep -v "^Picked up\|warning:\|^Note:"
echo "classes: $(find /tmp/out -name '*.class' | wc -l)"