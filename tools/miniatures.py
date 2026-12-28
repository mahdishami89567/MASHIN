"""Orthographic triangle rasterizer for the game's GLB car picker icons. No external dependencies."""
import struct,math,json,zlib,pathlib
root=pathlib.Path("app/src/main/assets")
out=root/"thumbnails"
out.mkdir(exist_ok=True)
for stale in out.glob("*.png"): stale.unlink()
W,H=352,160
def chunk(tag,b):
 return struct.pack('>I',len(b))+tag+b+struct.pack('>I',zlib.crc32(tag+b))
paint={'nissan_blue':(.08,.39,.87),'peykan_classic':(.08,.39,.87),
       'peugeot_207':(.22,.46,.64),'tara_v4':(.32,.42,.48),
       'shahin':(.39,.44,.5),'quick':(.78,.81,.85),'tiba':(.67,.56,.50)}
def render(path):
 raw=path.read_bytes()
 n=struct.unpack_from('<I',raw,12)[0]
 scene=json.loads(raw[20:20+n])
 pts=[]
 for node in scene['nodes']:
  mesh=scene['meshes'][node['mesh']]
  name=mesh['name']
  if name in ['interiorMesh','steeringWheelMesh']:continue
  accessor=scene['accessors'][mesh['primitives'][0]['attributes']['POSITION']]
  view=scene['bufferViews'][accessor['bufferView']]
  off=n+28+view['byteOffset']
  dx,dy,dz=node['translation']
  for x,y,z,a,b,c,_,__,r,g,t in struct.iter_unpack('<11f',raw[off:off+view['byteLength']]):
   x+=dx;y+=dy;z+=dz
   if path.stem in paint and name in ("bodyMesh","roofMesh","rightDoorMesh","leftDoorMesh","trunkMesh","hoodMesh"):r,g,t=(v*k for v,k in zip((r,g,t),paint[path.stem]))
   if 'glass' in name.lower():r,g,t=.13,.18,.24
   if 'tire' in name.lower():r,g,t=.095,.10,.12
   if name.lower().startswith('rim'):r,g,t=.82,.85,.89
   shade=125+90*(abs(b) if name=="roofMesh" else max(0,b))+65*abs(a)+32*abs(c)
   pts.append((.77*x-.638*z,-.986*y+.16*(.638*x+.77*z),.638*x+.77*z+.16*y,
     bytes([min(255,max(0,int(ch*shade))) for ch in (r,g,t)])+b'\xff'))
 xmin=min(p[0] for p in pts);xmax=max(p[0] for p in pts)
 ymin=min(p[1] for p in pts);ymax=max(p[1] for p in pts)
 s=min((W-14)/(xmax-xmin),(H-8)/(ymax-ymin))
 pix=[bytes(4)]*(W*H);depth=[-100.]*(W*H)
 points=[((x-(xmax+xmin)/2)*s+W/2,(y-ymax)*s+H-4,z,col) for x,y,z,col in pts]
 for i in range(0,len(points),3):
  (x,y,z,col),(a,b,c,_),(d,e,f,_)=points[i:i+3]
  det=(a-x)*(e-y)-(b-y)*(d-x)
  if abs(det)<.01:continue
  for v in range(math.ceil(min(y,b,e)),int(max(y,b,e))+1):
   for u in range(math.ceil(min(x,a,d)),int(max(x,a,d))+1):
    m=((u-x)*(e-y)-(v-y)*(d-x))/det
    k=((a-x)*(v-y)-(b-y)*(u-x))/det
    if m<0 or k<0 or m+k>1:continue
    index=v*W+u;value=z+m*(c-z)+k*(f-z)
    if value>depth[index]:depth[index]=value;pix[index]=col
 data=b''.join(b'\0'+b''.join(pix[i:i+W]) for i in range(0,W*H,W))
 (out/(path.stem+'.png')).write_bytes(b'\x89PNG\r\n\x1a\n'+chunk(b'IHDR',struct.pack('>2I5B',W,H,8,6,0,0,0))+chunk(b'IDAT',zlib.compress(data))+chunk(b'IEND',b''))
for p in (root/'fleet').glob('*.glb'):render(p)
