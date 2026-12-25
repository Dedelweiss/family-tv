"""Asks Wikimedia Commons, without an account, which free photos were taken where (data/photos.jsonl).

  python3 -I tools/geo/harvest.py

The well-known places of sites.txt first, then the whole world square by square. One search every six seconds, as
Commons asks; it can be stopped at any time and goes on where it was. data/ needs ne_50m_admin_0_countries.json.
"""
import pathlib,urllib.request,urllib.parse,json,time,math,os,re
UA={'User-Agent':'photo-game-builder/1.0'}
HERE=pathlib.Path(__file__).parent; os.chdir(HERE/'data')
OUT='photos.jsonl'; DONE='done.txt'
done=set(open(DONE).read().split('\n')) if os.path.exists(DONE) else set()
C=json.load(open('ne_50m_admin_0_countries.json'))['features']
def rings(g): return [r for p in ([g['coordinates']] if g['type']=='Polygon' else g['coordinates']) for r in p[:1]]
def inside(lon,lat,rs):
    n=False
    for r in rs:
        for a,b in zip(r,r[1:]):
            if (a[1]>lat)!=(b[1]>lat) and lon<(b[0]-a[0])*(lat-a[1])/(b[1]-a[1])+a[0]: n=not n
    return n
jobs=[]
def grid(rs,step,r,q,tag):
    lats=[p[1] for x in rs for p in x]; la=math.floor(min(lats)/step)*step+step/2
    while la<max(lats):
        k=step/max(.2,math.cos(math.radians(la))); lo=-180+k/2
        while lo<180:
            if inside(lo,la,rs): jobs.append((tag,la,lo,r,q))
            lo+=k
        la+=step
for f in C:
    p=f['properties']; iso=p['ISO_A2_EH']; rs=rings(f['geometry'])
    if iso=='AQ': continue
    for q in ('Q',''):
        jobs.append((iso,p['LABEL_Y'],p['LABEL_X'],150 if q else 120,q))
    n0=len(jobs)
    if iso=='FR':
        eu=[r for r in rs if r[0][1]>40]; grid(eu,1.25,90,'Q','FR'); grid(eu,2.5,150,'','FR')
    elif p['POP_EST']>2e6 or max(len(r) for r in rs)>150:
        grid(rs,8 if p['CONTINENT']!='Europe' else 5,350 if p['CONTINENT']!='Europe' else 220,'Q',iso)
        if p['CONTINENT'] in('Africa','South America','Asia'): grid(rs,14,450,'',iso)
import random; random.Random(3).shuffle(jobs); jobs.sort(key=lambda j:j[4]!='Q')
sites=[l.split('|') for l in (HERE/'sites.txt').read_text().splitlines() if l and l[0]!='#']
jobs=[('*'+n,float(la),float(lo),int(r),'Q') for n,la,lo,r in sites]+jobs
print(len(jobs),flush=True)
out=open(OUT,'a'); dn=open(DONE,'a')
for j in jobs:
    key='%s %.2f %.2f %d %s'%j
    if key in done: continue
    t0=time.time(); tag,la,lo,r,q=j
    s=f'filetype:bitmap nearcoord:{r}km,{la:.3f},{lo:.3f}'+(' haswbstatement:P6731=Q63348069' if q else ' filew:>2400')
    p=dict(action='query',format='json',formatversion=2,generator='search',gsrnamespace=6,gsrlimit=50,gsrsort='random',gsrsearch=s,prop='imageinfo|coordinates',iiprop='size|mime|url|extmetadata',iiextmetadatafilter='Artist|LicenseShortName|Categories',iiurlwidth=330,colimit=500)
    for k in range(8):
        try:
            d=json.load(urllib.request.urlopen(urllib.request.Request('https://commons.wikimedia.org/w/api.php?'+urllib.parse.urlencode(p),headers=UA),timeout=60))
            if 'error' in d: raise IOError(d['error'].get('code'))
            break
        except Exception as e: print('wait',e,flush=True); time.sleep(12 if 'busy' in str(e) else 65)
    else: continue
    n=0
    for g in d.get('query',{}).get('pages',[]):
        i=g['imageinfo'][0]; c=(g.get('coordinates') or [None])[0]; m=i.get('extmetadata',{}); v=lambda k:m.get(k,{}).get('value','')
        if not c or i['mime']!='image/jpeg' or i['width']<1600 or not 1.2<=i['width']/i['height']<=2.7: continue
        out.write(json.dumps(dict(id=g['pageid'],t=g['title'][5:],lat=round(c['lat'],4),lon=round(c['lon'],4),w=i['width'],h=i['height'],a=re.sub('<[^>]*>',' ',v('Artist'))[:120],l=v('LicenseShortName'),c=v('Categories'),u=i['thumburl'].split('?')[0],q=q),ensure_ascii=False)+'\n'); n+=1
    out.flush(); dn.write(key+'\n'); dn.flush(); print(key,n,flush=True)
    time.sleep(max(0,6.4-(time.time()-t0)))
