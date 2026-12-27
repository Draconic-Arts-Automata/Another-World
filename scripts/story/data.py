"""Everything of the story that isn't code, a model or the text itself."""
import json,os,subprocess,sys
import numpy as np
from PIL import Image
R=sys.argv[1];D=R+'/data/tensura_anotherworld/';A=R+'/assets/tensura_anotherworld/';HERE=os.path.dirname(os.path.abspath(__file__))
def w(p,o):
    os.makedirs(os.path.dirname(p),exist_ok=True);open(p,'w',encoding='utf-8',newline='\n').write(json.dumps(o,indent=1,ensure_ascii=False)+'\n')
os.makedirs(D+'worldgen/structure',exist_ok=True)
subprocess.check_call([sys.executable,HERE+'/vell.py',D+'worldgen/structure/vell.json'])
w(D+'worldgen/structure_set/vell.json',{"structures":[{"structure":"tensura_anotherworld:vell","weight":1}],"placement":{"type":"minecraft:random_spread","spacing":24,"separation":10,"salt":29011994}})
# open land only: the great trees of some forests would grow over the roofs
opt=["#c:is_plains"]+["terralith:"+i for i in "blooming_valley valley_clearing steppe shrubland brushland cold_shrubland hot_shrubland rocky_shrubland highlands temperate_highlands arid_highlands blooming_plateau yosemite_lowlands lavender_valley sakura_valley shield_clearing wintry_lowlands".split()]
w(D+'tags/worldgen/biome/has_structure/vell.json',{"values":["minecraft:plains","minecraft:sunflower_plains","minecraft:meadow","minecraft:snowy_plains","minecraft:savanna","minecraft:savanna_plateau","minecraft:cherry_grove","minecraft:birch_forest"]+[{"id":i,"required":False} for i in opt]})
I=lambda n,wt,a,b:{"type":"minecraft:item","name":n,"weight":wt,"functions":[{"function":"minecraft:set_count","count":{"type":"minecraft:uniform","min":a,"max":b}}]}
w(D+'loot_table/chests/vell.json',{"type":"minecraft:chest","pools":[{"rolls":{"type":"minecraft:uniform","min":4,"max":7},"entries":[I("minecraft:bread",10,2,5),I("minecraft:apple",10,2,6),I("minecraft:iron_ingot",9,2,6),I("tensura:silver_ingot",8,2,5),I("minecraft:book",7,1,3),I("minecraft:candle",6,1,4),I("minecraft:gold_ingot",5,1,4),I("tensura:low_magisteel_ingot",4,1,3),I("tensura:low_quality_magic_crystal",6,2,5),I("minecraft:emerald",4,1,3),I("minecraft:name_tag",3,1,1),I("minecraft:golden_apple",1,1,1)]}]})
beats=[b['id'] for b in json.load(open(D+'story/story.json'))['beats']]
for b in beats:w(D+f'advancement/story/{b}.json',{"criteria":{"done":{"trigger":"minecraft:impossible"}}})
w(D+'advancement/story/found_vell.json',{"criteria":{"done":{"trigger":"minecraft:impossible"}}})
w(D+'recipe/name_lantern.json',{"neoforge:conditions":[{"type":"neoforge:mod_loaded","modid":"ae2"}],"type":"minecraft:crafting_shaped","category":"misc","pattern":["MPM","OLO","MAM"],
 "key":{"M":{"item":"tensura:mithril_ingot"},"O":{"item":"tensura:orichalcum_ingot"},"P":{"item":"tensura:pure_magisteel_ingot"},"L":{"item":"minecraft:lantern"},"A":{"item":"ae2:memory_card"}},"result":{"id":"tensura_anotherworld:name_lantern","count":1}})
for n in('name_lantern','register_of_vell'):w(A+f'models/item/{n}.json',{"parent":"minecraft:item/generated","textures":{"layer0":f"tensura_anotherworld:item/{n}"}})
# ---- textures
h=lambda s:tuple(int(s[i:i+2],16) for i in(0,2,4))+(255,)
def save(a,p):os.makedirs(os.path.dirname(A+p),exist_ok=True);Image.fromarray(a).save(A+p)
r=np.random.default_rng(4);a=np.zeros((32,32,4),np.uint8)
M=[h(c) for c in('2a4a5c','4a7f94','7fb9c6','c4ecec')];O=[h(c) for c in('5e3a12','a8701e','e0a83a','ffe08a')];L=[h(c) for c in('e88a2a','ffc04a','ffe89a','fffbe4')]
def px(x,y,c):
    if 0<=x<32 and 0<=y<32:a[y,x]=c
for x in range(12,20):                             # ring
    for y in range(0,7):
        d=((x-15.5)**2/12+(y-3.5)**2/10)
        if .55<d<1.25:px(x,y,M[2] if x<15 else M[1])
def band(y0,y1,x0,x1,P):
    for y in range(y0,y1+1):
        for x in range(x0,x1+1):px(x,y,P[0] if y==y1 or x in(x0,x1) else P[3] if y==y0 and x<x0+(x1-x0)*.6 else P[2] if x<x0+(x1-x0)*.4 else P[1])
band(6,8,11,20,M);band(8,10,8,23,O);band(24,26,7,24,O);band(27,29,9,22,M)
for y in range(11,24):
    for x in range(8,24):
        d=((x-15.5)/7.5)**2+((y-17.8)/7.5)**2;px(x,y,L[3] if d<.12 else L[2] if d<.4 else L[1] if d<.85 else L[0])
for y in range(11,24):
    for x in(8,13,18,23):px(x,y,M[2] if x<15 else M[1])
    px(7,y,M[0]);px(24,y,M[0])
for x,y in((10,14),(11,14),(10,16),(15,13),(16,13),(15,20),(16,21),(20,15),(21,15),(21,17),(20,20),(11,20),(10,21)):px(x,y,h('a85a14'))   # letters in the light
save(a,'textures/item/name_lantern.png')
a=np.zeros((32,32,4),np.uint8);B=[h(c) for c in('16243a','24405f','34608c','5286b4')];P=[h(c) for c in('8a7a58','c8b88e','e8dcb8','fbf4dc')]
for y in range(3,30):
    for x in range(5,27):
        if x>=24 or y>=27:
            if x<26 and y<29:px(x,y,P[1] if (x+y)%2 else P[2])
        else:px(x,y,B[0] if x in(5,) or y==3 else B[3] if y==4 or x==9 else B[1] if x<9 or (x*7+y*13)%11==0 else B[2])
for y in range(3,30):px(26,y,B[0])
for x in range(5,27):px(x,29,B[0])
for x in range(5,24):px(x,27,B[0])
for y in range(3,28):px(23,y,B[0])
for x,y in((10,5),(11,5),(10,6),(22,5),(21,5),(22,6),(10,25),(11,25),(10,24),(22,25),(21,25),(22,24)):px(x,y,O[2])
for y in range(8,14):
    for x in range(12,21):px(x,y,P[2] if y not in(8,13) else P[1])
for x in range(13,20):
    if x not in(16,):px(x,10,B[1])
for x in range(13,18):px(x,12,B[1])
for x,y in((16,16),(16,17),(16,18),(15,18),(17,18),(14,19),(18,19),(14,20),(18,20),(13,21),(19,21),(14,22),(15,22),(16,22),(17,22),(18,22),(16,23)):px(x,y,O[2] if x<17 else O[1])   # a bell
save(a,'textures/item/register_of_vell.png')
a=np.zeros((36,36,4),np.uint8)                      # an open book, for the page's icon
def bx(x0,y0,x1,y1,c):a[y0:y1+1,x0:x1+1]=c
bx(3,8,32,29,h('7a4a1e'));bx(4,6,17,27,h('efe2c0'));bx(18,6,31,27,h('ddcda4'));bx(17,6,18,28,h('a8905e'))
for y in(10,14,18,22):bx(7,y,14,y+1,h('8a6a3a'));bx(21,y,28 if y<20 else 25,y+1,h('8a6a3a'))
bx(26,3,29,16,h('b8413a'));a[16,27:29]=0
save(a,'textures/gui/sprites/character/icon_story.png')
# ---- texts
K='tensura_anotherworld'
lang={f'entity.{K}.story_person':'Traveller',f'entity.{K}.hollow':'Hollow',f'entity.{K}.avarel':'The Nameless',
f'item.{K}.name_lantern':'Lantern of Names',f'item.{K}.name_lantern.tooltip':'It says your name back to you, and doesn\'t stop.',f'item.{K}.name_lantern.tooltip.use':'Use it at night in the middle of your town. After the story: hold it, and your people near you heal.',
f'item.{K}.register_of_vell':'Register of Vell',f'filled_map.{K}.vell':"Captain Oszra's Map",
**{f'story.{K}.who.{a}':b for a,b in dict(wick='Wick',wick_lost='The kobold',dunmara='Dunmara Kettleblack',oszra='Captain Oszra',tamsin='Tamsin Vale',sedge='Sedge',avarel='The Nameless',avarel_named='Avarel',voice='A voice').items()}}
m=dict(comes='%s wants to talk to you.',busy='%s is waiting for somebody else.',goal='Story: %s',next='Next: %s',chapter='Chapter %s',nation='your home',no_room="There's no room here for anybody to stand.",
 vell_at='The cross on the map is near %s, %s. The town hall has a bell tower.',stand="The Register of Vell is safe. The stand is only a stand now.",
 horn_waits='The horn is ready. At nightfall, near the middle of town. Eat something, and stay where I can see you.',horn_armed='The horn will sound at nightfall, near the middle of your nation.',horn_now='The horn sounds.',
 the_end='The End',**{'the_end.named':'His name was Avarel.','the_end.struck':'The names went home.'},
 siege='The night of the horn',**{'siege.title':'They Are Here','siege.under':'Hold until morning.','siege.wave':'The night of the horn: %s of %s','siege.won':'The street is empty. It is almost light.','siege.lost':'The Hollow drew back. Tell Captain Oszra when you are ready to sound the horn again.',
 'duel.under':'What was your name?','duel.lost':"The light went out, and he is gone. Heal, and light the lantern again when you're ready.",'duel.light':"Into the lantern's light!",'duel.quiet':'"Hush. Everybody, hush. One of you must know it."','duel.ask':'"Say it. Say it, all of you, one at a time."','duel.call1':'"You came. Good. Ask with me."','duel.call2':'"I had it this morning. I know I had it this morning."',
 'lantern.early':"The lantern burns, but it isn't time yet.",'lantern.day':'By day nobody would see it. Light it after dark.','lantern.far':'Light it in the middle of your town, near the core of your nation.','lantern.home':'It is warm in your hand. The names are home.','lantern.room':"There is no room here. Stand in the open."})
lang.update({f'message.{K}.story.{k}':v for k,v in m.items()})
s=dict(tab='Story',loading='One moment...',call='Call %s',so_far='The story so far',nothing_yet='Nothing has happened yet.',again='Again',choose='Choose what to say (1 to 4)',go_on='Click or press Space',over='The story is told',before='Not yet begun')
s['call.about']='They come to where you stand.';s['over.about']='Your friends still live in your town. Talk to them whenever you like, or read any part of the story again.';s['before.about']='Choose who you want to be in this world. Then somebody will find you.'
lang.update({f'screen.{K}.story.{k}':v for k,v in s.items()})
p=A+'lang/en_us.json';t=open(p,encoding='utf-8',newline='').read();nl='\r\n' if '\r\n' in t else '\n'
have=json.loads(t);new={k:v for k,v in lang.items() if have.get(k)!=v}
if new:
    assert not any(k in have for k in new),'a text changed: edit it in en_us.json by hand'
    t=t.rstrip()[:-1].rstrip()+','+nl+(','+nl).join('  '+json.dumps(k)+': '+json.dumps(v,ensure_ascii=False) for k,v in new.items())+nl+'}'+nl
    json.loads(t);open(p,'w',encoding='utf-8',newline='').write(t)
