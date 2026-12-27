"""The labyrinth's three gates: strips of 8 square frames.

Drawn as masks and shaded with a small fixed palette, light from the top left.
Run from anywhere: python -P scripts/draw-labyrinth.py (needs Pillow, numpy and scipy). Running it again gives the same pixels.
"""
import os
from pathlib import Path
TEX = (Path(__file__).resolve().parent.parent / 'src/main/resources/assets/tensura_anotherworld/textures').as_posix() + '/'
import numpy as np, math
from PIL import Image, ImageDraw
from scipy import ndimage as nd
STEEL=('343434','606060','969696','c8c8c8','f0f0f0')      # outline, deep, shade, mid, light: the palette of the other forged parts
def rgb(h): return tuple(int(h[i:i+2],16) for i in (0,2,4))
class M:
    """A drawing of n by n pixels made from masks."""
    def __init__(s,n=32,h=None): s.w,s.h=n,h or n; s.a=np.zeros((s.h,s.w,4),np.uint8)
    def img(s): return Image.fromarray(s.a,'RGBA')
    def put(s,m,c,al=255):
        s.a[m]=(*rgb(c),al)
    def px(s,c,*pts):
        for x,y in pts:
            if 0<=x<s.w and 0<=y<s.h: s.a[y,x]=(*rgb(c),255)
    def rect(s,x0,y0,x1,y1,c): s.a[y0:y1+1,x0:x1+1]=(*rgb(c),255)
    def box(s,x0,y0,x1,y1,pal):
        """raised plate: outline, light top and left, dark bottom and right"""
        o,d,sh,m,l=pal; s.rect(x0,y0,x1,y1,o); s.rect(x0+1,y0+1,x1-1,y1-1,m)
        s.rect(x0+1,y0+1,x1-1,y0+1,l); s.rect(x0+1,y0+1,x0+1,y1-1,l); s.rect(x0+1,y1-1,x1-1,y1-1,sh); s.rect(x1-1,y0+2,x1-1,y1-1,sh)
    def over(s,o):
        i=s.img(); i.alpha_composite(o.img() if isinstance(o,M) else o); s.a=np.array(i)
    def solid(s,m,pal,outline=True,r=3,t=.42,spec=True): 
        """a rounded solid lit from the upper left"""
        o,d,sh,mi,l=pal; inn=nd.binary_erosion(m) if outline else m
        if outline: s.put(m&~inn,o)
        dist=np.minimum(nd.distance_transform_edt(np.pad(m,1))[1:-1,1:-1],r); g=nd.gaussian_filter(dist,.7); gy,gx=np.gradient(g)
        L=(gx+gy)/math.sqrt(2)
        s.put(inn,mi); s.put(inn&(L>t),l if spec else mi); s.put(inn&(L<-t),sh); s.put(inn&(L<-t*2.05),d)
def poly(*pts,w=32,h=None,k=8):
    h=h or w; i=Image.new('L',(w*k,h*k)); ImageDraw.Draw(i).polygon([(x*k,y*k) for x,y in pts],fill=255)
    return np.array(i).reshape(h,k,w,k).mean((1,3))>=127
def ell(cx,cy,rx,ry=None,w=32,h=None):
    h=h or w; ry=ry or rx; y,x=np.mgrid[:h,:w]+.5; return ((x-cx)/rx)**2+((y-cy)/ry)**2<=1
def path(pts,ws,w=32,h=None,n=200):
    """thick smooth line through the points; ws = widths along it"""
    h=h or w; pts=np.array(pts,float); t=np.linspace(0,1,len(pts)); T=np.linspace(0,1,n)
    from scipy.interpolate import make_interp_spline
    P=make_interp_spline(t,pts,k=min(3,len(pts)-1))(T); W=np.interp(T,np.linspace(0,1,len(ws)),ws)
    y,x=np.mgrid[:h,:w]+.5; m=np.zeros((h,w),bool)
    for (a,b),q in zip(P,W): m|=(x-a)**2+(y-b)**2<=(q/2)**2
    return m
def rng(seed): return np.random.default_rng(seed)
y,x=np.mgrid[:32,:32]+.5; X,Y=x.astype(int),y.astype(int)
rects=lambda *R: np.logical_or.reduce([(x>a)&(x<c)&(y>b)&(y<d) for a,b,c,d in R])
def save(m,p): m.img().save(p+'.png')
AW=TEX
def stone(seed,c=('6a6862','777570','84827c','918f88')):
    r=rng(seed); n=nd.gaussian_filter(r.random((32,32)),1,mode='wrap'); n=(n-n.min())/(n.max()-n.min()); m=M()
    for k,(lo,cc) in enumerate(zip((0,.3,.52,.78),c)): m.put(n>=lo,cc)
    return m
def frame(m,a,b,l,d): 
    m.rect(a,a,b,a,l); m.rect(a,a,a,b,l); m.rect(a,b,b,b,d); m.rect(b,a,b,b,d)
# --- labyrinth: a stone rim with runes round a turning vortex
def lab(name,V,seed):
    N=8; out=np.zeros((32*N,32,4),np.uint8); r=rng(seed); s=stone(21,('1f1d27','28262f','33303f','3d3a49')); stars=[(r.uniform(3,11),r.uniform(0,6.28)) for _ in range(9)]
    for f in range(N):
        m=M(); m.a=s.a.copy(); frame(m,0,31,'4c4960','14121a'); 
        w=rects((4,4,28,28)); m.put(nd.binary_dilation(w),'0c0a12'); R=np.hypot(x-16,y-16); A=np.arctan2(y-16,x-16)
        v=np.cos(3*(A+R*.2-f/N*2*np.pi/3)); v=v-.35*(R/16)+.25*np.exp(-(R/4)**2)
        for lo,c in ((-9,V[0]),(-.55,V[1]),(-.05,V[2]),(.42,V[3]),(.78,V[4])): m.put(w&(v>lo),c)
        m.put(w&(R<2.7),V[4]); m.put(w&(R<1.6),V[5])
        for i,(q,a) in enumerate(stars):
            aa=a+f/N*2*np.pi/3; # every star reaches the place of the next one a third of a turn on
            for k in range(3):
                if (i+k)%3==0 or i<3: 
                    px,py=int(16+q*np.cos(aa+k*2.0944)),int(16+q*np.sin(aa+k*2.0944)); 
                    if i<3: m.px(V[5],(px,py))
        pulse=(1+np.cos(2*np.pi*f/N))/2
        for i,(a,b) in enumerate(((7,1),(15,1),(23,1),(7,29),(15,29),(23,29),(1,7),(1,15),(1,23),(29,7),(29,15),(29,23))):
            c=V[4] if (i+f)%4==0 else V[3] if (i+f)%4 in(1,3) else V[2]; G_=[((0,0),(1,1),(0,1)),((0,0),(1,0),(1,1)),((1,0),(0,1),(0,0))][i%3]
            m.rect(a,b,a+1,b+1,'14121a'); m.px(c,*[(a+u,b+w_) for u,w_ in G_])
        for a in (1,29):
            for b in (1,29): m.rect(a,b,a+1,b+1,V[3]); m.px(V[5],(a,b))
        out[f*32:f*32+32]=m.a
    Image.fromarray(out,'RGBA').save(AW+f'block/{name}.png')
lab('labyrinth_gate',('180a34','2c1460','4a2492','7040c0','a878ec','f0deff'),1); lab('labyrinth_down',('06222a','0a3c44','146068','24908e','58ccc0','dcfff6'),2); lab('labyrinth_out',('3c2208','5c360c','8a5616','b87c26','ecb450','fff6ce'),3)
