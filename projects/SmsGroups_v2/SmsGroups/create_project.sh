#!/bin/bash
# Create full Android project structure

BASE="/home/claude/SmsGroups/app"
PKG="com/chayasimchi/smsgroups"
MAIN="$BASE/src/main"
JAVA="$MAIN/java/$PKG"
RES="$MAIN/res"

mkdir -p $JAVA/{activities,adapters,models,receivers,utils}
mkdir -p $RES/{layout,drawable,values,values-night,menu,xml,raw,mipmap-hdpi,mipmap-mdpi,mipmap-xhdpi,mipmap-xxhdpi,mipmap-xxxhdpi}
mkdir -p /home/claude/SmsGroups/gradle/wrapper

echo "Directories created"