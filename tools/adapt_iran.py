"""Adapt three CC BY 4.0, game-ready Iranian car models into the existing articulated rig.
Run: blender -b -t 2 -P tools/adapt_iran.py -- DIRECTORY_CONTAINING_SOURCE_GLBS
Original links and licenses are in CREDITS.txt. Keep wheel physics, body colour, door/hood
animation and replace dashboard, steering and exterior mesh geometry with licensed material.
"""
import bpy,sys,struct,hashlib,pathlib,zipfile,math
from collections import defaultdict
from mathutils import Vector
import numpy as np

root=pathlib.Path(sys.argv[-1])
specs={
 'peykan_classic':('5c9ede1b25d1d0c15bdcc1bb0f951443385905b611a5661276dd2e480ee62bae',4.28,1.62,1.43,.19,.277,1.43,4.283,1.612,True),
 'dena_plus_turbo':('f7d1238677991d859889c925b44195e8a3255a42966fcd91e71ef0b39ce3f157',4.56,1.78,1.46,.16,-.547,.748,4.594,1.82,False),
 'samand':('d17ee7b480367eb86fe0c0e64de87c8ec8d0c453c00f865bb10f10a2b9cf951f',4.502,1.72,1.46,.18,-.529,.731,4.527,1.82,False)
}
for model,(digest,l,w,h,c,base,top,orig_l,orig_w,classic) in specs.items():
    path=root/(model+'.glb')
    assert hashlib.sha256(path.read_bytes()).hexdigest()==digest
    bpy.ops.wm.read_factory_settings(use_empty=True)
    bpy.ops.import_scene.gltf(filepath=str(path))
    bins=defaultdict(bytearray)
    sx=w/orig_w;sy=(h-c)/(top-base);sz=l/orig_l
    def pos(p):
        return Vector(((-p.y if classic else p.x)*sx,(p.z-base)*sy,(-p.x if classic else -p.y)*sz))
    def normal(n):
        return Vector(((-n.y if classic else n.x)/sx,n.z/sy,(-n.x if classic else -n.y)/sz)).normalized()
    piv={
        'hood':Vector((0,.73 if classic else .67,.97 if classic else 1.08)),
        'trunk':Vector((0,.77 if classic else .65,-1.15 if classic else -1.57)),
        'leftDoor':Vector((w*.46,.46,.88 if classic else 1.0)),
        'rightDoor':Vector((-w*.46,.46,.88 if classic else 1.0)),
    }
    # Reuse the source's steering-wheel centre, so the existing cockpit camera follows it.
    wheel=next(o for o in bpy.context.scene.objects if o.type=='MESH' and o.name.startswith('SteeringWheel'))
    points=[pos(wheel.matrix_world@Vector(p)) for p in wheel.bound_box]
    piv['steer']=Vector([(min(p[i] for p in points)+max(p[i] for p in points))/2 for i in range(3)])
    # Engine rotates the wheel after applying -18 degrees. Supply it in the neutral local orientation.
    from mathutils import Matrix
    neutral=Matrix.Rotation(math.radians(18),3,'X')
    images={}
    def rgb_at(mat,uv,fallback):
        if not mat or not mat.use_nodes:return fallback
        if mat.name not in images:
            image=next((n.image for n in mat.node_tree.nodes if n.type=='TEX_IMAGE' and n.image),None)
            if image:
                try:
                    iw,ih=image.size
                    arr=np.empty(iw*ih*4,dtype=np.float32)
                    image.pixels.foreach_get(arr)
                    images[mat.name]=arr.reshape(ih,iw,4)
                except Exception:images[mat.name]=None
            else:images[mat.name]=None
        arr=images[mat.name]
        if arr is None or uv is None:return fallback
        u,v=uv;ih,iw,_=arr.shape
        a=arr[int(v%1*(ih-1)),int(u%1*(iw-1)),:3]
        return tuple(max(.035,min(1,float(t)**.4545)) for t in a)
    for obj in bpy.context.scene.objects:
        if obj.type!='MESH':continue
        name=obj.name.split('_')[0]
        if name in ('Interior','Aghrabe-A','Aghrabe-B','Aghrabe1','Aghrabe2','RerlSteering'):continue
        m=obj.data
        m.calc_loop_triangles()
        transform=obj.matrix_world
        normmat=transform.to_3x3().inverted().transposed()
        for tri in m.loop_triangles:
            pts=[pos(transform@m.vertices[i].co) for i in tri.vertices]
            x,y,z=sum(pts,Vector())/3
            uv=[m.uv_layers.active.data[i].uv if m.uv_layers.active else None for i in tri.loops]
            mat=m.materials[tri.material_index] if m.materials else None
            tone=(1.,1.,1.); textured=False
            if name=='Body':
                if y>.94:part='roof'
                elif z>piv['hood'].z and abs(x)<w*.41 and y>.48:part='hood'
                elif z<piv['trunk'].z and abs(x)<w*.41 and y>.49:part='trunk'
                elif abs(x)>w*.38 and -.18<z<piv['leftDoor'].z and .18<y<.83:part='leftDoor' if x>0 else 'rightDoor'
                else:part='body'
            elif name=='Exterior':part='glass'
            elif name in ('RedGlass','Red'):part='taillights';tone=(.92,.1,.07)
            elif name in ('White','Withe','WhiteGlass'):
                part='headlights' if z>0 else 'taillights';tone=(.85,.88,.92) if z>0 else (.9,.1,.07)
            elif name in ('DashboardHigh','RerlDashboard'):
                part='interior';tone=(.16,.17,.18);textured=name=='DashboardHigh'
            elif name=='SteeringWheel':part='steeringWheel';tone=(.12,.13,.14);textured=True
            else:
                part='trim'
                tone=(.65,.67,.68) if name=='ExtraReflect' else (.11,.12,.13)
                textured=name=='Extra' and not classic
            key=part+'Mesh';origin=piv.get('steer' if part=='steeringWheel' else part,Vector())
            if part=='steeringWheel':origin=piv['steer']
            for p,loop,t in zip(pts,tri.loops,uv):
                n=normal(normmat@m.corner_normals[loop].vector)
                q=p-origin
                if part=='steeringWheel':q=neutral@q;n=neutral@n
                color=rgb_at(mat,t,tone) if textured else tone
                if part in ('interior','steeringWheel'):color=tuple(min(.76,v) for v in color)
                bins[key]+=struct.pack('<11f',*q,*n,*( (t.x,1-t.y) if t is not None else (0.,0.)),*color)
    # Whole light assemblies from the source include the original fixtures. Keep separate brake/signal
    # meshes from the original rig only where the actual renderer activates them.
    required=['body','roof','hood','trunk','leftDoor','rightDoor','glass','trim','interior','steeringWheel','headlights','taillights']
    assert all(len(bins[k+'Mesh'])>0 for k in required),{k:len(v) for k,v in bins.items()}
    print(model,{k:len(v)//132 for k,v in bins.items()},flush=True)
    with zipfile.ZipFile('tools/shells/'+model+'.zip','w',zipfile.ZIP_DEFLATED,compresslevel=9) as f:
        for k,v in bins.items():f.writestr(k+'.bin',v)
        for k,p in piv.items():
            if k=='rightDoor':continue
            for axis,value in zip('XYZ',p):
                if axis!='X' or k in ('leftDoor','steer'):f.writestr(k.replace('leftDoor','door')+'Pivot'+axis+'.txt',str(value))
