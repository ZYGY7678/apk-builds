set -e
cd /home/claude
rm -rf patched && cp -r smali_out patched
sed -i "s#BASE='patched/smali/com/simple/contacts/'#BASE='patched/smali/com/simple/contacts/'#" wrap2.py
python3 wrap2.py | grep -c wrapped
D=patched/smali/com/simple/contacts
rm -f $D/CallGuardService.smali "$D/CallGuardService\$1.smali"
cp jb2/smali_new/com/simple/contacts/*.smali $D/
python3 - <<'PY'
p='patched/smali/com/simple/contacts/SettingsActivity.smali'
s=open(p).read()
old='    invoke-static {v0, v6}, Lcom/simple/contacts/CallRecording;->addRows(Landroid/app/Activity;Landroid/widget/LinearLayout;)V\n'
assert s.count(old)==1
add=''.join('\n    invoke-static {v0, v6}, Lcom/simple/contacts/%s;->addRows(Landroid/app/Activity;Landroid/widget/LinearLayout;)V\n'%c for c in ('StockContacts','DiagRows'))
open(p,'w').write(s.replace(old,old+add))
PY
sed -i 's#<application android:allowBackup#<application android:name="com.simple.contacts.SafeApp" android:allowBackup#' patched/AndroidManifest.xml
java -jar apktool.jar b patched -o patched4.apk 2>&1 | tail -1
cp patched4.apk SimpleContacts-hardened-unsigned.apk && rm -rf signed
java -jar uber.jar -a SimpleContacts-hardened-unsigned.apk --ks ks.jks --ksAlias contacts --ksPass android --ksKeyPass android --allowResign -o signed 2>&1 | grep -E "verified|rror"
cp signed/*aligned-signed.apk /mnt/user-data/outputs/SimpleContacts-hardened.apk