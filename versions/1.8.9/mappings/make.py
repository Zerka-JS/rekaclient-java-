# make.py <clone of Legacy-Fabric/yarn> <mappings/1.8.9.tiny of Legacy-Fabric/Legacy-Intermediaries>
import os,sys
from collections import deque
D=sys.argv[1]+'/mappings/'
nxt={}
for f in os.listdir(D):
    if '#' in f: a,b=f[:-9].split('#'); nxt.setdefault(a,[]).append(b)
q=deque([['18w43a']]); path=None; seen=set()
while q:
    p=q.popleft()
    if p[-1]=='1.8.9': path=p; break
    for b in nxt.get(p[-1],[]):
        if b not in seen: seen.add(b); q.append(p+[b])
print(len(path),path[-4:])
class N(dict): name=''
root=N()
def lines(f): return [l.rstrip('\n').split('\t') for l in open(D+f,encoding='utf-8')][1:]
def walk(f,diff):
    stack=[root]
    for l in lines(f):
        d=0
        while l[d]=='': d+=1
        k=l[d]; r=l[d+1:]
        if k=='c' and d>0: continue # a comment
        key={'c':lambda:('c',r[0]),'m':lambda:('m',r[0],r[1]),'f':lambda:('f',r[0],r[1]),'p':lambda:('p',r[0]),'v':lambda:('v',)+tuple(r[:3])}[k]()
        rest=r[len(key)-1:]
        if k in 'pv' : rest=r[len(key)-1+(0):]
        parent=stack[d]; node=parent.get(key)
        if node is None: node=N(); parent[key]=node
        if k in 'cmf':
            if diff:
                o,n=(rest+['',''])[:2]
                if o!=n:
                    if o and node.name.split('$')[-1]!=o.split('$')[-1]: bad.append((f,key,node.name,o))
                    node.name=n
            else: node.name=rest[0] if rest else ''
        stack[d+1:]=[node]
bad=[]
walk('18w43a.tiny',False)
for a,b in zip(path,path[1:]): walk(f'{a}#{b}.tinydiff',True)
print('conflicts',len(bad),bad[:3])
inter=[l.rstrip('\n').split('\t') for l in open(sys.argv[2],encoding='utf-8')]
out=['tiny\t2\t0\tofficial\tintermediary\tnamed']; ip=['tiny\t2\t0\tofficial\tintermediary']
cls={}
if inter[0][0]=='v1': 
    cl=[l for l in inter if l[0]=='CLASS']; mem={}
    for l in inter[1:]:
        if l[0] in('FIELD','METHOD'): mem.setdefault(l[1],[]).append((l[0][0].lower(),l[2],l[3],l[4]))
    classes=[(l[1],l[2],mem.get(l[1],[])) for l in cl]
else:
    classes=[]
    for l in inter[1:]:
        if l[0]=='c': classes.append((l[1],l[2],[]))
        elif l[0]=='' and l[1] in 'mf' and l[1]: classes[-1][2].append((l[1],l[2],l[3],l[4]))
o2i={o:i for o,i,_ in classes}
import re
def di(d): return re.sub(r'L([^;]+);',lambda m:'L'+o2i.get(m[1],m[1])+';',d)
nc=nm=tot=0
def named(i):
    n=root.get(('c',i)); 
    return n.name if n is not None and n.name else None
full={}
for o,i,_ in classes:
    n=named(i)
    if n and '$' in i: n=n.split('/')[-1] if '/' in n and '$' not in n else n
    if '$' in i:
        outer,inner=i.rsplit('$',1); fo=full.get(outer,outer); n=fo+'$'+((n.split('$')[-1].split('/')[-1]) if n else inner)
    full[i]=n or i
for o,i,ms in classes:
    n=full[i]; nc+=n!=i
    out.append(f'c\t{o}\t{i}\t{n}'); ip.append(f'c\t{o}\t{i}'); c=root.get(('c',i),{})
    for k,d,mo,mi in ms:
        e=c.get((k,di(d),mi)); nn=e.name if e is not None and e.name else mi; tot+=1; nm+=nn!=mi
        out.append(f'\t{k}\t{d}\t{mo}\t{mi}\t{nn}'); ip.append(f'\t{k}\t{d}\t{mo}\t{mi}')
print('classes',len(classes),nc,'members',tot,nm)
import zipfile
for f,t in (('yarn-1.8.9.jar',out),('intermediary-1.8.9.jar',ip)):
    with zipfile.ZipFile(f,'w',zipfile.ZIP_DEFLATED) as z: z.writestr(zipfile.ZipInfo('mappings/mappings.tiny'),'\n'.join(t)+'\n',zipfile.ZIP_DEFLATED)
