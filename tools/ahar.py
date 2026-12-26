"""Generate offline ODbL Ahar dataset from osm.org/api/0.6/map?bbox=46.996,38.438,47.139,38.516 (Python + Shapely 2)."""
import sys,math,random,xml.etree.ElementTree as ET
from shapely.geometry import LineString,Polygon,box
from shapely import STRtree
r=ET.parse(sys.argv[1])
rng=random.Random(479)
positions={n.get('id'):((47.06622-float(n.get('lon')))*62800,5400+(float(n.get('lat'))-38.47749)*79920) for n in r.findall('node')}
streets=[];sites=[];names={};out=[];rad=[];markers=[]
def emit(k,*xs):
 out.append('|'.join([k]+[str(round(v,1)) if isinstance(v,float) else str(v).replace('|',' ') for v in xs]))
for w in r.findall('way'):
 tags={t.get('k'):t.get('v') for t in w.findall('tag')}
 pts=[positions[t.get('ref')] for t in w.findall('nd') if t.get('ref') in positions]
 if len(pts)<2:continue
 name=tags.get('name:fa') or tags.get('name','')
 kind=tags.get('highway')
 if kind and kind not in ['footway','steps','construction','pedestrian','path','cycleway']:
  width={'primary':10,'trunk':12,'secondary':9,'tertiary':8,'service':5,'track':4}.get(kind,6)
  line=LineString(pts).intersection(box(-4510,2260,4400,8450))
  for part in getattr(line,'geoms',[line]):
   if part.length<1:continue
   coords=list(part.simplify(.35).coords)
   for a,b in zip(coords,coords[1:]):
    if math.dist(a,b)<.25:continue
    streets.append(LineString([a,b]));rad.append(width/2)
    emit('R',*a,*b,width)
    if name and (name not in names or names[name][0]<math.dist(a,b)):names[name]=(math.dist(a,b),a,b,width)
 elif len(pts)>3 and ('building' in tags or tags.get('leisure')=='park'):
  shape=Polygon(pts).buffer(0)
  if shape.is_empty:continue
  if name:markers.append((shape.centroid.x,shape.centroid.y,name))
  x,z,X,Z=shape.bounds
  if max(X-x,Z-z)<140 and min(X-x,Z-z)>4:sites.append((x,z,X,Z))
for node in r.findall('node'):
 tags={t.get('k'):t.get('v') for t in node.findall('tag')}
 if tags.get('amenity') in ['fuel','hospital','university','police','bus_station','pharmacy','school','library'] and tags.get('name'):
  markers.append((*positions[node.get('id')],tags['name']))
for name,(length,a,b,w) in sorted(names.items(),key=lambda x:-x[1][0]):
 if len(name)>2 and length>12:emit('N',(a[0]+b[0])/2,(a[1]+b[1])/2,name,w)
for x,z,name in markers:emit('P',x,z,name,12)
for name in ['خیابان امام خمینی','بلوار ستارخان','کمربندی اهر','فردوسی','خیابان کلانتری','بلوار دادگستری','بلوار جمهوری اسلامی','رسالت']:
 length,a,b,w=names[name];emit('S',(a[0]+b[0])/2,(a[1]+b[1])/2,math.atan2(b[0]-a[0],b[1]-a[1]),name)
tree=STRtree(streets)
blocks=[];bins={}
def place(x,z,w,d):
 if abs(x)>4500 or not 2260<z<8450:return
 rect=box(x-w/2-1,z-d/2-1,x+w/2+1,z+d/2+1)
 if any(rect.distance(streets[i])<rad[i]+1 for i in tree.query(rect.buffer(8))):return
 key=int(x//40),int(z//40)
 for i in range(key[0]-1,key[0]+2):
  for j in range(key[1]-1,key[1]+2):
   if any(abs(x-X)<(w+W)*.5+1 and abs(z-Z)<(d+D)*.5+1 for X,Z,W,D in bins.get((i,j),[])):return
 bins.setdefault(key,[]).append((x,z,w,d))
 blocks.append((x,z,w,d));emit('B',x,z,w,d,rng.choice([5,7,9,10,12,16,19]))
for x,z,X,Z in sites:place((x+X)/2,(z+Z)/2,min(32,(X-x)*.78),min(32,(Z-z)*.78))
measured=len(blocks)
idx=list(range(len(streets)));rng.shuffle(idx)
for i in idx:
 if len(blocks)>=2450:break
 line=streets[i]
 if line.length<16:continue
 a,b=line.coords
 for sign in [1,-1]:
  k=(rad[i]+14)*sign/line.length
  place((a[0]+b[0])/2+(b[1]-a[1])*k,(a[1]+b[1])/2-(b[0]-a[0])*k,rng.randint(10,18),rng.randint(10,18))
for i in idx:
 line=streets[i]
 if line.length<10 or line.distance(box(-1400,4300,1150,6600))>300:continue
 a,b=line.coords
 for sign in [1,-1]:
  k=(rad[i]+10.6)*sign/line.length
  for j in range(6,int(line.length),14):
   pt=line.interpolate(j)
   place(pt.x+(b[1]-a[1])*k,pt.y-(b[0]-a[0])*k,rng.randint(8,12),rng.randint(8,12))
open('app/src/main/assets/ahar.txt','w').write('\n'.join(out)+'\n')
print(len(streets),len(names),len(markers),measured,len(blocks))
