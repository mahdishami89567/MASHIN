"""Blender 4.3: blender -b -P tools/coupe.py -- directory-of-Objaverse-glbs"""
import bpy,sys,struct,zipfile,hashlib,pathlib
from mathutils import Vector
from collections import defaultdict
root=pathlib.Path(sys.argv[-1])
for model,file,digest,sx,sy,sz,ox,oy,oz,sign in [
 ('drift_coupe_rwd','coupe','c2a8e05c861bc029cdb43b1d6745af233080c4c4bdc473650ee6e3881be3a4c7',1.14,1.065,1.073,-9.41,-3.884,10.94,-1)]:
 path=root/(file+'.glb')
 assert hashlib.sha256(path.read_bytes()).hexdigest()==digest
 bpy.ops.wm.read_factory_settings(use_empty=True)
 bpy.ops.import_scene.gltf(filepath=str(path))
 bins=defaultdict(bytearray)
 classic=file=='paykan';suv=file=='prado'
 c=.18 if classic else .22 if suv else .13
 piv={'hood':(0,.69,1.04),'trunk':(0,.71,-1.25),'leftDoor':(.79,.43,.84),'rightDoor':(-.79,.43,.84)}
 def pt(v):return Vector((-sign*(v.x-ox)*sx,(v.z+oz)*sy-c,sign*(v.y-oy)*sz))
 for o in bpy.context.scene.objects:
  if o.type!='MESH':continue
  name=o.name;mat=o.data.materials[0].name
  if name.startswith('Cylinder') or mat in ('license','alloy','tire'):continue
  if len(o.data.polygons)>900:
   mod=o.modifiers.new('mobile','DECIMATE');mod.ratio=.076 if mat=='paint' else .032
   bpy.context.view_layer.objects.active=o;bpy.ops.object.modifier_apply(modifier=mod.name)
  m=o.data;m.calc_loop_triangles();norm=o.matrix_world.to_3x3().inverted().transposed()
  for tri in m.loop_triangles:
   pts=[pt(o.matrix_world@m.vertices[i].co) for i in tri.vertices]
   x,y,z=sum(pts,Vector())/3
   part='trim';tone=(.10,.115,.135)
   if mat=='paint':part='body'
   elif mat=='glass':part='glass'
   elif mat=='chrome':tone=(.65,.68,.71)
   elif mat in ('red_glass','orange_glass','headlights'):part='taillights' if z<0 else 'headlights'
   if part=='body':
    tone=(1,1,1)
    if y>(1.31 if suv else 1.08 if classic else .92) and abs(z)<1.16:part='roof'
    elif z>1.04 and y>.42 and abs(x)<.68:part='hood'
    elif z< -1.25 and y>.51 and abs(x)<.71:part='trunk'
    elif -.41<z<.84 and abs(x)>.64 and .06<y<.83:part='leftDoor' if x>0 else 'rightDoor'
   if part=='headlights':tone=(.84,.89,.93)
   if part=='taillights':tone=(.86,.13,.08)
   for p,i in zip(pts,tri.loops):
    n=(norm@m.corner_normals[i].vector).normalized()
    bins[part+'Mesh']+=struct.pack('<11f',*(p-Vector(piv.get(part,(0,0,0)))),-sign*n.x,n.z,sign*n.y,0,0,*tone)
 print('NEW',model,{k:len(v)//132 for k,v in bins.items()},flush=True)
 with zipfile.ZipFile('tools/shells/'+model+'.zip','w',zipfile.ZIP_DEFLATED,compresslevel=9) as f:
  for k,v in bins.items():f.writestr(k+'.bin',v)
  for k,p in piv.items():
   if k=='rightDoor':continue
   for axis,value in zip('XYZ',p):
    if axis!='X' or k=='leftDoor':f.writestr(k.replace('leftDoor','door')+'Pivot'+axis+'.txt',str(value))
