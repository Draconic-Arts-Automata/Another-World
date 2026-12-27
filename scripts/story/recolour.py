"""Wick and Sedge: our own kobold and elder dryad in other colours; Wick carries his pack."""
import json,os,sys,tempfile
import numpy as np
from PIL import Image
import sculpt
from sculpt import Fig,ramp
R=sys.argv[1];G=R+'/'
def hsv(a):return np.asarray(Image.fromarray(a[...,:3]).convert('HSV')).astype(int)
def rgb(h):return np.asarray(Image.fromarray(np.clip(h,0,255).astype(np.uint8),'HSV').convert('RGB'))
def pack():
    f=Fig(21);M=f.mask;CAN=ramp('6a5636','806a44','967e54');LE=ramp('4a2e1c','60402a');BL=ramp('7a2e34','943c40','a84e4c');G=ramp('c8942e','ecc050','ffdf80');BLUE=ramp('2f4a6c','3f6088')
    f.bone('body',(0,8,-.4))
    f.add('body',M('tap',4.5,15,(0,4.4,4.0,2.6),(0,4.2,3.6,2.3),p=4),CAN,grain='coarse');f.add('body',M('tap',12.6,16,(0,4.3,4.3,2.9),(0,4.1,3.7,2.4),p=4),ramp('54432a','685434'))
    for x in (-2.2,2.2):f.add('body',M('box',x-.5,5,6.2,x+.5,16.2,7.4),LE)
    f.add('body',M('line',(-5,17,4.2),(5,17,4.2),1.6,1.6),BL,grain='coarse');f.paint('body',M('box',-3.4,0,-9,-2.6,99,9)&(gy>15.2),LE);f.paint('body',M('box',2.6,0,-9,3.4,99,9)&(gy>15.2),LE)
    f.add('body',M('box',-6,5,2.4,-3.9,9.5,5.6),BLUE);f.add('body',M('box',3.9,5,2.4,5.8,8.6,5.6),LE);f.add('body',M('line',(5,8,4),(5.6,14.6,4.4),.55,.55),ramp('b8b0a0','d8d0be'))  # a rolled map
    for x,y in ((-4.6,13.4),(4.6,11.2),(0,8.8)):   # bells
        z=4.4 if x else 7.4
        f.add('body',M('tap',y-1.4,y+.6,(x,z,1.15,1.15),(x,z,.6,.6)),G);f.add('body',M('box',x-.25,y-2,z-.25,x+.25,y-1.4,z+.25),LE)
    return f
gy=sculpt.gy
t=np.asarray(Image.open(G+'textures/entity/kobold.png').convert('RGBA')).copy();h=hsv(t);H,S,Vv=h[...,0],h[...,1],h[...,2]
teal=(H>100)&(H<150)&(S>40);red=((H<8)|(H>240))&(S>110);fur=(H>=8)&(H<30)&(S>60)
o=h.copy();o[teal]=np.stack([np.full(teal.sum(),27),np.clip(S[teal]*.95,0,215),np.clip(Vv[teal]*1.55+12,0,255)],1)
o[red]=np.stack([np.full(red.sum(),112),S[red]*.62,Vv[red]*.8+14],1)
o[fur]=np.stack([H[fur],S[fur]*.4,np.clip(Vv[fur]*.92+18,0,255)],1)
t[...,:3]=rgb(o);k=json.load(open(G+'geometry/kobold.json'))
T=tempfile.mkdtemp();pack().save('_pack',T);p=json.load(open(T+'/geometry/story/_pack.json'));pt=np.asarray(Image.open(T+'/textures/entity/story/_pack.png'))
s=t.shape[1]/k['texture'][0];assert s==1,s
h0=t.shape[0];W=256;HH=h0+pt.shape[0];n=np.zeros((HH,W,4),np.uint8);n[:h0,:t.shape[1]]=t;n[h0:]=pt
off=[a-b for a,b in zip(p['bones'][0]['pivot'],[b for b in k['bones'] if b['name']=='body'][0]['pivot'])]
for b in p['bones'][0]['boxes']:
    b['box']=[v+off[i%3] for i,v in enumerate(b['box'])]
    for f in b['faces'].values():f[1]+=h0
body=[b for b in k['bones'] if b['name']=='body'][0];body['boxes']+=p['bones'][0]['boxes']
k['texture']=[W,HH];k.pop('armor',None)
json.dump(k,open(R+'/geometry/story/wick.json','w'),separators=(',',':'));Image.fromarray(n).save(R+'/textures/entity/story/wick.png')
# Sedge, in the colours of late autumn
t=np.asarray(Image.open(G+'textures/entity/elder_dryad.png').convert('RGBA')).copy();h=hsv(t);H,S,Vv=h[...,0],h[...,1],h[...,2]
r=np.random.default_rng(2);noise=np.kron(r.random((t.shape[0]//4+1,t.shape[1]//4+1)),np.ones((4,4)))[:t.shape[0],:t.shape[1]]
gr=(H>50)&(H<125)&(S>50)&(t[...,3]>0);gl=gr&(Vv>185)&(S<170)
o=h.copy();leaf=gr&~gl
o[leaf]=np.stack([np.choose((noise[leaf]**1.3*4).astype(int),[17,20,24,34]),np.clip(S[leaf]*.9,0,200),np.clip(Vv[leaf]*1.35+10,0,230)],1)
o[gl]=np.stack([np.full(gl.sum(),30),np.full(gl.sum(),120),Vv[gl]],1)
t[...,:3]=np.where((t[...,3]>0)[...,None],rgb(o),t[...,:3])
k=json.load(open(G+'geometry/elder_dryad.json'));k.pop('armor',None)
json.dump(k,open(R+'/geometry/story/sedge.json','w'),separators=(',',':'));Image.fromarray(t).save(R+'/textures/entity/story/sedge.png')
g=G+'textures/entity/elder_dryad_glow.png'
if os.path.exists(g):
    q=np.asarray(Image.open(g).convert('RGBA')).copy();m=q[...,3]>0;q[m,:3]=t[m,:3] if t.shape==q.shape else q[m,:3];Image.fromarray(q).save(R+'/textures/entity/story/sedge_glow.png')
