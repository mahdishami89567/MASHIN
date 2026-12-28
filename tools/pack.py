"""Bake the game's articulated meshes as interleaved glTF 2.0 assets."""
import zipfile,base64,io
import sys,json,struct,pathlib,math
out=pathlib.Path('app/src/main/assets/fleet')
out.mkdir(exist_ok=True)
for stale in out.glob("*.glb"): stale.unlink()
files=list(pathlib.Path(sys.argv[1]).glob('*/wheel.txt'))
assert len(files)>=17
for file in files:
    d=file.parent
    shell=pathlib.Path("tools/shells")/(d.name+".zip")
    pars=d.name in ('peugeot_pars','pars_turbo')
    if d.name=='r8_track':shell=shell.with_name('r8_v10.zip')
    if d.name=='samand_soren':shell=shell.with_name('samand.zip')
    if pars:
        shell=shell.with_name('peugeot_405.zip')
    # Newer shells are stored base64-encoded (<name>.zip.b64) so they can be
    # published through text-only tooling; decode transparently here.
    # The 207i shares the downloaded 206 platform. Use purpose-built panels
    # on the five Iranian chassis, without importing unrelated donor bodies.
    if d.name=='peugeot_207':shell=shell.with_name('peugeot_206.zip')
    encoded=shell.with_name(shell.name+'.b64')
    has_shell=shell.exists() or encoded.exists()
    if d.name in ('quick','tiba','nissan_blue','tara_v4','shahin'):has_shell=False
    if has_shell:
        source=shell if shell.exists() else io.BytesIO(base64.b64decode(encoded.read_text()))
        with zipfile.ZipFile(source) as f:
            for name in f.namelist():
                assert (d/name).is_file() and pathlib.Path(name).name==name
                (d/name).write_bytes(f.read(name))
    wb,w,ww,r,c=map(float,file.read_text().split())
    import coachwork
    if not has_shell or d.name in ('peugeot_206','peugeot_207'):
        coachwork.build(d,wb,w,ww,r,c)
    if d.name in ('drift_coupe_rwd','peykan_classic','dena_plus_turbo','samand','samand_soren','gallardo','r8_v10','r8_track','paykan_deluxe','atlas_4x4'):
        # Build active emitters from the real lens surfaces rather than leaving generic
        # floating blocks from the procedural rig. Preserve the signals and brake functions.
        def light_overlay(source,predicate,color):
            raw=(d/source).read_bytes()
            out=bytearray()
            for k in range(0,len(raw),132):
                v=[list(struct.unpack_from('<11f',raw,k+i*44)) for i in range(3)]
                midpoint=[sum(p[i] for p in v)/3 for i in range(3)]
                if not predicate(*midpoint):continue
                for p in v:
                    for i in range(3):p[i]+=p[i+3]*.0018
                    p[8:11]=color
                    out.extend(struct.pack('<11f',*p))
            return out
        tail='taillightsMesh.bin';front='headlightsMesh.bin'
        brake=light_overlay(tail,lambda x,y,z:z<-1.2 and abs(x)>w*.19,(1.,.04,.025))
        reverse=light_overlay(tail,lambda x,y,z:z<-1.3 and w*.17<abs(x)<w*.33,(.94,.97,1.))
        for name,value in [('brakeLightsMesh.bin',brake),('reverseLightsMesh.bin',reverse)]:
            if value:(d/name).write_bytes(value)
        for side,name in [(1,'leftSignalMesh.bin'),(-1,'rightSignalMesh.bin')]:
            q=light_overlay(front,lambda x,y,z:side*x>w*.35 and z>1.3,(1.,.48,.055))
            q+=light_overlay(tail,lambda x,y,z:side*x>w*.36 and z<-1.3,(1.,.48,.055))
            if q:(d/name).write_bytes(q)

    piv={p.stem:float(p.read_text()) for p in d.glob('*.txt') if p!=file}
    views,acc,meshes,nodes,scene=[],[],[],[],[]
    data=bytearray()
    for path in sorted(d.glob('*.bin')):
        name=path.stem
        raw=bytearray(path.read_bytes())
        if not raw:continue
        assert len(raw)%132==0
        i=len(views)
        views.append(dict(buffer=0,byteOffset=len(data),byteLength=len(raw),byteStride=44,target=34962))
        pts=[]
        for k in range(0,len(raw),44):
            x,y,z,a,b,e=struct.unpack_from('<6f',raw,k)
            # Match the replacement bumpers and keep the cabin inside the narrow rally shell.
            if has_shell and d.name in ('peugeot_pars','pars_turbo','peugeot_405','peugeot_206','peugeot_207'):
                sedan=pars or d.name=='peugeot_405'
                if pars and name in ('headlightsMesh','bodyMesh','trimMesh','hoodMesh','plateFrontMesh'):
                    # Work in chassis coordinates so adjoining hood and fender edges stay aligned.
                    hood=name=='hoodMesh'
                    Y=y+(piv['hoodPivotY'] if hood else 0)
                    Z=z+(piv['hoodPivotZ'] if hood else 0)
                    if Z>1.45:
                        u=abs(x)
                        t=min(1.,(Z-1.45)/.43)
                        if name=='headlightsMesh':
                            struct.pack_into('<2f',raw,k+24,(u-.32)/.44,(.532-Y)/.142)
                        sweep=max(0.,1-abs(u-.34)/.26)*min(1.,max(0.,(Y-.39)/.12))
                        x+=math.copysign(.081*sweep*t,x)
                        y-=.022*sweep*t
                        z+=t*(.078-.14*u*u)
                        if name=='bodyMesh' and u<.345 and .405<Y<.513 and Z>2.065:
                            struct.pack_into('<3f',raw,k+32,.09,.10,.12)
                if name=='plateFrontMesh':
                    y+=.16 if sedan else .017
                    z=2.256 if pars else 2.178 if sedan else 2.052
                if name=='plateRearMesh':
                    z=-2.301 if sedan else -1.847
                if not sedan:
                    if name=='interiorMesh' and abs(x)>.56:
                        x=math.copysign(.56+(abs(x)-.56)*.46,x)
                struct.pack_into('<3f',raw,k,x,y,z)
            if d.name in ('drift_coupe_rwd','peykan_classic','dena_plus_turbo','samand','samand_soren','gallardo','r8_v10','r8_track','paykan_deluxe','atlas_4x4'):
                lengths={'drift_coupe_rwd':4.46,'peykan_classic':4.28,'dena_plus_turbo':4.56,'samand':4.502,'samand_soren':4.502,'gallardo':4.34,'r8_v10':4.43,'r8_track':4.43,'atlas_4x4':4.75,'paykan_deluxe':4.32,'nissan_blue':4.69,'tara_v4':4.51,'peugeot_207':3.872,'quick':3.989,'tiba':4.105,'shahin':4.446}
                if name in ('plateFrontMesh','plateRearMesh'):
                    front=name=='plateFrontMesh'
                    z=(lengths[d.name]/2+.022)*(1 if front else -1)
                    z+={'drift_coupe_rwd':(-.11 if front else -.065),'gallardo':.125,'r8_v10':.10,'r8_track':.10,'paykan_deluxe':-.14,'atlas_4x4':-.055}.get(d.name,0)
                    if front:y+=.11 if d.name=='peykan_classic' else .04
                    else:y+=.17 if d.name=='peykan_classic' else .22
                    struct.pack_into('<3f',raw,k,x,y,z)
            if d.name in ('r8_track','pars_turbo') and name=='trimMesh':
                # Satin graphite lower aero trim and contrast sill accent
                if y<.24:
                    accent=.092<y<.124 and abs(x)>.71
                    struct.pack_into('<3f',raw,k+32,*((.94,.34,.06) if accent else (.055,.067,.085)))
            pts.append((x,y,z))
            l=math.sqrt(a*a+b*b+e*e)
            struct.pack_into('<3f',raw,k+12,*((a/l,b/l,e/l) if l else (0,1,0)))
        data.extend(raw)
        attrs={}
        for key,off,n in [('POSITION',0,3),('NORMAL',12,3),('TEXCOORD_0',24,2),('COLOR_0',32,3)]:
            attrs[key]=len(acc)
            a=dict(bufferView=i,byteOffset=off,componentType=5126,count=len(pts),type='VEC'+str(n))
            if not off:a.update(min=list(map(min,zip(*pts))),max=list(map(max,zip(*pts))))
            acc.append(a)
        meshes.append(dict(name=name,primitives=[dict(attributes=attrs)]))
        locations=[[0,c,0]]
        if name.startswith('rim') or name in ('caliperMesh','tireMesh'):
            locations=[[s*(w/2-ww*.44),r,t*wb/2] for s in [-1,1] for t in [-1,1]] if name in ('rimFiveSpokeMesh','tireMesh','caliperMesh') else []
        if name in ('neonQuad','shadowQuad','spoilerGtMesh','spoilerLipMesh','brakeLightsMesh','reverseLightsMesh','leftSignalMesh','rightSignalMesh'):locations=[]
        for loc in locations:
            for prefix in ('hood','trunk','steer','wiper','door'):
                if name.startswith(prefix) or prefix=='door' and 'Door' in name:
                    loc[:]=[piv.get(prefix+'Pivot'+axis,0) for axis in 'XYZ']
                    loc[1]+=c
                    if name.startswith('right'):loc[0]*=-1
            scene.append(len(nodes))
            nodes.append(dict(mesh=i,translation=loc))
    doc=dict(asset=dict(version='2.0'),buffers=[dict(byteLength=len(data))],meshes=meshes,bufferViews=views,accessors=acc,nodes=nodes,scene=0,scenes=[dict(nodes=scene)],extras=piv)
    j=json.dumps(doc,separators=(',',':'),allow_nan=False).encode()
    j+=b' '*(-len(j)%4)
    (out/(d.name+'.glb')).write_bytes(struct.pack('<4sIII4s',b'glTF',2,len(data)+len(j)+28,len(j),b'JSON')+j+struct.pack('<I4s',len(data),b'BIN\0')+data)
print(len(files),'GLB models built')
