"""Voxel people for the story: sculpted at half a pixel, meshed into few boxes, one packed texture each."""
import json,math,os,sys
import numpy as np
from PIL import Image
V=.5;X0,Y0,Z0=-16,-2,-14;NX,NY,NZ=64,100,56   # up is +y here; the front is -z
gx,gy,gz=np.meshgrid((np.arange(NX)+.5)*V+X0,(np.arange(NY)+.5)*V+Y0,(np.arange(NZ)+.5)*V+Z0,indexing='ij')
AX={"z-":(2,-1,0,1,1,1),"z+":(2,1,0,-1,1,1),"x-":(0,-1,2,-1,1,1),"x+":(0,1,2,1,1,1),"y-":(1,-1,0,1,2,-1),"y+":(1,1,0,1,2,-1)}
def hexc(h):return tuple(int(h[i:i+2],16) for i in (0,2,4))
def ramp(*h):return np.array([hexc(x) for x in h],float)
class Fig:
    def __init__(s,seed=1):
        s.b={};s.r=np.random.default_rng(seed);s.n=s.r.random((NX,NY,NZ));
        s.n2=np.kron(s.r.random((NX//2,NY//2,NZ//2)),np.ones((2,2,2)))
    def bone(s,name,pivot,parent=None):
        s.b[name]=dict(p=np.array(pivot,float),parent=parent,f=np.zeros((NX,NY,NZ),bool),c=np.zeros((NX,NY,NZ,3)),g=np.zeros((NX,NY,NZ),bool));return s
    def mask(s,kind,*a,p=2.6):
        if kind=='ell':
            c,r=a;return sum(abs((g-c[i])/r[i])**p for i,g in enumerate((gx,gy,gz)))<=1
        if kind=='box':
            x0,y0,z0,x1,y1,z1=a;return (gx>x0)&(gx<x1)&(gy>y0)&(gy<y1)&(gz>z0)&(gz<z1)
        if kind=='tap':   # tapered column: y0,y1,(cx,cz,rx,rz) low, same high
            y0,y1,lo,hi=a;t=np.clip((gy-y0)/(y1-y0),0,1);q=[lo[i]+(hi[i]-lo[i])*t for i in range(4)]
            return (gy>y0)&(gy<y1)&((abs((gx-q[0])/q[2])**p+abs((gz-q[1])/q[3])**p)<=1)
        if kind=='line':  # thick line a->b, radius ra..rb
            A,B,ra,rb=a;A=np.array(A,float);B=np.array(B,float);d=B-A;L=d@d
            t=np.clip(((gx-A[0])*d[0]+(gy-A[1])*d[1]+(gz-A[2])*d[2])/L,0,1)
            return (gx-A[0]-t*d[0])**2+(gy-A[1]-t*d[1])**2+(gz-A[2]-t*d[2])**2<=(ra+(rb-ra)*t)**2
    def colour(s,m,col,contrast=1.,grain='fine'):
        ys=gy[m];n=(s.n if grain=='fine' else s.n2)[m]
        t=(ys-ys.min())/max(ys.max()-ys.min(),1)*.45+n*.55 if len(ys) else n
        t=.5+(t-.5)*contrast
        x=np.clip(t,0,.999)*(len(col)-1);i=x.astype(int);f=(x-i)[:,None]
        c=col[i]*(1-f)+col[np.minimum(i+1,len(col)-1)]*f
        return np.round(c/4)*4
    def add(s,bone,m,col,**k):
        b=s.b[bone];b['c'][m]=s.colour(m,col,**k);b['f']|=m;b['g'][m]=False;return m
    def cut(s,bone,m):s.b[bone]['f']&=~m
    def paint(s,bone,m,col,glow=False,**k):
        b=s.b[bone];m=m&b['f'];b['c'][m]=s.colour(m,col,**k) if m.any() else 0;b['g'][m]=glow;return m
    def mirror(s,a,b):
        o=s.b[a];t=s.b[b];t['f']=o['f'][::-1].copy();t['c']=o['c'][::-1].copy();t['g']=o['g'][::-1].copy()
    def boxes(s,b):
        f=b['f'];left=f.copy();out=[]
        # the inside is solid, so boxes may be big
        idx=np.argwhere(left)
        for x,y,z in idx:
            if not left[x,y,z]:continue
            x1=x+1
            while x1<NX and left[x1,y,z]:x1+=1
            z1=z+1
            while z1<NZ and left[x:x1,y,z1].all():z1+=1
            y1=y+1
            while y1<NY and left[x:x1,y1,z:z1].all():y1+=1
            left[x:x1,y:y1,z:z1]=False;out.append((x,y,z,x1,y1,z1))
        return out
    def save(s,name,root,drop=None):
        P=np.pad
        faces=[];tree={};
        for n,b in s.b.items():
            f=P(b['f'],1);J=dict(name=n,pivot=None,boxes=[],children=[])
            par=s.b[b['parent']]['p'] if b['parent'] else np.array([0,24,0.])
            d=b['p']-par;J['pivot']=[float(d[0]),float(-d[1]),float(d[2])]
            tree[n]=J
            for x,y,z,x1,y1,z1 in s.boxes(b):
                lo=np.array([x*V+X0,y*V+Y0,z*V+Z0])-b['p'];hi=np.array([x1*V+X0,y1*V+Y0,z1*V+Z0])-b['p']
                bx=dict(box=[float(lo[0]),float(-hi[1]),float(lo[2]),float(hi[0]),float(-lo[1]),float(hi[2])],faces={})
                S=(slice(x,x1),slice(y,y1),slice(z,z1));c=b['c'][S];g=b['g'][S];F=lambda dx,dy,dz:f[x+1+dx:x1+1+dx,y+1+dy:y1+1+dy,z+1+dz:z1+1+dz]
                # texture rows run down (v = -y) or along z, columns along x or z, signs as the game reads them
                for k,sl,nb in (('z-',np.s_[:,:,0],F(0,0,-1)[:,:,0]),('z+',np.s_[:,:,-1],F(0,0,1)[:,:,-1]),('x-',np.s_[0,:,:],F(-1,0,0)[0]),('x+',np.s_[-1,:,:],F(1,0,0)[-1]),
                                ('y-',np.s_[:,-1,:],F(0,1,0)[:,-1,:]),('y+',np.s_[:,0,:],F(0,-1,0)[:,0,:])):
                    if nb.all():continue
                    C=c[sl];G=g[sl]           # [u-axis, v-axis] with v=y up, or v=z
                    if k[0]=='x':C=C.transpose(1,0,2);G=G.T   # -> [z,y]
                    if k[0] in 'xz':C=C[:,::-1];G=G[:,::-1]   # y up -> rows down
                    C=C.transpose(1,0,2);G=G.T                # rows, columns
                    if AX[k][3]<0:C=C[:,::-1];G=G[:,::-1]
                    if AX[k][5]<0:C=C[::-1];G=G[::-1]
                    faces.append((C,G,bx['faces'],k))
                J['boxes'].append(bx)
        # shelves, equal tiles shared
        seen={};W=256
        order=sorted(range(len(faces)),key=lambda i:(-faces[i][0].shape[0],-faces[i][0].shape[1]))
        x=y=h=0;place=[]
        for i in order:
            C,G,into,k=faces[i];key=(C.shape,C.astype(np.uint8).tobytes(),G.tobytes())
            if key not in seen:
                H,Wd=C.shape[:2]
                if x+Wd>W:x=0;y+=h;h=0
                seen[key]=(x,y);place.append((x,y,C,G));x+=Wd;h=max(h,H)
            into[k]=[seen[key][0],seen[key][1],C.shape[1],C.shape[0]]
        Hh=((y+h+15)//16)*16;tex=np.zeros((Hh,W,4),np.uint8);gl=np.zeros_like(tex)
        for x,y,C,G in place:
            a=tex[y:y+C.shape[0],x:x+C.shape[1]];a[...,:3]=C;a[...,3]=255
            if G.any():
                q=gl[y:y+C.shape[0],x:x+C.shape[1]];q[G]=np.concatenate([C[G],np.full((G.sum(),1),255)],1)
        bones=[]
        for n,b in s.b.items():(tree[b['parent']]['children'] if b['parent'] else bones).append(tree[n])
        def clean(b):
            for c in b['children']:clean(c)
            if not b['children']:del b['children']
        for b in bones:clean(b)
        os.makedirs(root+'/geometry/story',exist_ok=True);os.makedirs(root+'/textures/entity/story',exist_ok=True)
        json.dump(dict(texture=[W,Hh],bones=bones),open(f'{root}/geometry/story/{name}.json','w'),separators=(',',':'))
        Image.fromarray(tex).save(f'{root}/textures/entity/story/{name}.png')
        if gl.any():Image.fromarray(gl).save(f'{root}/textures/entity/story/{name}_glow.png')
        print(name,sum(len(t['boxes']) for t in tree.values()),'boxes',W,Hh)

SKIN=ramp('b98468','d09a7a','e2b293','ecc4a6');INK=ramp('17141a','221e26');WHITE=ramp('d9d5cc','f4f1ea')
def limbs(f,*names):
    for a,b in names:f.mirror(a,b)
def eyes(f,y,z,iris,dx=1.75,w=1,h=1.5,white=True,glow=False):
    for s in (-1,1):
        c=s*dx
        if white:f.paint('head',f.mask('box',c-w,y,z-1.2,c+w,y+h,z+1.2),WHITE)
        i=c-s*.25
        f.paint('head',f.mask('box',i-.75,y,z-1.2,i+.75,y+h,z+1.2),iris,glow=glow)
        if not glow:f.paint('head',f.mask('box',i-.5,y+.01,z-1.2,i+.25,y+h/2,z+1.2),INK)

def tamsin():
    f=Fig(5);M=f.mask
    HAIR=ramp('4a2618','6b3520','8a4a28','a35f34');CARD=ramp('3e6b63','4c8076','5d968a','6ea89b');SHIRT=ramp('d8d0be','ece6d6');JEANS=ramp('2c3a58','36486c','43577e');BAG=ramp('5a3820','744a2a','8c5d36')
    f.bone('body',(0,24,0)).bone('head',(0,23.5,0)).bone('right_arm',(-4.6,22,0)).bone('left_arm',(4.6,22,0)).bone('right_leg',(-1.9,12,0)).bone('left_leg',(1.9,12,0))
    f.add('left_leg',M('tap',0,12.5,(1.9,.1,1.6,1.7),(1.9,0,2.0,2.1)),JEANS)
    f.add('left_leg',M('box',.3,-.1,-2.8,3.6,1.6,1.8)&M('ell',(1.95,.4,-.4),(1.8,1.8,2.6)),ramp('6a2f2f','8a3d3a','a4524a'));f.paint('left_leg',M('box',0,-1,-9,9,.5,9),ramp('d8d0c0','eee8da'))
    f.mirror('left_leg','right_leg')
    f.add('body',M('tap',11,23.5,(0,0,3.6,2.3),(0,0,3.9,2.3)),SHIRT)
    # cardigan, open in front, a little long
    f.add('body',M('tap',9,23.6,(0,.2,4.5,3.0),(0,.1,4.4,2.8))&~M('box',-1.5,0,-9,1.5,99,-1),CARD,grain='coarse')
    for y in np.arange(9.5,23,1.5):f.paint('body',M('box',-9,y,-9,9,y+.5,9)&M('tap',9,23.6,(0,.2,4.5,3.0),(0,.1,4.4,2.8))&~M('box',-1.5,0,-9,1.5,99,-1),ramp('355c55','437269'))
    f.paint('body',(M('box',1.5,9,-9,2.1,23,-1)|M('box',-2.1,9,-9,-1.5,23,-1)),ramp('7fb8aa','8cc4b6'))
    f.add('body',M('box',-1,20.5,-2.8,1,23,-2)&M('ell',(0,21.8,-2.3),(1,1.4,1)),ramp('b0413a','c85a4c'))   # tie-bow
    # strap and satchel
    f.add('body',M('line',(-3.6,23,-1.8),(4.6,12.5,-2.6),.55,.55),BAG);f.add('body',M('line',(-3.6,23,1.8),(4.6,12.5,2.6),.55,.55),BAG);f.add('body',M('ell',(-3.6,23.4,0),(.8,.7,2.2)),BAG)
    f.add('body',M('box',4,7.5,-3,6.5,13,3),BAG);f.add('body',M('box',4.5,10.2,-3.3,7,13.3,3.3),ramp('6a4426','875833','9b6a42'));f.paint('body',M('box',6,10.5,-.5,8,11.5,.5),ramp('d9b24a','eccb6a'))
    f.add('body',M('box',4.6,13,-2.4,5.9,14.5,2.2),ramp('d8cda8','efe6c6'));f.paint('body',M('box',5,13,-3,5.5,15,3),ramp('9a4038','b04a40'))
    f.add('left_arm',M('tap',13,23,(5.3,0,1.45,1.6),(5.2,0,1.6,1.8)),CARD,grain='coarse');f.paint('left_arm',M('box',0,13,-9,9,14,9),ramp('355c55','437269'));f.add('left_arm',M('tap',11,13.2,(5.3,0,1.2,1.4),(5.3,0,1.2,1.4)),SKIN)
    f.mirror('left_arm','right_arm')
    # head
    f.add('head',M('tap',22.8,25,(0,0,1.5,1.5),(0,0,1.5,1.5)),SKIN);f.add('head',M('ell',(0,28,0),(3.8,4.2,3.7),p=4),SKIN,contrast=.6)
    f.paint('head',M('box',-9,24,-9,9,25.2,9),ramp('c08c70','cf9a7c'))
    hair=(M('ell',(0,28.9,.5),(4.5,4.2,4.3),p=3)&~M('box',-3.0,0,-9,3.0,29.8,-1.8))
    f.add('head',hair,HAIR,grain='coarse');f.add('head',M('box',-4.2,29.8,-4.3,1.2,31.6,-3)&M('ell',(-1,30,-2),(4,2.6,2.6)),HAIR)
    f.add('head',M('ell',(0,31.2,4.4),(2.3,2.3,2.2)),HAIR,grain='coarse');f.add('head',M('line',(-3,33,5.6),(3,30,4.4),.4,.4),ramp('d9b24a','eccb6a'))  # bun with a pencil
    f.add('head',M('line',(3.9,28.5,-2.6),(4,24.6,-2.4),.7,.4),HAIR);f.add('head',M('line',(-3.9,28.5,-2.6),(-4,25.2,-2.4),.7,.4),HAIR)
    eyes(f,27.0,-3.6,ramp('4f7a52','6a9a68'))
    f.paint('head',M('box',-2.8,28.9,-9,-.9,29.3,-1)|M('box',.9,28.9,-9,2.8,29.3,-1),HAIR);f.paint('head',M('box',-1,25.0,-9,1,25.5,-1),ramp('a8604e','b86c58'));f.add('head',M('box',-.5,26,-4.4,.5,27,-3),SKIN)
    G=ramp('2a2224','3a2e30')   # glasses stand off the face
    for c in (-1.9,1.9):f.add('head',M('box',c-1.6,26.4,-4.6,c+1.6,29,-4.05)&~M('box',c-1.1,26.9,-9,c+1.1,28.5,9),G)
    f.add('head',M('box',-.5,27.7,-4.6,.5,28.2,-4.05),G)
    for c in (-3.7,3.7):f.add('head',M('box',c-.3,27.7,-4.6,c+.3,28.2,0),G)
    return f

def dunmara():
    f=Fig(7);M=f.mask
    HAIR=ramp('8a2f16','a93f1c','c85424','de6e34');LEA=ramp('3a2418','4e3222','644230');SH=ramp('6b6f78','83878f','9a9ea5');IRON=ramp('4a4d55','6a6e78','8c909a','b4b8c0');SK=ramp('a86f50','c48662','d69a76','e2ab88');GOLD=ramp('a8752a','d09a3c','eec064')
    f.bone('body',(0,17.5,0)).bone('head',(0,16.8,0)).bone('right_arm',(-4.9,16,0)).bone('left_arm',(4.9,16,0)).bone('right_leg',(-2.3,7,0)).bone('left_leg',(2.3,7,0))
    f.add('left_leg',M('tap',2,7.5,(2.4,0,1.9,2.1),(2.3,0,2.3,2.4)),ramp('4a4038','5c5046','6c5e52'));f.add('left_leg',M('tap',-.1,3,(2.5,-.4,2.3,3.0),(2.5,0,2.2,2.4)),LEA);f.paint('left_leg',M('box',0,-1,-9,9,1.1,-2),IRON);f.paint('left_leg',M('box',0,2.4,-9,9,3,9),GOLD)
    f.mirror('left_leg','right_leg')
    f.add('body',M('tap',6.5,17.5,(0,0,4.5,3.1),(0,0,4.4,2.9)),SH,grain='coarse');f.add('body',M('ell',(0,14.4,-2.2),(3.4,2.2,1.9)),SH)
    f.add('body',M('box',-3.4,3.2,-4.1,3.4,16.6,-2.4)|M('ell',(0,14,-2.6),(3,2.2,2)),LEA,grain='coarse');f.add('body',M('tap',4,8,(0,0,4.9,3.5),(0,0,4.6,3.2))&(gz>-3.4),LEA)
    for a in ((-2.8,16.5),(2.8,16.5)):f.add('body',M('line',(a[0],a[1],-2.9),(a[0]*.7,17.6,1.5),.5,.5),ramp('704a30','85593c'))
    f.add('body',M('tap',7.5,9.2,(0,0,5,3.7),(0,0,5,3.7)),ramp('2e1c12','3e281a'));f.add('body',M('box',-1.3,7.2,-4.6,1.3,9.6,-3.4),GOLD);f.paint('body',M('box',-.6,7.9,-9,.6,8.9,-4),LEA)
    f.add('body',M('line',(-4.6,8.6,-1.8),(-5.2,4.4,-2.4),.5,.5),ramp('8a6238','a87c4a'));f.add('body',M('box',-6.4,3.2,-3.4,-4.2,4.7,-1.4),IRON)   # tongs hammer at the belt
    f.add('body',M('box',4.6,5,-1.8,6,8.6,1.4),LEA);f.paint('body',M('box',-2.6,5,-9,2.6,5.4,-3),ramp('83583a','986a48'))
    f.add('left_arm',M('tap',9.6,17.4,(5.8,0,1.6,1.8),(5.6,0,2.0,2.2)),SH,grain='coarse');f.add('left_arm',M('tap',7.8,12,(5.9,0,1.8,2.0),(5.9,0,1.6,1.8)),SK);f.paint('left_arm',M('box',0,11.4,-9,9,12.4,9),ramp('54585f','666a72'))
    f.add('left_arm',M('tap',7.4,10.6,(5.9,0,2.1,2.3),(5.9,0,2.0,2.2)),LEA);f.add('left_arm',M('ell',(5.9,6.7,-.1),(1.7,1.6,1.8)),SK);f.paint('left_arm',M('box',0,10,-9,9,10.6,9),GOLD)
    f.mirror('left_arm','right_arm')
    f.add('head',M('ell',(0,20.6,0),(4.1,4.0,3.8),p=3.6),SK,contrast=.7)
    f.add('head',M('ell',(0,21.8,.7),(4.6,3.7,4.2),p=3)&~M('box',-3.3,0,-9,3.3,22.4,-1.5),HAIR,grain='coarse');f.add('head',M('box',-3.6,22.6,-4.5,3.6,24.6,-2.5)&M('ell',(0,22.6,-1.5),(4.2,2.4,3.1)),HAIR,grain='coarse')
    for sx in (-1,1):   # braids over the shoulders, gold rings
        for i,(y,x) in enumerate(((19,4.4),(17.2,4.7),(15.4,4.6),(13.6,4.3))):f.add('head',M('ell',(sx*x,y,-2.2),(1.25,1.2,1.25)),HAIR)
        f.add('head',M('tap',12.0,13.0,(sx*4.2,-2.3,1,1),(sx*4.2,-2.3,1,1)),GOLD);f.add('head',M('ell',(sx*4.2,11.3,-2.4),(.9,1.1,.9)),HAIR)
    f.paint('head',M('box',-2.8,21.7,-9,-.8,22.3,-1)|M('box',.8,21.7,-9,2.8,22.3,-1),HAIR)
    eyes(f,20.0,-3.7,ramp('3a5a78','507694'));f.add('head',M('ell',(0,19.4,-3.9),(1.0,1.0,1.1)),ramp('c07a5c','d08c6c'));f.paint('head',M('box',-1.2,17.9,-9,1.2,18.3,-1),ramp('8a4a38','9a5644'));
    f.paint('head',M('box',-3.3,18.4,-9,-2,19.6,-1)|M('box',2.4,17.8,-9,3.4,18.6,-1),ramp('5a4a42','6e5a4e'))   # soot
    BR=ramp('5a3c1e','7a5228','96683a');f.add('head',M('tap',23.1,24.2,(0,.3,4.85,4.5),(0,.4,4.7,4.3),p=3)&~M('tap',0,99,(0,.4,3.9,3.6),(0,.4,3.9,3.6)),BR)   # goggles pushed up
    for c in (-1.8,1.8):f.add('head',M('box',c-1.5,22.7,-5.4,c+1.5,25,-4),GOLD);f.paint('head',M('box',c-.8,23.3,-9,c+.8,24.4,-5),ramp('5fa8b8','9adbe0'))
    return f

def oszra():
    f=Fig(9);M=f.mask
    SK=ramp('7a2f36','96404a','ac5058','bf626a');HAIR=ramp('16131c','242030','343046');ARM=ramp('2c2f3a','3b3f4d','4e5364','656b7e');TR=ramp('a8803a','c9a052','e4c070');CL=ramp('2a4a6e','34608c','3f74a6');LEA=ramp('352620','48352c','5c463a');BONE=ramp('cfc4a8','e6dcc2','f3ecd8')
    f.bone('body',(0,27,0)).bone('head',(0,27.4,0)).bone('right_arm',(-5.8,25.4,0)).bone('left_arm',(5.8,25.4,0)).bone('right_leg',(-2.3,14,0)).bone('left_leg',(2.3,14,0))
    f.add('left_leg',M('tap',0,14.5,(2.4,.1,1.9,2.0),(2.3,0,2.5,2.6)),LEA);f.add('left_leg',M('tap',-.1,7.4,(2.4,-.2,2.2,2.6),(2.4,-.1,2.3,2.5)),ARM,grain='coarse');f.add('left_leg',M('ell',(2.4,7.6,-1.6),(1.9,1.7,1.7)),ARM);f.paint('left_leg',M('box',0,6.6,-9,9,7.1,9)|M('box',0,.9,-9,9,1.4,9),TR);f.add('left_leg',M('box',.6,-.1,-3.6,4.2,1.5,-1)&M('ell',(2.4,0,-1.6),(1.9,1.8,2.2)),ARM)
    f.mirror('left_leg','right_leg')
    f.add('body',M('tap',13,27.4,(0,0,4.0,2.8),(0,0,5.2,3.2)),LEA);f.add('body',M('tap',18,27.2,(0,0,4.6,3.3),(0,0,5.4,3.6)),ARM,grain='coarse');f.add('body',M('ell',(0,23.4,-2.4),(4.4,2.7,1.9)),ARM)
    f.paint('body',M('box',-9,17.9,-9,9,18.6,9),TR);f.paint('body',M('box',-.4,18,-9,.4,27,-1),TR);f.paint('body',M('box',-9,26.6,-9,9,27.4,9),TR)
    f.add('body',M('tap',9,14.6,(0,0,5.4,3.6),(0,0,4.6,3.2))&~M('box',-1.2,0,-9,1.2,12.6,-1),ARM,grain='coarse')   # tassets
    for y in (9.2,11.6,14):f.paint('body',M('box',-9,y,-9,9,y+.5,9),TR)
    f.add('body',M('box',-1.7,5.5,-4.1,1.7,14.5,-3.1),CL);f.paint('body',M('box',-1.7,5.5,-9,1.7,6.1,0),TR);f.paint('body',M('box',-.6,9,-9,.6,12,-3)|M('box',-1.2,10,-9,1.2,11,-3),BONE)   # the mark of Vell on the cloth
    f.add('body',M('box',-5,2.5,3.4,5,27,4.4)&(abs(gx)<3.6+(27-gy)*.075),CL,grain='coarse');f.paint('body',M('box',-9,2.4,3,9,3.6,9),ramp('223c5a','2a4a6e'));f.cut('body',(gy<4)&(gz>3)&(f.n2>.55))
    f.add('body',M('line',(-5,27,1),(5,27,1),1.3,1.3),CL);f.add('body',M('ell',(3.4,26.4,-3.3),(1,1,.8)),TR)
    f.add('body',M('line',(-5.4,24,5.4),(5.6,7,5.2),.7,.7),LEA);f.add('body',M('line',(-7.6,27.6,5.4),(-5.4,24,5.4),.5,.55),BONE);f.add('body',M('ell',(-5.6,24.3,5.4),(1.2,1.2,.7)),TR)   # sword on her back
    f.add('body',M('line',(5.4,17.5,-1.6),(6.6,13.6,-2.6),.6,1.3),BONE);f.paint('body',M('box',5,15.8,-9,9,16.4,0),TR)                                                             # the horn
    f.add('left_arm',M('tap',13,27,(6.9,0,1.7,1.9),(6.8,0,1.9,2.1)),SK);f.add('left_arm',M('tap',12,19,(6.95,0,2.0,2.2),(6.95,0,2.1,2.3)),ARM,grain='coarse');f.paint('left_arm',M('box',0,18.3,-9,9,19,9)|M('box',0,12,-9,9,12.6,9),TR);f.add('left_arm',M('ell',(6.95,11.4,0),(1.6,1.7,1.8)),SK)
    f.add('left_arm',M('ell',(7.1,26,0),(2.8,2.5,3.1))&(gy>23.9),ARM);f.add('left_arm',M('ell',(7.4,24.4,0),(2.5,2.0,2.8))&(gy>22.4)&(gy<24.6),ARM);f.paint('left_arm',M('box',0,23.9,-9,11,24.4,9)|M('box',0,22.4,-9,11,22.9,9),TR)
    f.mirror('left_arm','right_arm')
    f.add('head',M('tap',26.5,28.8,(0,.2,1.9,1.9),(0,.2,1.9,1.9)),SK);f.add('head',M('ell',(0,31.8,0),(3.8,4.2,3.7),p=3.8),SK,contrast=.7)
    f.add('head',M('ell',(0,32.8,.7),(4.4,4.0,4.1),p=3)&~M('box',-2.9,0,-9,2.9,33.7,-1.7),HAIR,grain='coarse');f.add('head',M('ell',(0,36.4,2.6),(1.9,1.8,2)),HAIR);f.add('head',M('line',(0,36.6,3.6),(.6,24.5,6.0),1.7,.9),HAIR,grain='coarse');f.add('head',M('tap',35.2,36,(0,2.6,1.7,1.9),(0,2.6,1.7,1.9)),TR)
    for sx in (-1,1):
        f.add('head',M('line',(sx*1.9,35.2,-2.8),(sx*2.7,38.2,-3.9),.95,.75),ramp('5a3a34','7a5648'));f.add('head',M('line',(sx*2.7,38.2,-3.9),(sx*2.5,40.8,-3.4),.75,.35),BONE);f.add('head',M('ell',(sx*4,31.2,.4),(.7,1.2,.9)),SK)
    eyes(f,30.8,-3.6,ramp('d9a030','f0c050'));f.paint('head',M('box',-3,32.4,-9,-.8,33,-1)|M('box',.8,32.4,-9,3,33,-1),HAIR);f.add('head',M('box',-.6,29.8,-4.3,.6,31,-3),SK);f.paint('head',M('box',-1.4,28.6,-9,1.4,29,-1),ramp('4e1c22','5e242a'))
    f.add('head',M('box',-1.6,28.8,-4.1,-1,29.6,-3.2)|M('box',1,28.8,-4.1,1.6,29.6,-3.2),BONE);f.paint('head',M('line',(2.9,34,-3.6),(2.2,29,-3.6),.35,.35),ramp('d8909a','e0a0a8'))   # scar
    return f

def hollow():
    f=Fig(11);M=f.mask
    P=ramp('8f949e','a9aeb8','c2c6ce','d6d9de');R=ramp('3c4048','4c515b','5e646f','717884')
    f.bone('body',(0,24,0)).bone('head',(0,24,0)).bone('right_arm',(-4.4,22.5,0)).bone('left_arm',(4.4,22.5,0)).bone('right_leg',(-1.8,12,0)).bone('left_leg',(1.8,12,0))
    f.add('left_leg',M('tap',-.1,12.5,(1.9,.2,1.0,1.1),(1.8,0,1.6,1.7)),P);f.mirror('left_leg','right_leg')
    f.add('body',M('tap',4,24,(0,.3,5.2,3.8),(0,0,3.5,2.0)),R,grain='coarse');f.cut('body',(gy<11)&(np.repeat(np.repeat(f.r.random((NX//3+1,1,NZ//3+1)),3,0),3,2)[:NX,:,:NZ]*9+2.5>gy-1))
    f.cut('body',M('tap',0,11,(0,.3,4.2,2.9),(0,.2,3.6,2.2)));f.paint('body',M('box',-9,0,-9,9,99,9)&(f.n2>.86),ramp('2c2f36','363a42'))
    f.add('body',M('line',(-3,23,-1),(3,14,-2.6),.6,.6),ramp('565b66','686e7a'))
    f.add('left_arm',M('tap',15,24,(5.0,.2,1.8,2.0),(4.8,0,1.6,1.7)),R,grain='coarse');f.cut('left_arm',(gy<18)&(f.n2*3+14.6>gy));f.add('left_arm',M('tap',8.5,17,(5.1,0,.8,.9),(5,0,1.0,1.1)),P)
    for x in (4.3,5.1,5.9):f.add('left_arm',M('line',(x,9,-.2),(x+(x-5.1)*.4,5.6,-.9),.42,.3),P)
    f.mirror('left_arm','right_arm')
    f.add('head',M('tap',23,25.5,(0,.2,1.2,1.2),(0,.2,1.3,1.3)),P);f.add('head',M('ell',(0,28.2,0),(3.5,4.1,3.5),p=3.2),P,contrast=.35)
    f.add('head',M('ell',(0,28.9,.6),(4.2,4.5,4.0),p=3)&~M('ell',(0,28,-3.6),(3.2,4.2,3.4),p=3),R,grain='coarse');f.add('head',M('tap',22.8,25.2,(0,.2,4.3,2.9),(0,.4,3.7,3.2)),R,grain='coarse')
    # no face: only where eyes and a mouth would be, the surface is a little smoothed in
    f.paint('head',M('box',-2.6,27.6,-9,-.9,28.9,-1)|M('box',.9,27.6,-9,2.6,28.9,-1),ramp('9498a4','9ea2ae'));f.paint('head',M('box',-1.1,25.6,-9,1.1,26.1,-1),ramp('9a9eaa','a2a6b2'))
    return f

def avarel(kneel=False):
    f=Fig(13);M=f.mask
    C=ramp('4a4438','5e5747','736b57','878068');D=ramp('3a352c','474135');SK=ramp('b8a890','cdbda4','ddcfb8');HAIR=ramp('c9c6bc','dcd9d0','efede6');G=ramp('d8b04a','f0d070','ffe9a0');SH=ramp('aaa28c','bdb59e')
    lo=8. if kneel else 0.
    f.bone('body',(0,30-lo,0)).bone('head',(0,30.4-lo,0)).bone('right_arm',(-5,28.4-lo,0)).bone('left_arm',(5,28.4-lo,0)).bone('right_leg',(-2,15-lo,0)).bone('left_leg',(2,15-lo,0))
    global gy;up=gy;gy=gy+lo
    BO=ramp('2e261e','3c3228')
    if kneel:
        gy=up
        f.add('left_leg',M('tap',5,7.6,(2.1,-3.2,1.8,3.8),(2.1,-3,1.8,3.8)),D);f.add('left_leg',M('tap',-.1,6.5,(2.1,-6,1.5,1.7),(2.1,-5.6,1.7,1.8)),D);f.add('left_leg',M('ell',(2.1,.6,-6.6),(1.6,1.4,2.3))&(gy>0),BO)
        f.add('right_leg',M('tap',-.1,7.6,(-2.1,-.6,1.7,1.9),(-2,0,1.8,2)),D);f.add('right_leg',M('ell',(-2.1,1.4,4),(1.6,1.5,4.4))&(gy>0),BO)
        gy=up+lo
    else:
        f.add('left_leg',M('tap',0,15.5,(2.1,.1,1.4,1.6),(2,0,1.9,2)),D);f.add('left_leg',M('ell',(2.1,1,-.5),(1.6,1.7,2.4))&(gy>-.1),BO);f.mirror('left_leg','right_leg')
    f.add('body',M('tap',14,30.2,(0,0,3.8,2.4),(0,0,4.4,2.5)),SH)
    # the coat: long, open in front, mended many times
    coat=M('tap',3.5,30.4,(0,.8,6.0,4.4),(0,.1,4.9,3.0))&~M('tap',0,17,(0,.5,4.6,3.2),(0,0,3.6,2.3))&~(M('box',-1.1,0,-9,1.1,99,-.5)|((abs(gx)<1.1+(17-gy)*.17)&(gz<0)&(gy<17)))
    if kneel:coat&=(gy>8.05)
    f.add('body',coat,C,grain='coarse')
    f.cut('body',(gy<6.5)&(np.repeat(np.repeat(f.r.random((NX//2,1,NZ//2)),2,0),2,2)*4+3>gy))
    for a in ((-4.6,-9,11,2,14),(2.6,-9,8.6,5,11),(-5,0,18,-2,21),(1,1,9,4,12.5),(-9,-2,7,-3,9.5)):f.paint('body',M('box',a[0],a[2],a[1],a[3],a[4],9)&coat&((gz<0) if a[1]<-5 else (gz>0)),f.b and [ramp('6a5238','7c6246'),ramp('4a5648','5a6856'),ramp('5a4a52','6c5a62')][int(abs(a[0]))%3])
    f.add('body',M('box',2,16.4,-3.9,4.4,19,-2.6),C);f.paint('body',M('box',1.8,18.6,-9,4.6,19,-2),ramp('c9b070','d8c284'))   # the pocket sewn shut
    f.add('body',(M('line',(-1.4,29.6,-2.6),(-1.7,20,-3.4),.7,.6)|M('line',(1.4,29.6,-2.6),(1.7,20,-3.4),.7,.6)),D)
    f.add('body',M('tap',28.8,32.2,(0,.6,4.6,3.2),(0,.9,4.0,3.2))&~M('tap',0,99,(0,.2,3.1,2.3),(0,.2,3.1,2.3))&~M('box',-2,0,-9,2,99,-.5),D,grain='coarse')   # collar
    f.add('left_arm',M('tap',15.5,29.8,(5.9,.1,1.9,2.1),(5.7,0,1.8,2.0)),C,grain='coarse');f.paint('left_arm',M('box',0,15,-9,9,17,9),D);f.paint('left_arm',M('box',5,22.4,-9,9,24.4,0),ramp('6a5238','7c6246'));f.add('left_arm',M('tap',13.4,15.6,(5.9,0,1.2,1.4),(5.9,0,1.2,1.4)),SK)
    for x in (5.0,5.8,6.6):f.add('left_arm',M('line',(x,13.6,-.2),(x,11.4,-.7),.42,.35),SK)
    f.mirror('left_arm','right_arm')
    for x,y,z in ((5.2,19.4,-2.3),(6.4,17.6,-2.2),(5.6,25.6,-2.1),(7.4,20.5,-1)):f.paint('left_arm',M('box',x-.5,y-.5,z-.8,x+.5,y+.5,z+.8),G,glow=True)
    # names he took crawl over the coat as light
    r=np.random.default_rng(3)
    for i in range(26):
        y=r.uniform(8,28);x=r.uniform(-4.5,4.5);n=r.integers(2,5);fr=r.random()<.55
        for j in range(n):
            f.paint('body',M('box',x+j*.9,y,-9 if fr else 1,x+j*.9+.5,y+r.choice([.5,1,1]),-1 if fr else 9)&coat,G,glow=True)
    f.add('head',M('tap',29.6,32.4,(0,.2,1.4,1.5),(0,.2,1.5,1.6)),SK);f.add('head',M('ell',(0,35,0),(3.5,4.2,3.5),p=3.4),SK,contrast=.6)
    f.add('head',M('ell',(0,35.8,.8),(4.1,4.1,3.9),p=2.8)&~M('box',-2.6,0,-9,2.6,37.2,-1.5),HAIR,grain='coarse');f.add('head',M('tap',28.5,35,(0,2.8,3.4,1.5),(0,2.2,3.9,2.2)),HAIR,grain='coarse');f.cut('head',(gy<30.5)&(gz>1)&(f.n2>.5))
    for sx in (-1,1):f.add('head',M('line',(sx*3.6,37,-2.4),(sx*3.7,30.8,-2.2),.8,.45),HAIR)
    f.paint('head',M('box',-2.8,34.0,-9,-.6,35.3,-1)|M('box',.6,34.0,-9,2.8,35.3,-1),ramp('6a5a4c','7a6a5a'));eyes(f,34.2,-3.4,G,white=False,h=.9,glow=not kneel)
    f.paint('head',M('box',-2.8,35.6,-9,-.8,36,-1)|M('box',.8,35.6,-9,2.8,36,-1),HAIR);f.add('head',M('box',-.5,32.9,-4.1,.5,34.4,-2.8),SK);f.paint('head',M('box',-1.1,31.9,-9,1.1,32.3,-1),ramp('8a7260','987e6a'))
    if kneel:
        gy=up;return f
    # a ring of torn letters stands behind him
    for i in range(30):
        a=i/30*2*math.pi
        if i%6==5:continue
        f.add('body',M('box',math.cos(a)*7.4-.45,29.5+math.sin(a)*7.4-.45-(i%2)*.4,6.2,math.cos(a)*7.4+.45,29.5+math.sin(a)*7.4+.45+(i%3)*.4,7),G);f.b['body']['g'][M('box',math.cos(a)*7.4-1,29.5+math.sin(a)*7.4-1.6,6.2,math.cos(a)*7.4+1,29.5+math.sin(a)*7.4+1.6,7)]=True
    gy=up
    return f
if __name__=='__main__':
    root=sys.argv[1]
    for n in sys.argv[2:] or ['tamsin','dunmara','oszra','hollow','avarel','avarel_kneels']:
        (avarel(True) if n=='avarel_kneels' else globals()[n]()).save(n,root)
