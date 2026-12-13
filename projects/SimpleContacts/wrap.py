import re,sys,os
BASE='patched/smali/com/simple/contacts/'
def parse_params(d):
    out=[];i=0
    while i<len(d):
        c=d[i]
        if c in 'ZBSCIF': out.append(c);i+=1
        elif c in 'JD': out.append(c);i+=1
        elif c=='L': j=d.index(';',i);out.append(d[i:j+1]);i=j+1
        elif c=='[':
            j=i
            while d[j]=='[': j+=1
            if d[j]=='L': j=d.index(';',j)
            out.append(d[i:j+1]);i=j+1
        else: raise Exception(d)
    return out
def wrap(cls,name,desc,default=None):
    path=BASE+cls+'.smali'
    s=open(path).read()
    clsname='Lcom/simple/contacts/'+cls+';'
    pat=re.compile(r'^\.method ([^\n]*?)'+re.escape(name)+r'\('+re.escape(desc.split(')')[0][1:])+r'\)'+re.escape(desc.split(')')[1])+r'$',re.M)
    m=pat.search(s)
    if not m:
        print('MISSING',cls,name,desc);return
    mods=m.group(1)
    ret=desc.split(')')[1]
    params=parse_params(desc.split(')')[0][1:])
    static=' static ' in (' '+mods)
    private=' private ' in (' '+mods)
    regs=[]
    n=0
    if not static: regs.append('p0');n=1
    for p in params:
        regs.append('p%d'%n); n+=2 if p in 'JD' else 1
    assert len(regs)<=5, (cls,name)
    # rename original
    start=m.start(); 
    newname=name+'$safe'
    s=s[:m.start()]+'.method '+mods.replace('synthetic ','')+newname+'('+desc.split(')')[0][1:]+')'+ret+s[m.end():]
    inv='invoke-static' if static else ('invoke-direct' if private else 'invoke-virtual')
    call='%s {%s}, %s->%s(%s)%s'%(inv,', '.join(regs),clsname,newname,desc.split(')')[0][1:],ret)
    body='.method '+mods+name+'('+desc.split(')')[0][1:]+')'+ret+'\n    .locals 2\n\n    :try_start_w\n    '+call+'\n'
    if ret=='V':
        body+='    :try_end_w\n    .catch Ljava/lang/Throwable; {:try_start_w .. :try_end_w} :catch_w\n    return-void\n    :catch_w\n    move-exception v1\n    return-void\n'
    else:
        body+='    move-result v0\n    :try_end_w\n    .catch Ljava/lang/Throwable; {:try_start_w .. :try_end_w} :catch_w\n    return v0\n    :catch_w\n    move-exception v1\n    const/4 v0, 0x%x\n    return v0\n'%(default or 0)
    body+='.end method\n\n'
    # insert wrapper before renamed method
    idx=s.index('.method '+mods.replace('synthetic ','')+newname)
    s=s[:idx]+body+s[idx:]
    open(path,'w').write(s)
    print('wrapped',cls,name)
W=[
('CallStateReceiver','onReceive','(Landroid/content/Context;Landroid/content/Intent;)V'),
('CallTracker','onReceive','(Landroid/content/Context;Landroid/content/Intent;)V'),
('CallGuardService','onStartCommand','(Landroid/content/Intent;II)I',2),
('CallGuardService','launch','()V'),
('CallGuardService','ourScreenOnTop','()Z'),
('CallGuardService','onCreate','()V'),
('CallGuardService$1','run','()V'),
('CallRecordService','onStartCommand','(Landroid/content/Intent;II)I',2),
('CallRecordService','onDestroy','()V'),
('CallActivity','onCreate','(Landroid/os/Bundle;)V'),
('CallActivity','dial','()V'),
('CallActivity','onPause','()V'),
('CallActivity$1','run','()V'),
('InCallActivity','onCreate','(Landroid/os/Bundle;)V'),
('InCallActivity','onResume','()V'),
('InCallActivity','onNewIntent','(Landroid/content/Intent;)V'),
('InCallActivity','onDestroy','()V'),
('InCallActivity','applyIntent','(Landroid/content/Intent;)V'),
('InCallActivity','applyStyle','()V'),
('InCallActivity','showIdentity','()V'),
('InCallActivity','showRinging','(Z)V'),
('InCallActivity','handleState','(I)V'),
('InCallActivity','endScreen','()V'),
('InCallActivity','updateDisplay','()V'),
('InCallActivity','playIntro','()V'),
('InCallActivity','hangUp','()V'),
('InCallActivity','watchCheck','()V'),
('InCallActivity','watchTick','()V'),
('InCallActivity$1','run','()V'),
('InCallActivity$Watch','run','()V'),
('InCallActivity$9','onCallStateChanged','(ILjava/lang/String;)V'),
('InCallActivity$10','run','()V'),
('InCallActivity$11','run','()V'),
('InCallActivity$11$1','run','()V'),
('InCallActivity$13','run','()V'),
]
for w in W: wrap(*w)
for i in range(2,9):
    wrap('InCallActivity$%d'%i,'onClick','(Landroid/view/View;)V') if os.path.exists(BASE+'InCallActivity$%d.smali'%i) else None

print('--- round 2')
wrap('AvatarIcons$IconDrawable','onBoundsChange','(Landroid/graphics/Rect;)V')
wrap('AvatarIcons$IconDrawable','draw','(Landroid/graphics/Canvas;)V')
wrap('AvatarIcons','apply','(Landroid/widget/TextView;Ljava/lang/String;IZ)Z')
wrap('Avatar','bind','(Landroid/widget/TextView;Ljava/lang/String;Ljava/lang/String;I)V')
wrap('Avatar','bind','(Landroid/widget/TextView;Ljava/lang/String;Ljava/lang/String;IZ)V')
wrap('InCallActivity','onKeyDown','(ILandroid/view/KeyEvent;)Z')