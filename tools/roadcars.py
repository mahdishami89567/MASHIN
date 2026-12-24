"""Blender 4.3: blender -b -P tools/roadcars.py -- directory-of-Objaverse-glbs"""
import bpy,sys,struct,zipfile,hashlib,pathlib
from mathutils import Vector
from collections import defaultdict
root=pathlib.Path(sys.argv[-1])
for model,file,digest,sx,sy,sz,ox,oy,oz,sign in [
 ('r8_v10','audi','1041e3145cd45078c3d4151b72bcdabb69cbd6090c271bf511ab6f22259f8e39',.0101,.00986,.0100,0,10.86,14.767,-1),
 ('gallardo','gallardo','8f249dffc5ffbdf03044ee22829b8fdf1a6b71bcf5160a2b4e13fba605919e57',1.49,1.50,1.49,0,-.157,0,1),
 ('paykan_deluxe','paykan','16d8a57d6315c08fb8edd31b2fed14a9bc03ecb93a0b1d8461cbf470e066e4f2',1.69,1.66,1.64,.04,.131,-.005,1),
 ('atlas_4x4','prado','e5c40b808ef9b172b6e6c425a1421b223e395ec16ff08bcaf768f2020debfbb2',1,1.08,1,0,-.038,0,-1)]:
 path=root/(file+'.glb')
 assert hashlib.sha256(path.read_bytes()).hexdigest()==digest
 bpy.ops.wm.read_factory_settings(use_empty=True)
 bpy.ops.import_scene.gltf(filepath=str(path))
 bins=defaultdict(bytearray)
 classic=file=='paykan';suv=file=='prado'
 c=.18 if classic else .22 if suv else .11
 piv={'hood':(0,.69,1.04),'trunk':(0,.71,-1.25),'leftDoor':(.79,.43,.84),'rightDoor':(-.79,.43,.84)}
 def pt(v):return Vector((-sign*(v.x-ox)*sx,(v.z+oz)*sy-c,sign*(v.y-oy)*sz))
 for o in bpy.context.scene.objects:
  if o.type!='MESH':continue
  name=o.name;mat=o.data.materials[0].name
  if classic and not name.startswith(('Badane','Cheragh')):continue
  if classic and len(o.data.polygons)>3000:
   mod=o.modifiers.new('mobile','DECIMATE');mod.ratio=.36
   bpy.context.view_layer.objects.active=o;bpy.ops.object.modifier_apply(modifier=mod.name)
  if suv and name.startswith(('Wheel','Shadow','Interior')):continue
  if file=='gallardo' and mat in ['Rims','Tires','disk','brake','interior','interior_plastics','Lamborghini_Logo']:continue
  if file=='audi' and (int(name[7:10])>30 or name.startswith(('object.008','object.006','object.002'))):continue
  m=o.data;m.calc_loop_triangles();norm=o.matrix_world.to_3x3().inverted().transposed()
  for tri in m.loop_triangles:
   pts=[pt(o.matrix_world@m.vertices[i].co) for i in tri.vertices]
   x,y,z=sum(pts,Vector())/3
   part='trim';tone=(.10,.115,.135)
   if classic:
    if 'Material.004' in name:part='body'
    elif 'Material.012' in name:part='glass'
    elif 'Jelo' in name:part='headlights'
    elif 'Aghab' in name:part='taillights'
    elif 'bump_front_ok.007' in name or 'boot_ok' in name:tone=(.68,.7,.72)
   elif suv:
    if name.startswith('Body_Body'):part='body'
    elif name.startswith('Glass'):part='headlights' if z>1.8 else 'taillights' if z< -1.95 and y<.95 else 'glass'
   elif file=='gallardo':
    if mat=='Main_Body':part='body'
    elif mat=='WindshieldWindows':part='glass'
    elif mat.startswith('Headlights'):part='headlights'
    elif mat.startswith('Tail_lights'):part='taillights'
    elif mat=='Exhaust':tone=(.52,.53,.54)
   else:
    num=int(name[7:10])
    if num==30 and mat=='Material.008':part='body'
    elif num in (26,28):part='glass'
    elif num in (16,15,3,1) or num==4 and z>0:part='headlights'
    elif num in (18,17,13,5) or num==4 and z<0:part='taillights'
    elif num in (11,10):tone=(.43,.44,.47)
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
