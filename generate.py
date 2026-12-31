"""Run in project root with upstream files extracted in folder argv[1]."""
import sys,json,re,collections,pathlib
root=pathlib.Path(sys.argv[1])
def system(name):
    counts={}
    rules=collections.defaultdict(set)
    def span(b,c,v,last):
        return [(b,int(c),i) for i in range(int(v),int(last or v)+1)]
    for line in open(name+'.vrs.txt',encoding='utf-8-sig'):
        line=line.split('#')[0].strip()
        if not line: continue
        if '=' in line:
            if line[:3] not in list(counts)[:66]:continue
            a,b=[span(*re.fullmatch(r'(\w+)\s+(\d+):(\d+)(?:-(\d+))?',s.strip()).groups()) for s in line.split('=')]
            if len(a)!=len(b):
                assert min(len(a),len(b))==1
                for x in a: rules[x].update(b)
                continue
            for x,y in zip(a,b):rules[x].add(y)
        elif re.match(r'\w{3} 1:',line):
            counts[line[:3]]={int(c):int(v) for c,v in re.findall(r'(\d+):(\d+)',line)}
    return counts,rules
rs,r=system('rsc')
es,e=system('eng')
codes=list(rs)[:66]
kj=root/'Bible-kjv-master'
names=json.load(open(kj/'Books.json'))
ru={x['name']:x for x in json.load(open(root/'RusSynodal.json'))['books']}
def corpus(eng):
    out={}
    for code,n in zip(codes,names):
        b=json.load(open(kj/(n.replace(' ','')+'.json'))) if eng else ru[n.replace('1 ','I ').replace('2 ','II ').replace('3 ','III ').replace('Revelation','Revelation of John')]
        for c in b['chapters']:
            for v in c['verses']:
                key=code,int(c['chapter']),int(v['verse'])
                assert key not in out
                out[key]=' '.join(v['text'].split())
    return out
R,K=corpus(False),corpus(True)
print(len(R),len(K))
def unexpected(data,counts):
    actual=collections.Counter(k[:2] for k in data)
    bad={k for k,n in actual.items() if counts[k[0]].get(k[1])!=n}
    print(len(bad),sorted(bad)[:40])
    return bad
bad=unexpected(R,rs)
badK=unexpected(K,es)
def inverse(data,rules):
    inv=collections.defaultdict(set)
    for k in data:
        for i in rules.get(k,[k]):inv[i].add(k)
    return inv
ri,ei=inverse(R,r),inverse(K,e)
def label(k):return '%s %d:%d'%k
with open('assets/rst.tsv','w') as f,open('assets/map.tsv','w') as m:
    for k,t in R.items():
        print(label(k),t,sep='\t',file=f)
        ids={i for i in r.get(k,[k]) if i[2]}
        dest=set().union(*(ei[i] for i in ids))
        if k[:2] in bad or len(dest)!=1 or any(len(ri[i])!=1 for i in ids):continue
        d=dest.pop()
        # In these snapshots 3 John 1:1-13 align. KJV 1:14 combines RST 1:14-15.
        reviewed = k == d and k[:2] == ('3JN',1) and 1 <= k[2] <= 13
        if (d[:2] in badK and not reviewed) or ids!=e.get(d,{d}) or not t or not K[d]:continue
        print(label(k),label(d),sep='\t',file=m)
with open('assets/kjv.tsv','w') as f:
    for k,t in K.items():print(label(k),names[codes.index(k[0])].replace('Psalms','Psalm')+' '+label(k).split()[1],t,sep='\t',file=f)
