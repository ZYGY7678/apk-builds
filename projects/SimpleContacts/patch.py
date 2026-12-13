import re, io
base = "/tmp/proj/smali/com/simple/contacts/"

def rd(n): return open(base+n, encoding="utf-8").read()
def wr(n, s): open(base+n, "w", encoding="utf-8").write(s)
def sub1(s, old, new, label):
    c = s.count(old)
    assert c == 1, f"{label}: expected 1 match, got {c}"
    return s.replace(old, new)

# 1) Local provider -> system ContactsContract (URIs / authority)
OLD, NEW = "com.simple.contacts.provider", "com.android.contacts"
for n in ["LocalContacts.smali", "ContactImporter.smali", "EditContactActivity.smali", "OptionsMenu.smali"]:
    s = rd(n)
    assert OLD in s, n
    wr(n, s.replace(OLD, NEW))

# 2) Call log: restore real use_local flag logic (fresh key so stale flags are ignored)
s = rd("LocalCallLog.smali")
s = sub1(s, '''    const-string v1, "use_local"

    const/4 v2, 0x0

    invoke-interface {v0, v1, v2}, Landroid/content/SharedPreferences;->getBoolean(Ljava/lang/String;Z)Z
    :try_end_0
    .catch Ljava/lang/Throwable; {:try_start_0 .. :try_end_0} :catch_0

    move-result v0

    const/4 v0, 0x1

    :goto_0
    return v0

    :catch_0
    move-exception v0

    const/4 v0, 0x1

    goto :goto_0''', '''    const-string v1, "use_local2"

    const/4 v2, 0x0

    invoke-interface {v0, v1, v2}, Landroid/content/SharedPreferences;->getBoolean(Ljava/lang/String;Z)Z
    :try_end_0
    .catch Ljava/lang/Throwable; {:try_start_0 .. :try_end_0} :catch_0

    move-result v0

    :goto_0
    return v0

    :catch_0
    move-exception v0

    const/4 v0, 0x0

    goto :goto_0''', "useLocal")
s = sub1(s, '''    const-string v1, "use_local"

    const/4 v2, 0x1

    invoke-interface {v0, v1, v2}, Landroid/content/SharedPreferences$Editor;->putBoolean''',
            '''    const-string v1, "use_local2"

    const/4 v2, 0x1

    invoke-interface {v0, v1, v2}, Landroid/content/SharedPreferences$Editor;->putBoolean''', "setUseLocal")
wr("LocalCallLog.smali", s)

# 3) CallTracker$1.run(): write to the SYSTEM call log if the system did not log the call
s = rd("CallTracker$1.smali")
ADD = '''    iget-object v0, p0, Lcom/simple/contacts/CallTracker$1;->val$c:Landroid/content/Context;

    iget-object v1, p0, Lcom/simple/contacts/CallTracker$1;->val$number:Ljava/lang/String;

    iget v2, p0, Lcom/simple/contacts/CallTracker$1;->val$type:I

    iget-wide v3, p0, Lcom/simple/contacts/CallTracker$1;->val$date:J

    iget-wide v5, p0, Lcom/simple/contacts/CallTracker$1;->val$duration:J

    invoke-static/range {v0 .. v6}, Lcom/simple/contacts/LocalCallLog;->add(Landroid/content/Context;Ljava/lang/String;IJJ)V

'''
s = sub1(s, "    .prologue\n" + ADD + "    .line 125\n    const-wide/16 v0, 0x0\n",
            "    .prologue\n    .line 125\n    const-wide/16 v0, 0xbb8\n", "start")
s = sub1(s, "    move-result v0\n\n    goto :goto_1\n", "    move-result v0\n\n    if-nez v0, :goto_1\n", "ifnez")
s = sub1(s, '''    iget-object v0, p0, Lcom/simple/contacts/CallTracker$1;->val$c:Landroid/content/Context;

    iget-object v1, p0, Lcom/simple/contacts/CallTracker$1;->val$number:Ljava/lang/String;

    iget-wide v2, p0, Lcom/simple/contacts/CallTracker$1;->val$date:J

    invoke-static {v0, v1, v2, v3}, Lcom/simple/contacts/CallTracker;->access$000(Landroid/content/Context;Ljava/lang/String;J)Z

    move-result v0

    if-nez v0, :cond_0

    iget-object v0, p0, Lcom/simple/contacts/CallTracker$1;->val$c:Landroid/content/Context;

    invoke-static {v0}, Lcom/simple/contacts/LocalCallLog;->setUseLocal(Landroid/content/Context;)V
    :try_end_0''', "    :try_end_0", "verify-block")
s = sub1(s, "    :catch_0\n    move-exception v0\n\n", "    :catch_0\n    move-exception v0\n\n" + ADD, "catch")
wr("CallTracker$1.smali", s)

# 4) Manifest: drop the now-unused local contacts provider
m = open("/tmp/proj/AndroidManifest.xml", encoding="utf-8").read()
m2 = re.sub(r'\s*<provider android:authorities="com\.simple\.contacts\.provider"[^>]*/>', '', m)
assert m2 != m
open("/tmp/proj/AndroidManifest.xml", "w", encoding="utf-8").write(m2)
print("patched OK")