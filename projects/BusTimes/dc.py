import re,sys
# mini pseudo-decompiler over javap -c -constants output
def parse_desc_args(d):
    m=re.match(r'\((.*)\)(.*)',d); a=m.group(1); r=m.group(2)
    args=[];i=0
    while i<len(a):
        c=a[i]; s=i
        while a[i]=='[': i+=1
        if a[i]=='L': i=a.index(';',i)
        i+=1; args.append(a[s:i])
    return args,r
def jn(c): return c.replace('/','.').split('.')[-1]
def run(path):
    lines=open(path).read().split('\n')
    out=[];i=0
    cur=None
    while i<len(lines):
        L=lines[i]
        mm=re.match(r'^  (?!Code)(?!descriptor)(?!Exception)(.*\))( throws .*)?;$',L)
        if mm and not L.startswith('   '):
            sig=mm.group(1); out.append('\n'+sig+' {')
            # find descriptor
            desc=lines[i+1].split('descriptor: ')[1] if 'descriptor:' in lines[i+1] else None
            static=' static ' in (' '+sig)
            i+=2
            if i<len(lines) and lines[i].strip()=='Code:':
                i+=1; code=[]
                while i<len(lines) and re.match(r'^\s+\d+: ',lines[i]):
                    code.append(lines[i]); i+=1
                exc=[]
                if i<len(lines) and 'Exception table' in lines[i]:
                    i+=2
                    while i<len(lines) and re.match(r'^\s+\d+\s+\d+\s+\d+',lines[i]):
                        exc.append(lines[i].split()); i+=1
                out.extend(conv(code,desc,static,exc))
            out.append('}')
            continue
        i+=1
    return '\n'.join(out)
def conv(code,desc,static,exc):
    ins=[]
    for l in code:
        m=re.match(r'^\s+(\d+): (\S+)\s*(.*)$',l)
        pc=int(m.group(1)); op=m.group(2); rest=m.group(3)
        cm=''
        if '//' in rest: rest,cm=rest.split('//',1); cm=cm.strip()
        ins.append((pc,op,rest.strip().rstrip(',').strip(),cm))
    targets=set()
    for pc,op,r,c in ins:
        if op.startswith('if') or op in('goto',):
            targets.add(int(r.split()[0]))
        if op in('tableswitch','lookupswitch'): pass
    for e in exc: targets.add(int(e[2]))
    args,_=parse_desc_args(desc)
    names={}
    slot=0
    if not static: names[0]='this'; slot=1
    for k,a in enumerate(args):
        names[slot]='a%d'%(k+1); slot+= 2 if a in('J','D') else 1
    def ln(n): return names.get(n,'l%d'%n)
    st=[];res=[];snap={};tmp=[0]
    unreachable=False
    def emit(s): res.append('    '+s)
    def pop(): return st.pop() if st else '?'
    ci=0
    # switch parsing
    idx=0
    while idx<len(ins):
        pc,op,r,c=ins[idx]; idx+=1
        if pc in targets:
            if unreachable and pc in snap: st[:]=snap[pc]
            res.append('  L%d:'%pc); unreachable=False
        for e in exc:
            if int(e[0])==pc: emit('// try start (handler L%s, %s)'%(e[2],e[3] if len(e)>3 else ''))
        if op in('nop',): continue
        if op.startswith('aload') or op.startswith('iload') or op.startswith('lload') or op.startswith('fload') or op.startswith('dload'):
            n=int(op.split('_')[1]) if '_' in op else int(r); st.append(ln(n)); continue
        if re.match(r'[ailfd]store',op):
            n=int(op.split('_')[1]) if '_' in op else int(r); v=pop(); emit('%s = %s;'%(ln(n),v)); continue
        if op=='aconst_null': st.append('null'); continue
        if op.startswith('iconst'): st.append(op.split('_')[1].replace('m1','-1')); continue
        if op.startswith('lconst') or op.startswith('dconst') or op.startswith('fconst'): st.append(op.split('_')[1]); continue
        if op in('bipush','sipush'): st.append(r); continue
        if op in('ldc','ldc_w','ldc2_w'):
            m=re.match(r'(String|int|long|float|double|class)\s*(.*)',c)
            if m:
                k,v=m.group(1),m.group(2)
                if k=='String': st.append('"%s"'%v)
                else: st.append(v)
            else: st.append(c)
            continue
        if op in('iadd','ladd','isub','lsub','imul','lmul','idiv','ldiv','irem','lrem','ishl','lshl','ishr','lshr','iushr','lushr','iand','land','ior','lor','ixor','lxor'):
            sym={'add':'+','sub':'-','mul':'*','div':'/','rem':'%','shl':'<<','shr':'>>','ushr':'>>>','and':'&','or':'|','xor':'^'}[op[1:]]
            b=pop();a=pop(); st.append('(%s %s %s)'%(a,sym,b)); continue
        if op in('ineg','lneg'): a=pop(); st.append('(-%s)'%a); continue
        if op in('i2l','i2f','i2d','l2d','f2d','d2f'): continue
        if op=='l2i': continue
        if op=='i2b': a=pop(); st.append('(byte)%s'%a); continue
        if op=='i2c': a=pop(); st.append('(char)%s'%a); continue
        if op=='i2s': a=pop(); st.append('(short)%s'%a); continue
        if op=='iinc':
            n,cst=r.split(); emit('%s += %s;'%(ln(int(n)),cst)); continue
        if re.match(r'[ailfdbcs]aload',op) :
            i_=pop();a=pop(); st.append('%s[%s]'%(a,i_)); continue
        if re.match(r'[ailfdbcs]astore',op):
            v=pop();i_=pop();a=pop(); emit('%s[%s] = %s;'%(a,i_,v)); continue
        if op=='arraylength': a=pop(); st.append('%s.length'%a); continue
        if op=='pop': v=pop(); 
        if op=='pop':
            if '(' in v: emit(v+';')
            continue
        if op=='pop2':
            v=pop(); 
            if '(' in v: emit(v+';')
            continue
        if op=='dup':
            v=pop()
            if re.match(r'^[\w."]+$',v): st.append(v);st.append(v)
            else:
                t='t%d'%tmp[0];tmp[0]+=1; emit('%s = %s;'%(t,v)); st.append(t);st.append(t)
            continue
        if op=='dup_x1':
            a=pop();b=pop(); st+= [a,b,a]; continue
        if op=='dup_x2':
            a=pop();b=pop();c2=pop(); st+=[a,c2,b,a]; continue
        if op=='dup2':
            a=pop()
            if st and re.match(r'^[\w."\[\]]+$',a):
                b=pop(); st+=[b,a,b,a]
            else:
                t='t%d'%tmp[0];tmp[0]+=1; emit('%s = %s;'%(t,a)); st+=[t,t]
            continue
        if op=='swap': a=pop();b=pop(); st+=[a,b]; continue
        if op=='getstatic':
            m=re.match(r'Field (\S+?):',c); st.append((jn(c.split(':')[0].split()[1]) if m is None else m.group(1))); 
            cc=c.split()[1].split(':')[0]; st[-1]=cc.replace('/','.'); continue
        if op=='putstatic':
            v=pop(); cc=c.split()[1].split(':')[0]; emit('%s = %s;'%(cc,v)); continue
        if op=='getfield':
            o=pop(); f=c.split()[1].split(':')[0].split('.')[-1]; st.append('%s.%s'%(o,f)); continue
        if op=='putfield':
            v=pop();o=pop(); f=c.split()[1].split(':')[0].split('.')[-1]; emit('%s.%s = %s;'%(o,f,v)); continue
        if op.startswith('invoke'):
            m=re.match(r'(?:Interface)?Method (\S+?)\.?"?(<init>|[\w$]+)"?:(\(.*)',c)
            if not m:
                m2=re.match(r'(?:Interface)?Method "?(<init>|[\w$]+)"?:(\(.*)',c)
                cls=None; name=m2.group(1); d=m2.group(2)
            else:
                cls=m.group(1);name=m.group(2);d=m.group(3)
            a_,ret=parse_desc_args(d)
            av=[pop() for _ in a_][::-1]
            if op=='invokestatic':
                call='%s.%s(%s)'%(jn(cls) if cls else 'this',name,', '.join(av))
            else:
                o=pop()
                if name=='<init>':
                    if st and st[-1]==o and o.startswith('new '):
                        st.pop(); st.append('new %s(%s)'%(o[4:],', '.join(av))); continue
                    call='%s.<init>(%s)'%(o,', '.join(av))
                else: call='%s.%s(%s)'%(o,name,', '.join(av))
            if ret=='V': emit(call+';')
            else: st.append(call)
            continue
        if op=='new': st.append('new '+jn(c.replace('class ','').strip('"'))); continue
        if op=='newarray': n=pop(); st.append('new %s[%s]'%(r,n)); continue
        if op=='anewarray': n=pop(); st.append('new %s[%s]'%(jn(c.replace('class ','').strip('"')),n)); continue
        if op=='checkcast': 
            a=pop(); st.append('(%s)%s'%(jn(c.replace('class ','').strip('"')),a)); continue
        if op=='instanceof':
            a=pop(); st.append('(%s instanceof %s)'%(a,jn(c.replace('class ','').strip('"')))); continue
        if op in('lcmp','fcmpl','fcmpg','dcmpl','dcmpg'):
            b=pop();a=pop(); st.append('cmp(%s,%s)'%(a,b)); continue
        if op.startswith('if'):
            tgt=int(r.split()[0])
            if op.startswith('if_icmp') or op.startswith('if_acmp'):
                b=pop();a=pop(); o={'eq':'==','ne':'!=','lt':'<','ge':'>=','gt':'>','le':'<='}[op[-2:]]
                cond='%s %s %s'%(a,o,b)
            elif op in('ifnull','ifnonnull'):
                a=pop(); cond='%s %s null'%(a,'==' if op=='ifnull' else '!=')
            else:
                a=pop(); o={'eq':'==','ne':'!=','lt':'<','ge':'>=','gt':'>','le':'<='}[op[-2:]]
                m=re.match(r'cmp\((.*),(.*)\)$',a)
                cond='%s %s 0'%(a,o) if not m else '%s %s %s'%(m.group(1),o,m.group(2))
            snap[tgt]=list(st); emit('if (%s) goto L%d;'%(cond,tgt)); continue
        if op=='goto':
            tgt=int(r.split()[0]); snap[tgt]=list(st); emit('goto L%d;'%tgt); unreachable=True; continue
        if op in('ireturn','areturn','lreturn','freturn','dreturn'):
            emit('return %s;'%pop()); unreachable=True; continue
        if op=='return': emit('return;'); unreachable=True; continue
        if op=='athrow': emit('throw %s;'%pop()); unreachable=True; continue
        if op in('tableswitch','lookupswitch'):
            v=pop(); emit('switch(%s) {'%v)
            while True:
                pc2,op2,r2,c2=ins[idx]
                if op2=='}' : break
                break
            # javap prints switch body on following lines; our regex fails there
            emit('  <switch table>'); continue
        if op in('monitorenter','monitorexit'): pop(); emit('// '+op); continue
        emit('// UNHANDLED %s %s %s'%(op,r,c))
    return res
if __name__=='__main__':
    print(run(sys.argv[1]))