"""Model-specific panels in vehicle coordinates. Dimensions in metres, front +Z."""
import math as M
import struct
from collections import defaultdict

# half length, nose sweep, tail sweep, bonnet drop, belt rake, arch flare
profiles={
 'tara_v4':(2.255,.22,.16,.078,.047,.023),
 'shahin':(2.223,.29,.21,.117,.078,.032),
 'tiba':(2.0525,.32,.20,.154,.035,.018),
 'quick':(1.9945,.23,.13,.114,.054,.029),
 'nissan_blue':(2.345,.064,.036,.030,0,.013),
 'peugeot_206':(1.92,.25,.18,.15,.05,.02)}
black=(.026,.032,.042)
rubber=(.082,.094,.11)
steel=(.43,.49,.56)
bright=(.86,.91,.99)
red=(.73,.024,.035)
white=(1.,1.,1.)
def sub(a,b):return tuple(x-y for x,y in zip(a,b))
def cross(a,b):return (a[1]*b[2]-a[2]*b[1],a[2]*b[0]-a[0]*b[2],a[0]*b[1]-a[1]*b[0])
def clamp(x):return min(1,max(0,x))
def build(d,wb,width,ww,r,c):
    key=d.name
    if key not in profiles:return
    L,sweep,rear,drop,rake,flare=profiles[key]
    W=width/2
    truck=key=='nissan_blue';quik=key=='quick';tara=key=='tara_v4'
    shahin=key=='shahin';tiba=key=='tiba';pug=key=='peugeot_206'
    piv={p.stem:float(p.read_text()) for p in d.glob('*.txt') if p.stem!='wheel'}
    belt=piv['hoodPivotY']-.02
    F=piv['hoodPivotZ'];R=piv['trunkPivotZ']
    out=defaultdict(bytearray)
    def tri(m,a,b,h,color,axis):
        n=cross(sub(b,a),sub(h,a))
        if sum(x*y for x,y in zip(n,axis))<0:
            b,h=h,b;n=tuple(-x for x in n)
        length=M.hypot(*n)
        if length<1e-10:return
        norm=tuple(x/length for x in n)
        for v in (a,b,h):out[m].extend(struct.pack('<11f',*v,*norm,0.,0.,*color))
    def quad(m,a,b,h,f,col,axis):
        tri(m,a,b,h,col,axis);tri(m,a,h,f,col,axis)
    def strip(m,fn,n,col,axis):
        for j in range(n):
            a=j/n;b=(j+1)/n
            quad(m,fn(a,0),fn(b,0),fn(b,1),fn(a,1),col,axis)
    def sections(m,fn,rows,col,axis):
        for a,b in zip(rows,rows[1:]):
            strip(m,lambda t,i:fn(*(v+(w-v)*t for v,w in zip(a,b)),i),max(1,int(abs(b[0]-a[0])*32)),col,axis)
    def read(name):
        return list(struct.iter_unpack('<11f',(d/(name+'Mesh.bin')).read_bytes()))
    def keep(name,accept,transform=lambda x,y,z:(x,y,z)):
        p=read(name)
        for i in range(0,len(p),3):
            q=p[i:i+3]
            if accept(*[sum(v[j] for v in q)/3 for j in range(3)]):
                for x,y,z,*rest in q:
                    out[name].extend(struct.pack('<11f',*transform(x,y,z),*rest))
    # Reuse the articulated upper shell and the cabin. Lower coachwork is built anew.
    if not pug:
        def rake_y(z):return -rake*max(-1,min(1,z/L))
        def canopy(x,y,z):
            u=clamp((y-belt)/.50)
            z+=u*(.19 if truck else -.095 if shahin else .065 if tiba else 0)*min(1,abs(z)*3)
            return x*(1+u*(.085 if truck else .03 if quik else -.023 if shahin else 0)),y+rake_y(z)*(1-u),z
        for name in ('glass','roof','body','trim'):
            keep(name,lambda x,y,z:name in ('glass','roof') or (y>belt+.012 and R-.048<z<F+.048) or (truck and z<R and y>belt-.008),canopy)
        # Body cross sections, folded sills, flared arches, integrated panel gaps.
        def nose(x,e):
            u=abs(x)/W
            return (sweep if e==1 else rear)*(.48*u*u+.52*u**6)
        def height(z):
            t=clamp((z-F)/(L-F)) if z>F else clamp((R-z)/(L+R))
            return belt+.014+rake_y(z)-(drop if z>F else .035 if not truck else 0)*t**1.65
        def bulge(y):
            return -.068*(1-clamp(y/.23))**2-.048*clamp((y-.58)/.21)**2
        def skin(z,t):
            e=1 if z>0 else -1
            dist=abs(abs(z)-wb/2)
            rad=r*1.115
            low=max(.025,r-c+M.sqrt(max(0.,rad*rad-dist*dist))) if dist<rad else .025
            high=height(z)
            y=low+(high-low)*t
            arch=M.exp(-((dist-.04)/.38)**2)
            x=W+bulge(y)+flare*arch*(1-t)-.010*M.sin(M.pi*t)
            x-=(.029 if truck else .082)*clamp((abs(z)-L+.36)/.36)
            x+=.013*M.exp(-((t-.82)/.075)**2)
            return x,y,z-e*nose(x,e)*clamp((abs(z)-L+.58)/.58)**2
        zs=sorted(set([L*i/70 for i in range(-70,71)]+[s*(wb/2+r*1.115*M.cos(i*M.pi/30)) for s in [-1,1] for i in range(31)]))
        def side(z,t,s,off=0):
            x,y,a=skin(z,t);return s*(x+off),y,a
        for s in (-1,1):
            if truck:
                for level in (.85,.97,1.037):
                    strip('body',lambda t,i:(s*.827,level+i*.019,-2.20+1.83*t),6,(.67,.67,.67),(s,0,0))
                for z in (-2.19,-1.71,-1.22,-.73,-.39):
                    strip('body',lambda t,i:(s*.834,.818+.24*t,z+.034*i),3,white,(s,0,0))
            for a,b in zip(zs,zs[1:]):
                levels=(0,.07,.23,.44,.67,.77,.82,.86,.94,1)
                for lo,hi in zip(levels,levels[1:]):
                    tone=.73 if hi<=.07 else .90 if hi==.82 else 1
                    quad('body',side(a,lo,s),side(b,lo,s),side(b,hi,s),side(a,hi,s),(tone,)*3,(s,0,0))
                if abs(abs((a+b)/2)-wb/2)<r*1.116:
                    quad('trim',side(a,0,s),side(b,0,s),side(b,0,s,-.17),side(a,0,s,-.17),black,(0,-1,0))
                    if quik or truck:
                        quad('trim',side(a,0,s,.005),side(b,0,s,.005),side(b,.14,s,.006),side(a,.14,s,.006),rubber,(s,0,0))
                # Shoulder rolls into the foot of the side windows.
                def inner(z):return s*.893*W,height(z)+.006,z-(1 if z>0 else -1)*nose(.893*W,1 if z>0 else -1)*clamp((abs(z)-L+.58)/.58)**2
                quad('body',side(a,1,s),side(b,1,s),inner(b),inner(a),white,(0,1,0))
            split=F-.06-min(1.35,F+L*.28)
            if truck:split=R+.025
            for gap in ([split,F-.065] if truck else [split,F-.065,-wb*.405]):
                strip('trim',lambda t,i:side(gap+.007*i+(.09 if gap<-.8 else .016)*(1-t)**2,.075+.925*t,s,.010),48,rubber,(s,0,0))
            for z in ([split+.155] if truck else [split+.155,-wb*.36]):
                for t,h,color,off in [(.765,.053,black,.008),(.775,.027,steel,.019)]:
                    strip('trim',lambda v,i:side(z+.16*v,t+i*h,s,off),5,color,(s,0,0))
            for t,h,color in [(.018,.11 if quik else .045,rubber),(.953,.015,steel if shahin or tara else rubber)]:
                strip('trim',lambda v,i:side((2*v-1)*(wb/2-r*1.15),t+i*h,s,.006),34,color,(s,0,0))
        # Separate opening bonnet and boot with two pressed creases.
        for e,pivot,m in [(1,F,'hood'),(-1,R,'trunk')]:
            def deck(u,t):
                x=u*.893*W;z=pivot+(e*L-pivot)*t
                y=height(z)+.006+(.030 if not truck else .012)*(1-u*u)*t
                y+=.017*M.exp(-((abs(u)-(.59+.20*(1-t)))/.063)**2)*M.sin(t*M.pi)
                return x,y,z-e*nose(x,e)*clamp((abs(z)-L+.58)/.58)**2
            for j in range(-16,16):
                def local(u,t):
                    return sub(deck(u,t),(0,piv[m+'PivotY'],pivot))
                strip(m,lambda t,i:local((j+i)/16,t),18,white,(0,1,0))
            for s in (-1,1):
                strip('trim',lambda t,i:tuple(v+(0.002 if j==1 else 0) for j,v in enumerate(deck(s*(1-.011*i),t))),18,rubber,(0,1,0))
            # Rounded front and rear closure panels meet the sides at every height.
            for i in range(15):
                def cap(u,t):
                    x,y,z=skin(e*L,t);x*=u
                    return x,y+(.006+.030*(1-u*u))*t**12,e*(L-nose(x,e))
                strip('body',lambda u,k:cap(2*u-1,(i+k)/15),42,white,(0,0,e))
    else:
        # Remove rally aerials and the high wing, leaving the actual liftgate intact.
        keep('glass',lambda x,y,z:y<1.17)
        keep('trunk',lambda x,y,z:not (y>-.27))
        keep('trim',lambda x,y,z:y<1.17)
        # Sample the rally shell in the XY plane so the new lamps sit flush.
        planes={-1:[],1:[]}
        for part,dy,dz in [('body',0,0),('trim',0,0),('trunk',1.13,-1.28),('hood',.75,.97),('taillights',0,0),('headlights',0,0)]:
            pts=read(part)
            for i in range(0,len(pts),3):
                (x,y,z),(a,b,h),(u,v,w)=[(x,y+dy,z+dz) for x,y,z,*_ in pts[i:i+3]]
                det=(a-x)*(v-y)-(b-y)*(u-x)
                if abs(det)<1e-7 or max(abs(z),abs(h),abs(w))<1.35:continue
                planes[1 if z>0 else -1].append((x,y,z,(v-y)/det,(x-u)/det,(y-b)/det,(a-x)/det,h-z,w-z))
        def surface(X,Y,e):
            result=0
            for x,y,z,a,b,u,v,h,w in planes[e]:
                t=(X-x)*a+(Y-y)*b
                if not -.001<=t<=1.001:continue
                k=(X-x)*u+(Y-y)*v
                if k>=-.001 and k+t<=1.001:result=max(result,e*(z+t*h+k*w))
            return result
    # Each grille and optical unit follows its own curved mounting panel.
    def face(x,y,e,depth):
        if pug:
            u=abs(x)
            z=(2.049-.40*u*u-.33*u**6-.126*clamp((y-.378)/.034)-.89*max(0,y-.46)-.20*u*u*clamp((y-.46)/.13)) if e>0 else 1.845-.31*u*u-.22*max(0,y-.47)
            z=surface(x,y,e) or z
        else:z=L-nose(x,e)
        return x,y,e*(z+depth)
    def band(rows,color,depth,e=1,m='trim'):
        sections(m,lambda x,a,b,i:face(x,(a,b)[i],e,depth),rows,color,(0,0,e))
    def bar(x,w,y,h,color,depth,e=1,m='trim'):
        band([(x-w,y-h,y+h),(x+w,y-h,y+h)],color,depth,e,m)
    def disc(x,y,rx,ry,color,depth,e=1,m='trim'):
        pt=face(x,y,e,depth+.003)
        def rim(i):
            a=M.pi*i/12
            return face(x+rx*M.cos(a),y+ry*M.sin(a),e,depth)
        for i in range(24):tri(m,pt,rim(i),rim(i+1),color,(0,0,e))
    # width at centre height and inset top/bottom corners
    gw,gy,gh,base,top={
        'tara_v4':(.395,.469,.089,.78,1),
        'shahin':(.435,.431,.142,.65,.91),
        'quick':(.375,.475,.088,.79,1),
        'tiba':(.251,.427,.068,.62,.96),
        'nissan_blue':(.56,.458,.164,1,1),
        'peugeot_206':(.299,.448,.029,.9,1)}[key]
    def gw_at(t):return gw*(1-(1-(top if t>0 else base))*abs(t))
    for off,col,depth in [(.018,steel,.009),(0,black,.016)]:
        for a,b in [(-1,0),(0,1)]:
            strip('trim',lambda u,i:face((2*u-1)*(gw_at((a,b)[i])+off),gy+(a,b)[i]*(gh+off),1,depth),32,col,(0,0,1))
    if truck:
        for i in range(-4,5):bar(i*.119,.008,gy,.163,steel,.022)
    for i in range(-2,3):
        if pug and i!=0:continue
        bar(0,gw_at(i*.36)-.009,gy+gh*i*.36,.006 if truck else .004,steel if truck or i==0 else rubber,.026)
    disc(0,gy,.057,.049,bright,.031);disc(0,gy,.045,.037,rubber,.036)
    tri('trim',face(-.04,gy+.021,1,.044),face(.04,gy+.021,1,.044),face(0,gy-.029,1,.044),bright,(0,0,1))
    if truck:
        bar(0,.81,.171,.082,steel,.043)
        bar(0,.81,.23,.011,bright,.050)
    else:
        w=.422 if quik else .53 if tara else .475
        y=.168 if not pug else .214
        band([(-w,y-.045,y+.06),(-w+.061,y-.097,y+.098),(w-.061,y-.097,y+.098),(w,y-.045,y+.06)],black,.044)
        for i in range(-3,4):bar(0,w-.056,y+.023*i,.004,rubber,.048)
        if pug:bar(0,.710,.342,.031,rubber,.016)
    if not pug:
        # Rolled bumper edges and rear reflectors
        for e in (-1,1):
            for j,(a,b) in enumerate(zip([.029,.074,.19,.234,.263],[.074,.19,.234,.263,.292])):
                profile=[0,.028,.036,.026,.012,0]
                strip('trim' if j==0 or truck else 'body',lambda u,k:face((2*u-1)*(W-.075),[a,b][k],e,profile[j+k]),42,
                    rubber if j==0 else steel if truck else white,(0,0,e))
        for s in (-1,1):
            bar(s*W*.731,.079,.171,.019,red,.047,-1)
        for e in [-1,1]:
            m='plateFront' if e==1 else 'plateRear'
            y=.182 if e==1 else .399
            bar(0,.271,y,.071,black,.061,e)
            a,b,h,f=[(x,y+v,e*(L+.066)) for x,v in [(-.26,-.06),(.26,-.06),(.26,.06),(-.26,.06)]]
            raw=read(m)
            for x0,y0,z0,*rest in raw:
                out[m].extend(struct.pack('<11f',x0,y+(.06 if y0>sum(p[1] for p in raw)/len(raw) else -.06),e*(L+.066),*rest))
        bar(0,.63,.089,.044,rubber,.046,-1)
    else:
        # Series-style side protection strips and handles.
        for s in [-1,1]:
            strip('trim',lambda t,i:(s*(.805-.011*(t-.5)**2),.334+.052*i+.035*(1-t),-.89+t*1.74),12,rubber,(s,0,0))
            strip('trim',lambda t,i:(s*.79,.612+.029*i,-.43+.145*t),4,black,(s,0,0))
    front={
      'tara_v4':[(.386,.467,.56),(.56,.443,.575),(.777,.532,.607)],
      'shahin':[(.425,.465,.515),(.545,.444,.538),(.775,.515,.586)],
      'tiba':[(.287,.395,.42),(.475,.364,.46),(.612,.38,.524),(.708,.47,.536)],
      'quick':[(.389,.419,.53),(.57,.418,.556),(.758,.465,.606)],
      'peugeot_206':[(.274,.44,.45),(.462,.428,.546),(.575,.45,.598),(.638,.53,.603)],
      'nissan_blue':[(.57,.282,.692),(.798,.28,.692)]}[key]
    tail={
      'tara_v4':[(0,.594,.645),(.37,.58,.65),(.64,.51,.686),(.789,.57,.684)],
      'shahin':[(.254,.599,.625),(.54,.512,.667),(.803,.568,.704)],
      'quick':[(.315,.575,.663),(.621,.523,.661),(.741,.556,.779)],
      'tiba':[(.447,.502,.599),(.626,.47,.693),(.731,.52,.666)],
      'peugeot_206':[(.472,.537,.593),(.578,.515,.664),(.685,.58,.686)],
      'nissan_blue':[(.424,.263,.393),(.77,.263,.393)]}[key]
    for s in (-1,1):
        signal='leftSignal' if s>0 else 'rightSignal'
        def lens(rows,lo,hi,color,z,e,m):
            band([(s*x,a+(b-a)*lo,a+(b-a)*hi) for x,a,b in rows],color,z,e,m)
        lens(front,-.06,1.06,black,.023,1,'trim')
        lens(front,.04,.93,steel if not truck else rubber,.028,1,'trim')
        if truck:
            centers=[(.682,.389,.085),(.682,.583,.085)]
            bar(s*.461,.07,.454,.041,(1,.46,.055),.038)
        else:
            centers=[(x,(a+b)/2,min(.047,(b-a)*.39)) for x,a,b in front[1:2]]
            lens(front,.07,.205,bright,.045,1,'headlights')
            bar(s*.623,.094,.164,.063,black,.044)
            disc(s*.629,.164,.039,.039,bright,.049,1,'headlights')
        for x,y,v in centers:
            for factor,col,z,m in [(1.15,black,.034,'trim'),(1,bright,.041,'headlights'),(.78,steel,.047,'trim'),(.59,rubber,.052,'trim'),(.36,bright,.057,'headlights')]:
                disc(s*x,y,v*factor,v*factor,col,z,1,m)
        lens(front[-2:],.32,.48,(1.,.47,.05),.065,1,signal)
        lens(tail,-.06,1.06,black,.021,-1,'trim')
        lens(tail,.03,.95,(.40,.012,.021),.028,-1,'taillights')
        lens(tail,.64,.84,(.98,.06,.038),.034,-1,'taillights')
        lens(tail[-2:],.16,.30,bright,.036,-1,'trim')
        lens(tail[-2:],.38,.56,red,.039,-1,'brakeLights')
        lens(tail[-2:],.16,.30,(1.,.44,.02),.042,-1,signal)
        lens(tail[:2],.28,.43,white,.046,-1,'reverseLights')
    for name,raw in out.items():
        assert raw and len(raw)%132==0
        (d/(name+'Mesh.bin')).write_bytes(raw)
