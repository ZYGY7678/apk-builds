#!/bin/bash
# usage: cc.sh outdir files...
out=$1; shift
mkdir -p $out
javac -encoding UTF-8 -source 8 -target 8 -nowarn -cp /home/claude/sdk/android19.jar -d $out "$@" 2>&1 | grep -v "^Note:\|warning: \[options\]\|^[0-9]* warning"