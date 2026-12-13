#!/bin/sh
# בניית האפליקציה מהפרויקט הזה.
# דרישות: java, apktool.jar (APKTOOL=נתיב), zipalign, apksigner (מ-Android build-tools)
set -e
APKTOOL=${APKTOOL:-apktool.jar}
java -jar "$APKTOOL" b -o out-unsigned.apk .
zipalign -f -p 4 out-unsigned.apk out-aligned.apk
apksigner sign --ks signing/contacts.keystore --ks-pass pass:contacts123 --key-pass pass:contacts123 --ks-key-alias contacts --out SimpleContacts.apk out-aligned.apk
rm -f out-unsigned.apk out-aligned.apk
echo "נוצר: SimpleContacts.apk"