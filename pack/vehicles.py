"""Convert only the selected vehicle meshes from the supplied CommunityCraft addon.
This optional import step is unnecessary when using the included converted models.
"""
import json, sys, math, itertools, copy
from pathlib import Path
from zipfile import ZipFile
from collections import Counter

dest=Path(__file__).parent/'garage'
dest.mkdir(exist_ok=True)
archive=ZipFile(Path(sys.argv[1]) if len(sys.argv)>1 else Path.home()/'Downloads/CommunityCraft-car-persoonlijk.zip')
base='assets/minecraft/mcpatcher/cit/items/'
cars={
 'mustang':(4.48, ['mustang_new/ford_mustang_base','mustang_new/ford_mustang_weels'],'mustang_new/ford_mustang_spoiler'),
 'corvette':(4.36,['corvette_new/corvette_base','corvette_new/corvette_weels'],'corvette_new/addon/corvette_spoiler'),
 'ram':(4.85,['dodge_ram/dodge_ram'],None),
 'compact':(3.46,['eend/base/eendje_base_base','eend/wiel/eendje_base_wiel'],'eend/addon/eendje_addon_spoiler')
}
parts=dict(v8='engine/enginev8',transmission='transmission/transmission',brakes='brakesystem/brake_system',
           injection='efi/electric_fuel_injection',tank='fueltank/fuel_tank',spoiler='../vehicles_nbt/corvette_new/addon/corvette_spoiler')
def read(path,table):
    source=json.loads(archive.read(base+path+'.json').decode('utf-8-sig'))
    mapping={}
    for k,value in source['textures'].items():
        if k=='particle' or value=='./leeg':continue
        name=value.removeprefix('./')
        texture=archive.read(base+path.rsplit('/',1)[0]+'/'+name+'.png')
        target=dest/(name+'.png')
        if target.exists() and target.read_bytes()!=texture: raise ValueError(name)
        target.write_bytes(texture)
        table[name]='minetopia:item/garage/'+name
        mapping['#'+k]='#'+name
    result=[]
    for e in source['elements']:
        faces={side:dict(f,texture=mapping[f['texture']]) for side,f in e['faces'].items() if f['texture'] in mapping}
        if not faces:continue
        e['faces']=faces
        e.pop('name',None)
        if 'rotation' in e and e['rotation']['angle']==0: e.pop('rotation')
        result.append(e)
    return result

def corners(elements):
    for e in elements:
        for pt in itertools.product(*zip(e['from'],e['to'])):
            pt=list(pt)
            if 'rotation' in e:
                r=e['rotation']
                a,b={'x':(1,2),'y':(2,0),'z':(0,1)}[r['axis']]
                x,y=pt[a]-r['origin'][a],pt[b]-r['origin'][b]
                rad=math.radians(r['angle'])
                pt[a]=r['origin'][a]+x*math.cos(rad)-y*math.sin(rad)
                pt[b]=r['origin'][b]+y*math.cos(rad)+x*math.sin(rad)
            yield pt

def limits(elements):
    rows=list(zip(*corners(elements)))
    return [min(row) for row in rows],[max(row) for row in rows]

def transform(r,t,s):
    return {'rotation':r,'translation':t,'scale':[s]*3}

def emit(name,els,tex,length=None,extra=None):
    low,high=limits(els)
    dims=[b-a for a,b in zip(low,high)]
    center=[(a+b)/2 for a,b in zip(low,high)]
    if length: center[1]=low[1]
    scale=length*16/(2.4*dims[2]) if length else 13.5/max(dims)
    for e in els+(extra or []):
        for point in [e['from'],e['to']]+([e['rotation']['origin']] if 'rotation' in e else []):
            point[:]=[round(8+(v-center[i])*scale,5) for i,v in enumerate(point)]
        assert all(-16<=v<=32 for v in e['from']+e['to']),e
    height=dims[1]*scale
    size=.429*4.48/length if length else .96
    d={'gui':transform([24,222,0] if length else [25,-35,0],[0,-height*.42*size if length else 0,0],size),
       'ground':transform([0,0,0],[0,2,0],.28 if length else .46),
       'fixed':transform([0,90,0],[0,-height*.21 if length else 0,0],.46 if length else .8)}
    for side,sign in [('righthand',1),('lefthand',-1)]:
        d['firstperson_'+side]=transform([12,-44*sign,0],[1,1,-1],.32 if length else .62)
        d['thirdperson_'+side]=transform([70,0,0],[0,2,0],.29 if length else .59)
    for key,mesh in [(name,els)]+([(name+'_sport',els+extra)] if extra else []):
        table={**tex,'particle':next(iter(tex.values()))}
        (dest/(key+'.json')).write_text(json.dumps(dict(textures=table,display=d,elements=mesh),separators=(',',':')))
        print(key,len(mesh),'dimensions:',[round(v*scale*(2.4/16 if length else 1),3) for v in dims])
for key,(length,names,spoiler) in cars.items():
    tex={}
    elems=sum((read('vehicles_nbt/'+name,tex) for name in names),[])
    extra=read('vehicles_nbt/'+spoiler,tex) if spoiler else []
    if key=='ram':
        tex['bar']='minetopia:item/palette'
        for a,b in [([1.5,10,26],[2.5,14,28]),([13.5,10,26],[14.5,14,28]),([0,14,25],[16,14.75,29])]:
            extra.append({'from':a,'to':b,'faces':{f:{'texture':'#bar','uv':[2.15,.15,3.8,1.8]} for f in ['east','west','up','down','north','south']}})
    emit(key,elems,tex,length,extra)
for key,path in parts.items():
    tex={}
    els=read(('carparts2.0/'+path).replace('carparts2.0/../',''),tex)
    emit(key,els,tex)

