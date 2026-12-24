"""Run blender -b -P tools/adapt.py -- /path/to/originals from repository root.
Use the CC BY 4.0 models identified in app/src/main/assets/CREDITS.txt.
Only converted, rigged exterior parts are stored. Existing cabin and wheel rigs stay in game.
"""
import bpy,sys,struct,hashlib,pathlib,zipfile
from collections import defaultdict,Counter
from mathutils import Vector
root=pathlib.Path(sys.argv[-1])
for model,digest in [('405','47e5066149fba682a8cd02dfaa4070aefce3a906337be5e9ed926af3e0882b83'),('206','cc2da3661ff899379e3f7fe29cfb2460b0d549afd6a38ffc12867bd49ef52b69')]:
    path=root/(model+'.glb')
    assert hashlib.sha256(path.read_bytes()).hexdigest()==digest
    bpy.ops.wm.read_factory_settings(use_empty=True)
    bpy.ops.import_scene.gltf(filepath=str(path))
    sedan=model=='405'
    bins=defaultdict(bytearray)
    sx,sy,sz,offset,c=(1.51,1.515,1.564,-.0395,.17) if sedan else (2.58,2.77,2.80,-.006,.16)
    pivots={'hood':(0,.79,.96),'trunk':(0,.84,-1.47),'leftDoor':(.804,.4,.81),'rightDoor':(-.804,.4,.81)}
    if not sedan:pivots.update(hood=(0,.75,.97),trunk=(0,1.13,-1.28))
    for obj in bpy.context.scene.objects:
        if obj.type!='MESH':continue
        name=obj.name.split('_')[2] if sedan else obj.name.split('.')[0]
        if name not in ('Body','Plastics','Generals','metals','Lights'):continue
        m=obj.data
        m.calc_loop_triangles()
        mat=obj.matrix_world
        normal=mat.to_3x3().inverted().transposed()
        for tri in m.loop_triangles:
            pts=[mat@m.vertices[v].co for v in tri.vertices]
            x,y,h=sum(pts,Vector())/3
            uv=[m.uv_layers.active.data[i].uv for i in tri.loops]
            u,v=sum(t.x for t in uv)/3,sum(1-t.y for t in uv)/3
            tone=(1,1,1)
            part='body'
            if sedan:
                if name=='Lights':part='headlights' if y<0 else 'taillights'
                if name in ('Plastics','Generals','metals'):
                    part='trim'
                    tone=(.105,.112,.12) if name!='metals' else (.57,.59,.61)
                    if name=='Plastics' and h>.576 and abs(x)<.525:part='glass'
            elif v<.112 or u<.111:
                part='trim'
                tone=(.08,.09,.10)
                if h>.307 and abs(x)<.305 and -.43<y<.57 and u>.115:part='glass'
                elif y<-.50 and h>.18 and .215<u<.68:part='headlights'
                elif y>.45 and h>.18 and u>.45:part='taillights'
                elif u>.32:tone=(.47,.48,.5)
            if part=='body':
                X,Y,Z=abs(x*sx),h*sy-c,(offset-y)*sz
                if Y>1.12 and abs(Z)<1.33:part='roof'
                elif Z>.99 and Y>.58 and X<.69:part='hood'
                elif Z<(-1.47 if sedan else -1.38) and Y>(.68 if sedan else .43) and X<.66:part='trunk'
                elif X>.67 and -.32<Z<.81 and .08<Y<.77:part='leftDoor' if x>0 else 'rightDoor'
            origin=pivots.get(part,(0,0,0))
            for p,loop,t in zip(pts,tri.loops,uv):
                n=(normal@m.corner_normals[loop].vector).normalized()
                bins[part+'Mesh']+=struct.pack('<11f',p.x*sx-origin[0],p.z*sy-c-origin[1],(offset-p.y)*sz-origin[2],n.x,n.z,-n.y,t.x,1-t.y,*tone)
    print(model,{k:len(v)//132 for k,v in bins.items()})
    with zipfile.ZipFile('tools/shells/peugeot_'+model+'.zip','w',zipfile.ZIP_DEFLATED,compresslevel=9) as f:
        for k,v in bins.items():f.writestr(k+'.bin',v)
        for k,p in pivots.items():
            if k=='rightDoor':continue
            for axis,value in zip('XYZ',p):
                if axis!='X' or k=='leftDoor':f.writestr(k.replace('leftDoor','door')+'Pivot'+axis+'.txt',str(value))
