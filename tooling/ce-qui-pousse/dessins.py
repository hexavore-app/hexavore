"""Dessine ce qui pousse : l'arbre-cabane et la flèche, en huit étapes chacun.

Écrit les images de l'application dans `core/designsystem/src/main/res/drawable-nodpi/` :
`growth_plant_0..7.webp`, `growth_crystal_0..7.webp` et `growth_sparkles.webp` (les
étincelles posées sur un dessin qui se remet). Chaque image est recadrée sur son dessin :
une graine se voit encore dans l'anneau de l'accueil, et la bande des étapes montre ce qui
s'ajoute plutôt que ce qui grandit. Le dessin fané ne s'écrit pas : l'application
désature le dessin normal.

Les dessins sont en SVG (boîte 200 × 200), rendus par Inkscape puis convertis en WebP par
Pillow. Relancer après toute retouche :

    python3 tooling/ce-qui-pousse/dessins.py

Les maquettes (versions écartées, parcours dans l'app) sont dans le canevas « Hexavore — ce
qui pousse ».
"""
import math
import pathlib
import subprocess
import sys
import tempfile

from PIL import Image, ImageChops

MAC = ["#00E5FF", "#FF2D95", "#9D4EDD", "#D9A5FF", "#FFB020", "#39FF88"]
GOLD = "#FFD24A"
GREY = "#5A5A70"


def halo(uid, c, r=86, cx=100, cy=100, o=.32):
    return (f'<defs><radialGradient id="h{uid}"><stop offset="0" stop-color="{c}" stop-opacity="{o}"></stop>'
            f'<stop offset="1" stop-color="{c}" stop-opacity="0"></stop></radialGradient></defs>'
            f'<circle cx="{cx}" cy="{cy}" r="{r}" fill="url(#h{uid})"></circle>')


def spark(x, y, s, c=GOLD, o=1):
    k = s * .22
    return (f'<path d="M{x} {y-s} L{x+k} {y-k} L{x+s} {y} L{x+k} {y+k} L{x} {y+s} L{x-k} {y+k} '
            f'L{x-s} {y} L{x-k} {y-k} Z" fill="{c}" fill-opacity="{o}"></path>')


def hexpts(cx, cy, r, rot=0):
    return " ".join(f"{cx+r*math.cos(math.radians(60*i+rot)):.1f},{cy+r*math.sin(math.radians(60*i+rot)):.1f}" for i in range(6))


def leaf(x, y, a, c, sz=1):
    L = 16 * sz
    return (f'<g transform="translate({x},{y}) rotate({a})"><path d="M0 0 Q{L*.5} {-7*sz} {L*2} 0 Q{L*.5} {7*sz} 0 0 Z" '
            f'fill="{c}" fill-opacity=".3" stroke="{c}" stroke-width="1.8"></path>'
            f'<path d="M2 0 L{L*1.7} 0" stroke="{c}" stroke-opacity=".7" stroke-width="1"></path></g>')


def pot():
    band = "".join(f'<rect x="{76+i*8}" y="172" width="8" height="4" fill="{MAC[i]}"></rect>' for i in range(6))
    return ('<polygon points="70,166 130,166 124,194 76,194" fill="#1A1A26" stroke="#2A2A3A" stroke-width="2" '
            f'stroke-linejoin="round"></polygon>{band}')

G = "#39FF88"
EDGE = "#2FBF73"
BARK = "#12261A"
BG = "#0B0B11"
def f1(v): return f"{v:.1f}"
def mix(c,o=.72,bg=BG):
    a=[int(c[i:i+2],16) for i in (1,3,5)]; b=[int(bg[i:i+2],16) for i in (1,3,5)]
    return "#"+"".join(f"{round(x*(1-o)+y*o):02X}" for x,y in zip(a,b))
# ---------- limbs : bezier quadratique effilee, en une seule silhouette ----------
def bez(p0,c,p1,t):
    return ((1-t)**2*p0[0]+2*(1-t)*t*c[0]+t*t*p1[0], (1-t)**2*p0[1]+2*(1-t)*t*c[1]+t*t*p1[1])
def limb_path(p0,c,p1,w0,w1,grow=0,n=14):
    L=[];R=[]
    for i in range(n+1):
        t=i/n; x,y=bez(p0,c,p1,t)
        dx=2*(1-t)*(c[0]-p0[0])+2*t*(p1[0]-c[0]); dy=2*(1-t)*(c[1]-p0[1])+2*t*(p1[1]-c[1])
        l=math.hypot(dx,dy) or 1; nx,ny=-dy/l,dx/l
        w=(w0+(w1-w0)*t**.8)/2+grow
        L.append((x+nx*w,y+ny*w)); R.append((x-nx*w,y-ny*w))
    pts=L+R[::-1]
    d="M"+" L".join(f"{f1(x)} {f1(y)}" for x,y in pts)+" Z"
    tip=f'<circle cx="{f1(p1[0])}" cy="{f1(p1[1])}" r="{f1(w1/2+grow)}"></circle>'
    return f'<path d="{d}"></path>'+tip
def wood(limbs,edge=EDGE,fill=BARK):
    out=f'<g fill="{edge}">'+"".join(limb_path(*l,grow=1.6) for l in limbs)+'</g>'
    out+=f'<g fill="{fill}">'+"".join(limb_path(*l) for l in limbs)+'</g>'
    return out
# ---------- feuillage : nuages fusionnes, un contour par masse ----------
def cloud_circles(cx,cy,r):
    return [(cx,cy,r),(cx-r*.72,cy+r*.18,r*.68),(cx+r*.72,cy+r*.14,r*.7),(cx-r*.32,cy-r*.5,r*.66),(cx+r*.36,cy-r*.46,r*.62)]
def cloud(cx,cy,r,c,dim=False):
    cs=cloud_circles(cx,cy,r); col=GREY if dim else c
    s=f'<g fill="{col}" fill-opacity="{.5 if dim else .95}">'+"".join(f'<circle cx="{f1(x)}" cy="{f1(y)}" r="{f1(rr+1.6)}"></circle>' for x,y,rr in cs)+'</g>'
    s+=f'<g fill="{mix(col,.7)}">'+"".join(f'<circle cx="{f1(x)}" cy="{f1(y)}" r="{f1(rr)}"></circle>' for x,y,rr in cs)+'</g>'
    # reflet doux en haut a gauche
    s+=f'<path d="M{f1(cx-r*.55)} {f1(cy-r*.35)} Q{f1(cx-r*.2)} {f1(cy-r*.85)} {f1(cx+r*.25)} {f1(cy-r*.7)}" stroke="{col}" stroke-opacity=".55" stroke-width="1.4" fill="none" stroke-linecap="round"></path>'
    return s
def fruit(x,y): return f'<circle cx="{f1(x)}" cy="{f1(y)}" r="6" fill="{GOLD}" fill-opacity=".22"></circle><circle cx="{f1(x)}" cy="{f1(y)}" r="2.8" fill="{GOLD}"></circle>'
GROUND='<path d="M24 186 L52 175 L148 175 L176 186 Z" fill="#17171F" stroke="#2A2A3A" stroke-width="2" stroke-linejoin="round"></path>'
SOILFRONT='<path d="M24 186 L176 186 L148 197 L52 197 Z" fill="#101017" stroke="#2A2A3A" stroke-width="2" stroke-linejoin="round"></path><path d="M30 186 L170 186" stroke="#2A2A3A" stroke-width="2"></path>'
# ---------- objets ----------
def lantern(x,y,l=12):
    return (f'<path d="M{x} {y} L{x} {y+l}" stroke="#9A9AB0" stroke-width="1"></path><circle cx="{x}" cy="{y+l+6}" r="11" fill="{GOLD}" fill-opacity=".16"></circle>'
            f'<polygon points="{hexpts(x,y+l+6,5,30)}" fill="{GOLD}" stroke="#FFF0B0" stroke-width=".8"></polygon>')
def swing(x1,y1,x2,y2,yb):
    return (f'<path d="M{x1} {y1} L{x1} {yb} M{x2} {y2} L{x2} {yb}" stroke="#C9C9D6" stroke-width="1.1"></path>'
            f'<rect x="{x1-3}" y="{yb-1}" width="{x2-x1+6}" height="4" rx="2" fill="{MAC[4]}"></rect>')
def nest(x,y):
    return (f'<path d="M{x-11} {y-2} Q{x} {y+9} {x+11} {y-2} Z" fill="#3A2C20" stroke="#8A6A48" stroke-width="1.6" stroke-linejoin="round"></path>'
            f'<path d="M{x-8} {y} L{x+8} {y-1}" stroke="#8A6A48" stroke-width="1"></path>'
            f'<ellipse cx="{x+1}" cy="{y-7}" rx="6.5" ry="5" fill="{MAC[0]}"></ellipse><circle cx="{x+6}" cy="{y-12}" r="3.6" fill="{MAC[0]}"></circle>'
            f'<path d="M{x+9} {y-12.5} L{x+13.5} {y-11.5} L{x+9} {y-10.5} Z" fill="{MAC[4]}"></path><circle cx="{x+7}" cy="{y-13}" r=".9" fill="#08080C"></circle>'
            f'<path d="M{x-5} {y-8} Q{x-1} {y-11} {x+2} {y-7}" stroke="#7FF2FF" stroke-width="1" fill="none"></path>')
def cabin(x,y,s=1.0):
    w=24*s; h=15*s; roof=10*s
    return (f'<rect x="{f1(x-w/2-4*s)}" y="{f1(y)}" width="{f1(w+8*s)}" height="{f1(3*s)}" rx="1" fill="#5A4030" stroke="{MAC[4]}" stroke-width="1"></rect>'
            f'<rect x="{f1(x-w/2)}" y="{f1(y-h)}" width="{f1(w)}" height="{f1(h)}" fill="#3A2C20" stroke="{MAC[4]}" stroke-width="1.4"></rect>'
            f'<polygon points="{f1(x-w/2-3*s)},{f1(y-h)} {f1(x)},{f1(y-h-roof)} {f1(x+w/2+3*s)},{f1(y-h)}" fill="#5A4030" stroke="{MAC[4]}" stroke-width="1.4" stroke-linejoin="round"></polygon>'
            f'<rect x="{f1(x+2*s)}" y="{f1(y-h+4*s)}" width="{f1(7*s)}" height="{f1(h-4*s)}" fill="#08080C" stroke="{MAC[4]}" stroke-width=".8"></rect>'
            f'<rect x="{f1(x-9*s)}" y="{f1(y-h+4*s)}" width="{f1(6*s)}" height="{f1(5*s)}" fill="{GOLD}"></rect><circle cx="{f1(x-6*s)}" cy="{f1(y-h+6.5*s)}" r="{f1(8*s)}" fill="{GOLD}" fill-opacity=".14"></circle>')
def ladder(x,yt,yb):
    s=f'<path d="M{x-4} {yt} L{x-4} {yb} M{x+4} {yt} L{x+4} {yb}" stroke="#C9C9D6" stroke-width="1.3"></path>'
    return s+"".join(f'<path d="M{x-4} {y} L{x+4} {y}" stroke="#C9C9D6" stroke-width="1.3"></path>' for y in range(int(yt)+5,int(yb),7))
def bridge(x1,y1,x2,y2,sag=10):
    cx=(x1+x2)/2; cy=(y1+y2)/2+sag; s=""
    s+=f'<path d="M{x1} {y1-8} Q{cx} {cy-8} {x2} {y2-8}" stroke="#C9C9D6" stroke-width="1" fill="none"></path>'
    for i in range(1,12):
        t=i/12; x,y=bez((x1,y1),(cx,cy),(x2,y2),t); s+=f'<rect x="{f1(x-2)}" y="{f1(y-1)}" width="4" height="3" fill="{MAC[4]}"></rect>'
        if i%3==0:
            xt,yt=bez((x1,y1-8),(cx,cy-8),(x2,y2-8),t); s+=f'<path d="M{f1(xt)} {f1(yt)} L{f1(x)} {f1(y)}" stroke="#C9C9D6" stroke-width=".8"></path>'
    return s
def garland(pts):
    d="M"+" Q".join(f"{f1((a[0]+b[0])/2)} {f1(max(a[1],b[1])+8)} {f1(b[0])} {f1(b[1])}" for a,b in zip(pts,pts[1:]))
    s=f'<path d="M{pts[0][0]} {pts[0][1]} '+" ".join(f"Q{f1((a[0]+b[0])/2)} {f1(max(a[1],b[1])+9)} {f1(b[0])} {f1(b[1])}" for a,b in zip(pts,pts[1:]))+'" stroke="#9A9AB0" stroke-width=".8" fill="none"></path>'
    for i,(a,b) in enumerate(zip(pts,pts[1:])):
        x,y=bez(a,((a[0]+b[0])/2,max(a[1],b[1])+9),b,.5); c=[GOLD,MAC[1],MAC[0]][i%3]
        s+=f'<circle cx="{f1(x)}" cy="{f1(y)}" r="5.5" fill="{c}" fill-opacity=".2"></circle><circle cx="{f1(x)}" cy="{f1(y)}" r="2.4" fill="{c}"></circle>'
    return s
# ---------- arbre-cabane, etape par etape ----------
def pot_stage(uid,st):
    if st==0: return halo(uid,G,34,100,160)+pot()+f'<ellipse cx="100" cy="164" rx="7" ry="5" fill="{mix(G,.5)}" stroke="{G}" stroke-width="1.5"></ellipse><path d="M100 160 Q101 155 104 153" stroke="{G}" stroke-width="1.5" fill="none" stroke-linecap="round"></path>'
    if st==1: return halo(uid,G,42,100,150)+pot()+f'<path d="M100 166 Q98 156 100 148" stroke="{G}" stroke-width="2.5" fill="none" stroke-linecap="round"></path><ellipse cx="91" cy="146" rx="9" ry="4.6" fill="{mix(G,.6)}" stroke="{G}" stroke-width="1.5" transform="rotate(-20,91,146)"></ellipse><ellipse cx="109" cy="146" rx="9" ry="4.6" fill="{mix(G,.6)}" stroke="{G}" stroke-width="1.5" transform="rotate(20,109,146)"></ellipse>'
    s=halo(uid,G,54,100,135)+pot()+f'<path d="M100 166 Q96 138 100 112" stroke="{G}" stroke-width="3" fill="none" stroke-linecap="round"></path>'
    for i,(y,a) in enumerate([(152,-25),(140,-155),(128,-25),(116,-155)]): s+=leaf(99,y,a,MAC[i])
    return s
def roots(spec):
    return wood([((x0,y0),(cx,cy),(x1,y1),w0,w1) for (x0,y0,cx,cy,x1,y1,w0,w1) in spec])
def T(*a): return ((a[0],a[1]),(a[2],a[3]),(a[4],a[5]),a[6],a[7])
STAGES={}
# 4 : arbuste en pot + lanterne
STAGES[3]=dict(pot=True,
  limbs=[T(100,167,99,148,100,128,6,3.4),T(100,146,92,140,84,128,3,1.4),T(100,138,108,132,117,122,2.8,1.3)],
  clouds=[(84,120,10,MAC[2]),(117,114,10,MAC[1]),(100,112,15,MAC[5])],
  extra=lambda: lantern(117,124,10))
# 5 : jeune arbre en terre + balancoire
STAGES[4]=dict(roots=[(96,180,90,184,84,190,7,2),(104,180,110,184,116,190,6,2)],
  limbs=[T(100,190,103,150,99,112,13,5),T(100,152,86,146,62,140,6,2.2),T(100,134,112,124,128,112,5,2),T(99,120,94,106,92,94,4,1.6)],
  clouds=[(62,130,13,MAC[0]),(126,102,15,MAC[1]),(90,86,17,MAC[2]),(110,88,18,MAC[5])],
  extra=lambda: swing(68,143,80,146,170))
# 6 : arbre + nid. Le nid est devant le feuillage : derriere, l'oiseau disparaissait.
STAGES[5]=dict(roots=[(94,179,86,183,78,191,10,2),(106,179,114,183,122,191,9,2)],
  limbs=[T(100,190,104,148,100,104,18,6),T(101,152,82,146,52,142,8,2.4),T(100,136,118,128,140,116,7,2.4),T(100,120,88,104,76,88,6,2),T(100,106,108,92,112,74,5,2),T(126,123,132,110,130,100,2.6,1.2)],
  clouds=[(52,132,14,MAC[0]),(140,104,16,MAC[3]),(74,80,19,MAC[2]),(112,64,20,MAC[5]),(94,86,17,MAC[1]),(132,84,16,MAC[4])],
  fruits=[(66,74),(118,56),(136,98)],
  extra=lambda: swing(58,143,72,145,172),
  front=lambda: nest(121,127))
# 7 : grand arbre + cabane
STAGES[6]=dict(roots=[(91,177,80,181,70,191,14,2),(109,177,120,181,130,191,13,2),(100,180,99,186,97,192,10,2)],
  limbs=[T(100,191,105,146,100,96,26,8),T(100,152,78,144,42,140,9,2.6),T(100,140,124,132,158,124,9,2.6),T(100,114,84,96,66,80,8,2.4),T(100,108,118,92,136,76,8,2.4),T(100,98,98,78,100,58,7,2.2)],
  clouds=[(42,130,14,MAC[0]),(158,114,15,MAC[3]),(62,72,20,MAC[2]),(140,68,20,MAC[1]),(100,46,22,MAC[5]),(80,58,17,MAC[4]),(122,54,17,MAC[0])],
  fruits=[(56,62),(146,58),(96,40),(166,108),(44,124)],
  front=lambda: cabin(100,112,1.0)+ladder(117,115,182)+nest(140,131),
  extra=lambda: swing(48,141,62,142,172))
# 8 : arbre geant, village
STAGES[7]=dict(roots=[(86,175,72,179,58,191,18,2),(114,175,128,179,142,191,17,2),(95,180,90,186,84,193,12,2),(106,180,111,186,116,193,11,2)],
  limbs=[T(100,192,106,142,100,92,38,11),T(100,150,72,142,30,134,11,3),T(100,140,128,132,170,124,11,3),T(100,116,78,98,52,82,10,3),T(100,110,122,94,150,78,10,3),T(100,96,96,72,98,48,9,2.6),T(98,80,86,64,74,52,5,1.8),T(100,74,114,60,126,48,5,1.8)],
  clouds=[(30,124,13,MAC[0]),(170,114,14,MAC[3]),(46,72,19,MAC[2]),(154,68,19,MAC[1]),(70,46,19,MAC[4]),(130,42,19,MAC[0]),(100,30,21,MAC[5]),(100,60,17,MAC[3])],
  fruits=[(40,62),(160,58),(98,24),(64,36),(136,32),(176,108)],
  front=lambda: cabin(54,128,.85)+cabin(150,119,.85)+bridge(64,129,140,121,12)+ladder(46,132,186),
  extra=lambda: garland([(40,86),(70,96),(100,92),(130,94),(160,84)]))
def treehouse(uid,st,mood="ok"):
    if st<3: return pot_stage(uid,st)
    S=STAGES[st]; dim=mood=="fane"
    s=halo(uid,GOLD if st>=5 else G,46+10*st,100,168-13*st,.22) if not dim else ""
    if S.get('pot'): s+=pot()
    else: s+=GROUND
    edge=GREY if dim else EDGE
    if 'roots' in S: s+=wood([((a,b),(c,d),(e,f),g,h) for (a,b,c,d,e,f,g,h) in S['roots']],edge=edge)
    s+=wood(S['limbs'],edge=edge)
    if not S.get('pot'): s+=SOILFRONT
    if 'extra' in S and not dim: s+=S['extra']()
    clouds=sorted(S['clouds'],key=lambda c:c[1])
    back="".join(cloud(x,y+r*.25,r*1.08,"#2A3A30",True) for (x,y,r,c) in clouds) if not dim else ""
    s+=back.replace('fill="#5A5A70"','fill="#22222E"')
    for (x,y,r,c) in clouds: s+=cloud(x,y,r,c,dim)
    if not dim:
        for (x,y) in S.get('fruits',[]): s+=fruit(x,y)
        if 'front' in S: s+=S['front']()
    return s
# ---------- la fleche ----------
CR=MAC[0]
def prism(x,y,w,h,a,c,dim=False,under=True):
    t=min(h*.32,w*1.1); e=h-t; k=t*.3
    col=GREY if dim else c
    L=f"{-w/2},0 {-w/2},{-e} 0,{-h} {-w/6},{-e-k} {-w/6},0"
    C=f"{-w/6},0 {-w/6},{-e-k} 0,{-h} {w/6},{-e-k} {w/6},0"
    R=f"{w/6},0 {w/6},{-e-k} 0,{-h} {w/2},{-e} {w/2},0"
    sil=f"{-w/2},0 {-w/2},{-e} 0,{-h} {w/2},{-e} {w/2},0"
    o=(.08,.04,.02) if dim else (.5,.28,.14)
    g=f'<g transform="translate({f1(x)},{f1(y)}) rotate({f1(a)})">'
    if under: g+=f'<polygon points="{sil}" fill="#0E0E18"></polygon>'
    g+=f'<polygon points="{L}" fill="{col}" fill-opacity="{o[0]}"></polygon><polygon points="{C}" fill="{col}" fill-opacity="{o[1]}"></polygon><polygon points="{R}" fill="{col}" fill-opacity="{o[2]}"></polygon>'
    g+=f'<path d="M{-w/6} 0 L{-w/6} {-e-k} L0 {-h} M{w/6} 0 L{w/6} {-e-k}" stroke="{col}" stroke-opacity=".45" stroke-width=".9" fill="none"></path>'
    g+=f'<polygon points="{sil}" fill="none" stroke="{col}" stroke-width="1.4" stroke-linejoin="round"></polygon>'
    if not dim: g+=f'<path d="M{-w/2+2} {-e*.15} L{-w/2+2} {-e+2}" stroke="#FFFFFF" stroke-opacity=".5" stroke-width="1.2" stroke-linecap="round"></path>'
    return g+'</g>'
def along(x,y,a,d):  # point a distance d le long d'un prisme d'angle a
    return x+math.sin(math.radians(a))*d, y-math.cos(math.radians(a))*d
# La pierre grandit avec le cristal : sous un germe, une dalle entière déborderait du cadre.
ROCK_HALF_WIDTH = [16, 22, 36, 48, 60, 66, 70, 70]


def rock(st):
    hw = ROCK_HALF_WIDTH[st]
    k = hw / 70
    return (f'<path d="M{100-hw} 182 Q{f1(100-38*k)} {f1(182-14*k)} 100 {f1(182-12*k)} Q{f1(100+38*k)} {f1(182-14*k)} {100+hw} 182 '
            f'Q{f1(100+38*k)} {f1(182+12*k)} 100 {f1(182+12*k)} Q{f1(100-38*k)} {f1(182+12*k)} {100-hw} 182 Z" '
            'fill="#171722" stroke="#2A2A3A" stroke-width="2"></path>')
def ring_parts(cx,cy,rx,tilt,shards,col):
    ry=rx*.22
    back=f'<path d="M{f1(cx-rx)} {f1(cy)} A{f1(rx)} {f1(ry)} {tilt} 0 1 {f1(cx+rx)} {f1(cy)}" stroke="{col}" stroke-opacity=".3" stroke-width="1.3" fill="none" stroke-dasharray="3 4" transform="rotate({tilt},{cx},{cy})"></path>'
    front=f'<path d="M{f1(cx-rx)} {f1(cy)} A{f1(rx)} {f1(ry)} 0 0 0 {f1(cx+rx)} {f1(cy)}" stroke="{col}" stroke-opacity=".85" stroke-width="1.5" fill="none" stroke-dasharray="3 4" transform="rotate({tilt},{cx},{cy})"></path>'
    bs="";fs=""
    for k,(ang,c) in enumerate(shards):
        a=math.radians(ang); x=cx+rx*math.cos(a); y=cy+ry*math.sin(a)
        r=math.radians(tilt); xr=cx+(x-cx)*math.cos(r)-(y-cy)*math.sin(r); yr=cy+(x-cx)*math.sin(r)+(y-cy)*math.cos(r)
        p=prism(xr,yr+7,6 if math.sin(a)<0 else 8,14 if math.sin(a)<0 else 18,(ang*.4)%24-12,c)
        if math.sin(a)<0: bs+=f'<g opacity=".55">{p}</g>'
        else: fs+=p
    return back+bs, front+fs
def spire(uid,st,mood="ok"):
    dim=mood=="fane"
    P=[(8,18),(14,48),(18,78),(22,100),(24,114),(26,128),(28,140),(34,150)]
    w,h=P[st]; by=180
    s=("" if dim else halo(uid,GOLD if st>=5 else CR,36+9*st,100,by-h*.55,.24))+rock(st)
    behind="";front=""
    # colonnes voisines (massif)
    if st==7:
        for sx,a in ((-1,-14),(1,14)):
            x0=100+sx*24
            behind+=prism(*along(x0,by+2,a,0),14,78,a,MAC[2] if sx<0 else MAC[1],dim)
            px,py=along(x0,by+2,a,40); behind+=prism(px,py,6,26,a+sx*38,GOLD,dim)
    # branches symetriques : (fraction de hauteur, longueur, largeur, angle)
    br={2:[(.42,36,7,38)],3:[(.34,48,8,38),(.6,32,6,34)],4:[(.34,52,8,38),(.6,34,6,34)],5:[(.32,56,9,38),(.58,38,7,34)],
        6:[(.3,60,9,38),(.55,42,7,34),(.74,26,5,30)],7:[(.3,64,10,38),(.54,46,8,34),(.73,28,6,30)]}.get(st,[])
    for i,(f,l,bw,ang) in enumerate(br):
        for sx in (-1,1):
            x0,y0=100+sx*w*.18, by-h*f
            c=GOLD if (st>=5 and i==len(br)-1) else (MAC[2] if sx<0 else MAC[1])
            behind+=prism(x0,y0,bw,l,sx*ang,c,dim)
            if st>=3 and i==0:   # branche sur branche
                px,py=along(x0,y0,sx*ang,l*.55); behind+=prism(px,py,bw*.7,l*.5,sx*(ang+34),MAC[3] if not (st>=5) else GOLD,dim)
    rings=[]
    if st>=4: rings.append((by-h*.42, 62+st*2, -6, [(200,GOLD),(330,CR)][:1+(st>=5)]+([(70,MAC[1])] if st>=5 else [])+([(140,GOLD)] if st>=6 else [])))
    if st==7: rings.append((by-h*.9, 34, 6, [(20,GOLD),(200,MAC[5])]))
    rb="";rf=""
    for (cy,rx,tilt,sh) in rings:
        b,f=ring_parts(100,cy,rx,tilt,[] if dim else sh,GREY if dim else (GOLD if rx<40 else CR)); rb+=b; rf+=f
    if st>=6:
        base="".join(prism(x,by+4,7,14+(i%3)*5,a,MAC[i%6],dim) for i,(x,a) in enumerate([(58,-24),(70,-10),(142,24),(130,10),(80,-4),(120,4)]))
    else: base=""
    s+=rb+behind+base+prism(100,by,w,h,0,CR,dim)+rf
    if st==7 and not dim: s+=spark(100,by-h-6,9,GOLD)
    return s


SIZE = 480
# Le halo ne compte pas dans le cadrage : seulement ce qui est presque opaque.
OPAQUE = 96
# Le dégradé radial de Pillow vaut 181 au milieu d'un bord ; le fondu prend le dernier tiers.
EDGE_DISTANCE = 181
FADE_WIDTH = 60
# L'image garde de l'air autour du dessin, et ne grossit pas une graine au-delà de ça.
FRAME_MARGIN = 1.3
MIN_FRAME_SIDE = 44
OUT = pathlib.Path(__file__).resolve().parents[2] / "core/designsystem/src/main/res/drawable-nodpi"


def subject_box(inner, workdir):
    """Où est le dessin sans le sol de l'arbre ni son halo : c'est sur lui que l'image se cadre.
    La pierre du cristal compte : elle grandit avec lui."""
    bare = inner.replace(GROUND, "").replace(SOILFRONT, "")
    image = render(bare, workdir / "sujet")
    return image.getchannel("A").point(lambda a: 255 if a > OPAQUE else 0).getbbox()


def frame(image, box):
    """Un carré centré sur le dessin, avec de l'air ; le sol déborde du cadre."""
    left, top, right, bottom = box
    side = max(right - left, bottom - top, MIN_FRAME_SIDE * SIZE / 200) * FRAME_MARGIN
    cx, cy = (left + right) / 2, (top + bottom) / 2
    crop = (round(cx - side / 2), round(cy - side / 2), round(cx + side / 2), round(cy + side / 2))
    framed = image.crop(crop).resize((SIZE, SIZE), Image.LANCZOS)
    # Les bords s'effacent en rond : un halo coupé net dessinerait un carré dans l'anneau.
    fade = Image.radial_gradient("L").resize((SIZE, SIZE)).point(lambda d: max(0, min(255, (EDGE_DISTANCE - d) * 255 // FADE_WIDTH)))
    framed.putalpha(ImageChops.multiply(framed.getchannel("A"), fade))
    return framed


def render(inner, stem):
    svg = stem.with_suffix(".svg")
    png = stem.with_suffix(".png")
    svg.write_text(f'<svg xmlns="http://www.w3.org/2000/svg" width="200" height="200" viewBox="0 0 200 200">{inner}</svg>')
    subprocess.run(["inkscape", str(svg), "--export-type=png", f"--export-filename={png}", f"--export-width={SIZE}"],
                   check=True, capture_output=True)
    return Image.open(png).convert("RGBA")


def write(name, inner, workdir, framed=True):
    image = render(inner, workdir / name)
    if framed:
        image = frame(image, subject_box(inner, workdir))
    image.save(OUT / f"{name}.webp", "WEBP", quality=80, method=6)


def main():
    OUT.mkdir(parents=True, exist_ok=True)
    with tempfile.TemporaryDirectory() as tmp:
        workdir = pathlib.Path(tmp)
        for stage in range(8):
            write(f"growth_plant_{stage}", treehouse(f"p{stage}", stage), workdir)
            write(f"growth_crystal_{stage}", spire(f"c{stage}", stage), workdir)
        write("growth_sparkles", spark(26, 30, 7) + spark(176, 40, 6, MAC[0]) + spark(170, 150, 5, MAC[1]), workdir, framed=False)
    print(f"Écrit dans {OUT}", file=sys.stderr)


if __name__ == "__main__":
    main()
