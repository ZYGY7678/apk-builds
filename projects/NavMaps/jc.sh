#!/bin/bash
# syntax check: parse errors only matter; symbol errors are expected (no android.jar)
cd /home/claude/navmaps/app/src/main/java
mkdir -p /tmp/jout
java -m jdk.compiler/com.sun.tools.javac.Main -proc:none -Xmaxerrs 2000 -d /tmp/jout $(find . -name "*.java") 2>&1 | grep -E "error:" | grep -v "cannot find symbol\|does not exist\|static import only" | head -${1:-40}
echo "--- done"