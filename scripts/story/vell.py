"""Vell: writes the structure file (hall, cellar, houses) for data/<mod>/worldgen/structure/vell.json"""
import json,sys,string
AIR='minecraft:air'
POOL=[c for c in string.ascii_letters+string.digits+'!#$%&()*+,-./:;<=>?@[]^_{|}~' if c not in 'SsC']
class G:
    def __init__(s,w,h,d):s.w,s.h,s.d=w,h,d;s.g={}
    def set(s,x,y,z,b):
        assert 0<=x<s.w and 0<=y<s.h and 0<=z<s.d,(x,y,z,b);s.g[x,y,z]=b if ':' in b or b=='' else 'minecraft:'+b
    def box(s,x0,y0,z0,x1,y1,z1,b):
        for x in range(x0,x1+1):
            for y in range(y0,y1+1):
                for z in range(z0,z1+1):s.set(x,y,z,b)
    def get(s,*p):return s.g.get(p,'')
    def json(s):
        key={};L=[]
        for y in range(s.h):
            L.append([])
            for z in range(s.d):
                r=''
                for x in range(s.w):
                    b=s.g.get((x,y,z),'')
                    if not b:r+=' '
                    elif b.startswith('minecraft:chest'):key['C']=b;r+='C'
                    else:
                        c=next((c for c,v in key.items() if v==b and c!='C'),None)
                        if c is None:c=POOL[len([k for k in key if k!='C'])];key[c]=b
                        r+=c
                L[-1].append(r)
        return dict(key=key,layers=L)
def st(b,f,half='bottom',shape='straight'):return f'{b}_stairs[facing={f},half={half},shape={shape}]'
def gable(g,x0,x1,z0,z1,y,roof,wall,cap):
    """ridge along z; overhang by one on every side"""
    w=x1-x0;n=w//2+1
    for i in range(n+1):
        a,b=x0-1+i,x1+1-i
        if a>b:break
        for z in range(z0-1,z1+2):
            if a==b:g.set(a,y+i-0,z,cap)
            else:g.set(a,y+i,z,st(roof,'east'));g.set(b,y+i,z,st(roof,'west'))
        if a<b:
            for z in (z0,z1):
                for x in range(a+1,b):g.set(x,y+i,z,wall)
            for z in range(z0+1,z1):
                for x in range(a+1,b):g.set(x,y+i,z,AIR)
def house(w,d,floors,wood,wall,roof,kind):
    W,D=w+4,d+4;top=1+floors*4;H=top+w//2+3
    g=G(W,H,D);x0,z0,x1,z1=2,2,W-3,D-3;log=f'stripped_{wood}_log[axis=y]';pl=wood+'_planks'
    g.box(x0,0,z0,x1,0,z1,'cobblestone');g.box(x0+1,0,z0+1,x1-1,0,z1-1,pl)
    for f in range(floors):
        y=1+f*4
        g.box(x0,y,z0,x1,y+2,z1,AIR)
        for x in range(x0,x1+1):
            for z in range(z0,z1+1):
                if x in(x0,x1) or z in(z0,z1):
                    for k in range(3):g.set(x,y+k,z,'cobblestone' if k==0 and f==0 else wall)
                    if (x in(x0,x1)) and (z in(z0,z1)):
                        for k in range(3):g.set(x,y+k,z,log)
        g.box(x0,y+3,z0,x1,y+3,z1,pl)
        for x in range(x0,x1+1):
            for z in(z0,z1):g.set(x,y+3,z,f'stripped_{wood}_log[axis=x]')
        for z in range(z0+1,z1):
            for x in(x0,x1):g.set(x,y+3,z,f'stripped_{wood}_log[axis=z]')
        mid=(z0+z1)//2;mx=(x0+x1)//2
        for (x,z) in ((x0,mid),(x1,mid)):g.set(x,y+1,z,'glass_pane')
        for x in ((x0+x0+2)//2+0,x1-1):g.set(x,y+1,z1,'glass_pane') if (f or abs(x-mx)>1) else None
        if f:g.set(mx,y+1,z1,'glass_pane')
        g.set(mx,y+1,z0,'glass_pane')
    mx=(x0+x1)//2;top=floors*4
    gable(g,x0,x1,z0,z1,top,roof,pl,roof+'_slab[type=bottom]')
    g.box(x0+1,top,z0+1,x1-1,top,z1-1,pl)
    g.set(mx,1,z1,f'{wood}_door[half=lower,facing=south,hinge=left,open=true]');g.set(mx,2,z1,f'{wood}_door[half=upper,facing=south,hinge=left,open=true]')
    g.set(mx,0,z1+1,'cobblestone');g.box(mx,1,z1+1,mx,2,z1+1,AIR)
    g.set(mx-1,3,z1+1,'lantern[hanging=true]')   # under the eaves; the story's town lamps still burn
    # inside: everything as it was left
    a,b,n,s=x0+1,x1-1,z0+1,z1-1
    g.set(a,1,n,'red_bed[part=head,facing=north]');g.set(a,1,n+1,'red_bed[part=foot,facing=north]')
    g.set(b,1,n,'furnace[facing=west]' if kind!='smith' else 'blast_furnace[facing=west]')
    tz=(n+s)//2+ (1 if d>6 else 0)
    if w>6:
        g.set(mx,1,tz-1,wood+'_fence');g.set(mx,2,tz-1,'white_carpet' if kind!='smith' else 'gray_carpet');g.set(mx-1,1,tz-1,st(wood,'west'));g.set(mx+1,1,tz-1,st(wood,'east'))
    g.set(mx,2,n,'potted_dead_bush') if g.get(mx,1,n) and g.get(mx,1,n)!='minecraft:air' else g.set(mx,1,n,'bookshelf')
    g.set(b,1,s,{'smith':'anvil[facing=north]','baker':'composter[level=3]','weaver':'loom[facing=west]'}.get(kind,'barrel[facing=up]'))
    if kind in('smith','baker'):g.set(b,1,n+1,'smithing_table' if kind=='smith' else 'smoker[facing=west]')
    g.set(a,1,s,'chest[facing=east]' if kind in('smith','weaver') else 'crafting_table')
    g.set(b,top-1,n,'cobweb')
    if floors==2:
        for i in range(3):g.set(b,1+i+0,s-2-i+0 if False else n+2,'ladder[facing=west]')
        g.set(b,4,n+2,'ladder[facing=west]')
        for y in(1,2,3,4):g.set(b,y,n+2,'ladder[facing=west]')
        g.set(a,5,n,'light_blue_bed[part=head,facing=north]');g.set(a,5,n+1,'light_blue_bed[part=foot,facing=north]');g.set(a+2,5,n,'light_blue_bed[part=head,facing=north]');g.set(a+2,5,n+1,'light_blue_bed[part=foot,facing=north]')
        g.set(b,5,s,'chest[facing=west]');g.set(a,5,s,'bookshelf')
    # a little garden gone to seed
    for x,p in((x0,'dead_bush'),(x1,'fern')):g.set(x,0,z1+1,'coarse_dirt');g.set(x,1,z1+1,p)
    return g.json()
def hall():
    c=6;W,D=19,25;H=c+27
    g=G(W,H,D);x0,x1,z0,z1=2,16,2,19;SB='stone_bricks';LOG='stripped_dark_oak_log'
    # cellar
    g.box(4,0,3,14,5,13,'deepslate_bricks');g.box(5,1,4,13,4,12,AIR);g.box(5,0,4,13,0,12,'polished_deepslate')
    for z in(6,10):
        for x in(7,11):g.box(x,1,z,x,4,z,'dark_oak_log[axis=y]')
    for z in range(4,13):
        if z not in(6,10):
            for x in(5,13):
                if not(x==13 and z>6):g.box(x,1,z,x,3,z,'bookshelf')
    for x in(6,8,10,12):g.set(x,1,4,'bookshelf');g.set(x,2,4,'bookshelf')
    g.box(8,1,5,10,1,6,'deepslate_tiles');g.set(8,1,7,'deepslate_tile_slab[type=bottom]');g.set(9,1,7,'deepslate_tile_slab[type=bottom]');g.set(10,1,7,'deepslate_tile_slab[type=bottom]')
    g.set(9,2,5,'lectern[facing=south,has_book=true]');g.set(8,2,5,'candle[candles=4,lit=true]');g.set(10,2,5,'candle[candles=3,lit=true]')
    g.set(9,4,8,'soul_lantern[hanging=true]');g.set(5,1,12,'chest[facing=north]');g.set(6,1,12,'chest[facing=north]');g.set(5,2,12,'cobweb') if False else None
    g.set(12,3,12,'cobweb');g.set(6,4,4,'cobweb')
    # floor and walls of the hall
    g.box(x0,c,z0,x1,c,z1,SB)
    for x in range(x0+1,x1):
        for z in range(z0+1,z1):g.set(x,c,z,'spruce_planks' if (x+z)%7 else 'stripped_spruce_wood[axis=x]')
    g.box(x0+1,c+1,z0+1,x1-1,c+6,z1-1,AIR)
    for x in range(x0,x1+1):
        for z in range(z0,z1+1):
            if x in(x0,x1) or z in(z0,z1):
                for k in range(1,7):g.set(x,c+k,z,SB if k<3 else 'white_terracotta')
                if z in(z0,z1) and x in(x0,x1) or x in(x0,x1) and (z-z0)%4==0:
                    for k in range(1,7):g.set(x,c+k,z,LOG+'[axis=y]')
    for z in range(z0,z1+1):
        for x in(x0,x1):
            if (z-z0)%4==2:
                for k in(2,3,4,5):g.set(x,c+k,z,'glass_pane')
            g.set(x,c+6,z,LOG+'[axis=z]')
    gable(g,x0,x1,z0,z1,c+7,'deepslate_tile','white_terracotta','deepslate_tile_slab[type=bottom]')
    for z in range(z0+4,z1,4):   # tie beams with cold chandeliers
        for x in range(x0+1,x1):g.set(x,c+7,z,LOG+'[axis=x]')
        for x in(6,12):g.set(x,c+6,z,'chain[axis=y]');g.set(x,c+5,z,'lantern[hanging=true]')
    # stair down, along the east wall: steps from the floor (y=c) to the cellar's floor
    for i in range(c):
        z=12-i;y=c-1-i+1
        g.box(13,y,z,13,min(c,y+3),z,AIR);
        if y>=1:g.set(13,y,z,st('deepslate_brick','south'));
        for k in range(1,y):g.set(13,k,z,'deepslate_bricks')
    for z in range(8,14):g.set(12,c+1,z,'dark_oak_fence') 
    g.set(13,c,13,'spruce_planks');g.set(12,c+1,13,AIR)
    for z in range(7,12):
        for y in range(1,5):
            if y<=c-(12-z) :g.set(12,y,z,'deepslate_bricks') if y<c-(12-z)+0 and z>9 else None
    # dais with the elders' table
    g.box(x0+1,c+1,z0+1,x1-1,c+1,z0+3,'dark_oak_slab[type=bottom]')
    for x in range(6,12):g.set(x,c+1,z0+2,'dark_oak_planks');g.set(x,c+2,z0+2,'light_blue_carpet')
    for x in(6,8,10):g.set(x,c+1,z0+1,st('dark_oak','north'))
    g.set(9,c+2,z0+2,'candle[candles=2,lit=false]')
    for x in(4,14):g.set(x,c+4,z0+1,'light_blue_wall_banner[facing=south]')
    # benches
    for z in range(9,16,2):
        for x in(4,5,6,7,9,10,11):
            if not(x>=12):g.set(x,c+1,z,st('spruce','south')) if x!=8 else None
    g.set(5,c+1,16,'cobweb')
    # tower with the bell over the door
    t0,t1,z2,z3=6,12,17,23
    g.box(t0,c,z2,t1,c,z3,SB)
    for y in range(c+1,c+18):
        for x in range(t0,t1+1):
            for z in range(z2,z3+1):
                e=x in(t0,t1) or z in(z2,z3);k=x in(t0,t1) and z in(z2,z3)
                g.set(x,y,z,(LOG+'[axis=y]') if k else (SB if y<c+4 else 'white_terracotta') if e else AIR)
    for y in(c+7,c+13):
        for x in range(t0+1,t1):
            for z in range(z2+1,z3):g.set(x,y,z,'dark_oak_planks') if not(x==t0+1 and z==z2+1) else None
    for y in(c+14,c+15,c+16):
        for i in range(t0+1,t1):
            for z in(z2,z3):g.set(i,y,z,AIR)
        for z in range(z2+1,z3):
            for x in(t0,t1):g.set(x,y,z,AIR)
    for i in range(t0+1,t1):
        for z in(z2,z3):g.set(i,c+14,z,'dark_oak_fence')
    for z in range(z2+1,z3):
        for x in(t0,t1):g.set(x,c+14,z,'dark_oak_fence')
    g.set(9,c+16,20,'bell[attachment=ceiling,facing=south]')
    for y in range(c+1,c+14):g.set(t0+1,y,z2+1,'ladder[facing=south]')
    for i in range(5):   # a pointed cap
        a,b=t0-1+i,t1+1-i
        p,q=z2-1+i,z3+1-i
        for x in range(a,b+1):
            for z in range(p,q+1):
                if x in(a,b) or z in(p,q):
                    f='south' if z==p else 'north' if z==q else 'east' if x==a else 'west'
                    sh='straight'
                    g.set(x,c+17+i+0,z,st('deepslate_tile',f)) if a<b else g.set(x,c+17+i,z,'deepslate_tile_slab[type=bottom]')
                elif i==0:g.set(x,c+17,z,'dark_oak_planks')
    # way in: great doors in the tower, an open arch into the hall
    g.box(8,c+1,z3,10,c+3,z3,AIR);g.set(8,c+1,z3,'dark_oak_door[half=lower,facing=south,hinge=left,open=true]');g.set(8,c+2,z3,'dark_oak_door[half=upper,facing=south,hinge=left,open=true]')
    g.set(10,c+1,z3,'dark_oak_door[half=lower,facing=south,hinge=right,open=true]');g.set(10,c+2,z3,'dark_oak_door[half=upper,facing=south,hinge=right,open=true]');g.box(8,c+3,z3,10,c+3,z3,LOG+'[axis=x]')
    for x in range(8,11):
        for z in(z2,z1):
            for y in range(c+1,c+5):g.set(x,y,z,AIR)
    for x in range(8,11):
        for z in range(z1,z3+1):g.set(x,c,z,SB)
    g.set(9,c+6,20,'lantern[hanging=true]')
    for x in(t0,t1):g.set(x,c+4,z3+1,'light_blue_wall_banner[facing=south]')
    for x in range(8,11):g.set(x,c,24,'stone_brick_stairs[facing=north,half=bottom,shape=straight]')
    return g.json()
houses=[house(7,7,1,'oak','white_terracotta','dark_oak','cottage'),house(7,9,2,'spruce','calcite','deepslate_tile','cottage'),house(9,7,1,'dark_oak','stone_bricks','cobbled_deepslate','smith'),
        house(7,7,1,'spruce','white_terracotta','brick','baker'),house(7,7,2,'oak','calcite','dark_oak','weaver')]
if __name__=='__main__':
    json.dump(dict(type='tensura_anotherworld:vell',biomes='#tensura_anotherworld:has_structure/vell',step='surface_structures',terrain_adaptation='beard_thin',spawn_overrides={},hall=hall(),cellar=6,houses=houses),open(sys.argv[1],'w'),indent=1)
