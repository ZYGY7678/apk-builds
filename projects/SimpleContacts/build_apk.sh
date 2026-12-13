#!/bin/bash
set -e
P=/home/claude/proj/SimpleContacts
B=/home/claude/apkb
rm -rf $B/src $B/res $B/cls $B/gen $B/*.apk $B/*.ap_ $B/classes.dex
mkdir -p $B/cls $B/gen
cp -r $P/app/src/main/java $B/src
cp -r $P/app/src/main/res $B/res
sed -i 's/androidx.viewpager.widget.PagerAdapter/android.support.v4.view.PagerAdapter/;s/androidx.viewpager.widget.ViewPager/android.support.v4.view.ViewPager/;s/pager.addOnPageChangeListener/pager.setOnPageChangeListener/' $B/src/com/simple/contacts/DialerActivity.java
sed -i 's/CallLog\.Calls\.VOICEMAIL_TYPE/4/' $B/src/com/simple/contacts/CallLogAdapter.java
sed -i 's/androidx.viewpager.widget.ViewPager/android.support.v4.view.ViewPager/' $B/res/layout/activity_dialer.xml
sed 's#<manifest #<manifest package="com.simple.contacts" #' $P/app/src/main/AndroidManifest.xml | sed 's#<application#<uses-sdk android:minSdkVersion="19" android:targetSdkVersion="19" />\n    <application#' > $B/AndroidManifest.xml
cd $B
aapt package -f -m -J gen -M AndroidManifest.xml -S res -I ../sdk/android19.jar -F app.ap_
javac -nowarn -encoding UTF-8 -source 8 -target 8 -bootclasspath ../sdk/android19.jar -cp ../sdk/support-v4.jar -d cls $(find gen src -name '*.java') 2>&1 | grep -v "\[options\]\|^[0-9]* warning" || true
ls cls/com/simple/contacts/SettingsActivity.class cls/com/simple/contacts/EditContactActivity.class >/dev/null
dalvik-exchange --dex --output=classes.dex cls ../sdk/support-v4.jar
cp app.ap_ unsigned.apk && zip -q -j unsigned.apk classes.dex
zipalign -f 4 unsigned.apk aligned.apk
apksigner sign --ks debug.keystore --ks-pass pass:android --key-pass pass:android --min-sdk-version 19 --out SimpleContacts-debug.apk aligned.apk
apksigner verify SimpleContacts-debug.apk && echo BUILD-OK