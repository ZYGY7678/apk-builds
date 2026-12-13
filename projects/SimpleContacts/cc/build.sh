#!/bin/sh
cd /home/claude/work
find proj/app/src/main/java -name '*.java' > cc/files.txt; echo /tmp/R.java >> cc/files.txt
find jadx_out/sources/androidx -name '*.java' | grep -v AutoSizeableTextView >> cc/files.txt
rm -rf cc/out; mkdir -p cc/out
java -Dfile.encoding=UTF-8 -m jdk.compiler/com.sun.tools.javac.Main -encoding UTF-8 -nowarn -proc:none -source 8 -target 8 -Xmaxerrs 1000 -cp /home/claude/android-28.jar -d cc/out @cc/files.txt > cc/err.txt 2>&1
echo "app errors:"; grep -A3 "proj/app.*error:" cc/err.txt | sed 's/.*main\/java\/com\/simple\/contacts\///'