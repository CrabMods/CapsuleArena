"""Draw the original Skyport components in native pixel coordinates. Requires Pillow."""
from pathlib import Path
from PIL import Image, ImageDraw
from random import Random
from math import sin,cos,pi,sqrt
import json
root=Path(__file__).resolve().parents[1]/'src/main/resources/assets/capsulearena_matches'
dest=root/'textures/gui'
dest.mkdir(parents=True,exist_ok=True)
rng=Random(401)
def rgb(hex):return tuple(bytes.fromhex(hex))
def mix(a,b,x):return tuple(round(c+(d-c)*x) for c,d in zip(a,b))
def canvas(w,h):
 global im,d
 im=Image.new('RGBA',(w,h));d=ImageDraw.Draw(im)
def box(x,y,w,h,c):
 if w>0 and h>0:d.rectangle((x,y,x+w-1,y+h-1),fill='#'+c if isinstance(c,str) else c)
def line(points,c,width=1):d.line(points,fill='#'+c,width=width)
def poly(points,c):d.polygon(points,fill='#'+c)
def save(key):im.save(dest/(key+'.png'))
def rim(x,y,w,h,c,k=3):
 poly([(x+k,y),(x+w-k-1,y),(x+w-1,y+k),(x+w-1,y+h-k-1),(x+w-k-1,y+h-1),(x+k,y+h-1),(x,y+h-k-1),(x,y+k)],c)
def sky():
 canvas(408,112)
 stops=[(0,'102851'),(25,'39478c'),(51,'b6779e'),(70,'fd9a70'),(84,'ffce89'),(111,'ff8669')]
 for y in range(112):
  for (s,a),(e,b) in zip(stops,stops[1:]):
   if y<=e:break
  base=mix(rgb(a),rgb(b),(y-s)/(e-s))
  for x in range(408):
   r=sqrt((x-249)**2+(y-68)**2)
   v=max(0,1-r/90)**2
   d.point((x,y),mix(base,rgb("ffe088"),round(v*21)/21))
 for _ in range(124):
  x=rng.randrange(407);y=rng.randrange(45)
  box(x,y,1,1,rng.choice(['94c2ff','d0e6ff','fbb68d','6895d3']))
  if x%19==0:box(x-1,y,3,1,'c4e7f9');box(x,y-2,1,5,'fff3d0')
 # Satellite arcs: trussed, segmented and rim-lit.
 for x in range(408):
  y=int(80-0.36*x+.001*(x-200)**2)
  if y<0:continue
  for delta,c in [(0,'5963a1'),(2,'53639e'),(6,'424f90'),(7,'8a91bb')]:
   box(x,y+delta,1,1,c)
  if x%11<2:box(x,y,1,7,'53629f')
  if x%11==1:box(x,y,1,2,'ffdcab')
  if x%42==0:rim(x-4,y-1,10,10,'38447c',2);box(x-3,y-2,8,1,'abb0df')
 for r,col in [(26,'ffb575'),(24,'ffdb8a'),(22,'fff5c3')]:
  d.ellipse((249-r,65-r,249+r,65+r),'#'+col)
 for y in range(68,88,4):box(222,y,56,1+(y-68)//9,'ffb97b')
 for _ in range(84):
  x=rng.randrange(-20,405);y=rng.randrange(29,90);w=rng.randint(8,45)
  c='e18f9f' if y<55 else 'ffb773'
  if 220<x<271 and y<66:continue
  box(x,y,w,1,c);box(x+w//3,y-1,w//3,1,'ffcd97')
 for i in range(2):
  edge=0
  while edge<410:
   w=rng.randrange(4,16);h=int(88+sin(edge*.07)*4-abs(edge-256)*.055+rng.randrange(-7,8)+i*10)
   c=['a1638c','695588'][i]
   box(edge,h,w,112-h,c);box(edge,h,w,1,['eb9391','ac779c'][i]);box(edge+w-1,h,1,112-h,['cc7585','955a7d'][i])
   if rng.randrange(4)==1:
    box(edge+2,h-8,2,8,c);box(edge+1,h-9,4,2,c);box(edge+3,h-14,1,5,c)
   edge+=w
 for y in range(97,112):
  box(0,y,408,1,mix(rgb('d77c8e'),rgb('4e5289'),(y-97)/15))
  for _ in range(13):box(rng.randrange(209,276),y,rng.randrange(1,10),1,rng.choice(['ffb170','ffe2a0']))
 # Floating basalt blocks with slab decking, landing lights and gantry.
 def island(x,y,w,h):
  for j in range(0,w,5):
   k=int((1-abs(2*j/w-1))*(h-4))+rng.randint(5,10)
   box(x+j,y,5,k,'273662');box(x+j,y,2,k-2,'3b4779');box(x+j+2,y+4,2,3,'202949')
   if j%15==0:box(x+j,y+k,2,5,'7dc6d8')
  box(x-2,y,w+4,3,'192445');box(x-2,y,w+4,1,'f79872')
  for j in range(0,w,7):box(x+j,y+2,3,1,'79fff7')
  for j in [x+4,x+w-5]:box(j,y-8,1,8,'27315d');box(j,y-9,1,2,'ffea9c')
 island(173,76,36,15);island(287,69,23,9);island(330,85,69,24)
 for x,y,h in [(182,76,14),(343,85,35),(353,85,44),(379,85,71),(391,85,47)]:
  box(x,y-h,6,h,'253262');box(x,y-h,1,h,'f9b282');box(x+2,y-h-4,1,5,'203053')
  box(x+2,y-h-5,1,1,'fff1ac')
  for z in range(y-h+1,y-3,6):
   box(x-1,z,9,2,'151f4c');box(x+1,z+1,3,1,'7edee7')
  if h>30:
   box(x-10,y-h+4,24,3,'26305a');line([(x-10,y-h+7),(x,y-h+13)],'202852')
   box(x-8,y-h+6,1,11,'23284e');box(x-9,y-h+16,3,3,'171b44')
 for j in range(4):
  x=183+j*9;y=[37,29,38,31][j]
  line([(x-27,y+11),(x,y)],'d7b0c4');line([(x-10,y+4),(x,y)],'fff1b8')
  poly([(x-4,y),(x+5,y-2),(x+1,y+2),(x-3,y+3)],'233054');box(x-3,y+2,2,1,'69faff')
 for x in range(154):
  for y in range(112):
   v=max(0,min(.88,(154-x)/65))
   d.point((x,y),mix(im.getpixel((x,y))[:3],rgb('0b173a'),v))
 save('skyport')
def mascot():
 canvas(102,102)
 # Local courier automaton. Outline, exhaust, twin battery stacks, boots.
 ink='0b1c3a'; hi='f1fffa'; mid='a5cfdf'; dark='5273a3'; low='304474'; aqua='42f7e2'; gold='ffb23e'
 for i in range(2):
  x=17+i*13;y=62+i*5
  poly([(x,y),(x+11,y+8),(x-14,y+27),(x-5,y+11),(x-14,y+13)],'3189e0')
  poly([(x+2,y),(x+10,y+7),(x-8,y+21),(x+1,y+7),(x-9,y+10)],'52faff')
  line([(x+4,y+4),(x-4,y+15)],hi,2)
 for x,y in [(6,34),(19,23)]:
  rim(x,y,22,33,ink);rim(x+2,y+2,18,27,dark);box(x+4,y+3,7,17,mid);box(x+4,y+4,3,13,hi)
  for j in range(3):box(x+5,y+18+j*3,9,2,low)
  box(x+4,y+30,11,2,aqua)
 for x,y in [(28,71),(58,75)]:
  rim(x,y,18,17,ink);rim(x+3,y+2,12,12,mid)
  rim(x-6,y+8,23,13,ink);rim(x-4,y+10,19,8,dark,2);box(x-2,y+10,11,3,hi);box(x+2,y+15,12,2,gold)
 rim(30,47,46,33,ink,7);rim(32,49,42,26,dark,7);rim(38,53,35,17,mid,4)
 poly([(38,60),(66,60),(59,72),(50,72)],low);box(48,62,14,3,ink);box(51,62,9,2,aqua)
 for x,y in [(16,54),(72,41)]:
  rim(x,y,25,22,ink,5);rim(x+2,y+2,21,17,mid,4);box(x+5,y+2,13,4,hi)
  box(x+4,y+10,12,3,gold);box(x+4,y+13,12,1,'de5b41')
  rim(x+2,y+15,19,15,ink);rim(x+5,y+17,13,10,low,2)
  for j in range(3):box(x+5+j*4,y+17,3,5,dark)
 # Antenna + oversized radio helmet. Ink at low-res deliberately stepped.
 line([(38,19),(22,5)],ink,5);line([(38,19),(22,5)],gold,2);rim(18,1,9,9,ink,2);box(20,3,5,5,gold);box(21,3,2,2,hi)
 rim(25,9,59,51,ink,11);rim(27,11,55,46,mid,10);rim(29,11,51,37,hi,10)
 poly([(31,27),(41,16),(61,15),(40,25),(36,48),(27,40)],'d1eff5')
 box(50,11,11,5,ink);box(51,11,9,3,gold)
 rim(37,20,49,34,ink,9);rim(39,22,45,29,low,8);rim(41,24,41,25,ink,7)
 poly([(47,25),(61,25),(44,41),(41,35),(41,31)],'233c60')
 for x in [53,71]:
  rim(x-2,30,9,14,'16608a',2);rim(x,30,5,12,aqua,1);box(x+1,31,3,5,hi)
 box(62,43,6,1,aqua)
 rim(21,25,19,27,ink,5);rim(23,27,15,23,'ea6b39',4);rim(24,27,13,18,gold,3);box(26,29,6,3,'fff4ad');box(26,35,8,8,low);box(29,36,4,5,aqua)
 for j in range(3):box(44+j*4,52,2,3,dark)
 box(67,50,10,2,gold);box(60,55,12,2,hi)
 save('courier')
letters={'C':['01111','11000','11000','11000','11000','11000','01111'],'A':['01110','11011','11011','11111','11011','11011','11011'],'P':['11110','11011','11011','11110','11000','11000','11000'],'S':['01111','11000','11000','01110','00011','00011','11110'],'U':['11011']*6+['01110'],'L':['11000']*6+['11111'],'E':['11111','11000','11000','11110','11000','11000','11111'],'R':['11110','11011','11011','11110','11100','11011','11011'],'N':['11001','11101','11101','11111','10111','10011','10011']}
def logo():
 canvas(154,56)
 for txt,size,dx,dy in [('CAPSULE',3,4,2),('ARENA',4,6,26)]:
  for shade in [1,0]:
   for j,c in enumerate(txt):
    for k,row in enumerate(letters[c]):
     for h,bit in enumerate(row):
      if bit=='0':continue
      x=dx+(j*6+h)*size+(6-k)*size//4;y=dy+k*size
      if shade:box(x-1,y+2,size+2,size+2,'182b52')
      else:
       col=(['f7ffff']*3+['b1dff6']*3+['87aace'])[k] if size==3 else (['fff1ae']+['ffd15c']*2+['ffae38']*3+['ea6c38'])[k]
       box(x,y,size,size,col)
 for i in range(3):poly([(126+i*7,48),(130+i*7,48),(134+i*7,33),(130+i*7,33)],['40e3de','3186a4','2f597f'][i])
 save('wordmark')
def glyphs():
 for idx,key in enumerate(['time','death','grid','tag','leader','personal','practice','join']):
  canvas(20,20)
  def at(x,y,w,h,col='c5eeff'):box(x,y,w,h,col)
  aqua='50f9df';gold='ffbd56';white='ddffff'
  if idx==0:
   d.ellipse((2,4,16,18),outline='#d7ffff',width=2);at(6,1,7,2);at(9,6,2,6,aqua);at(11,10,3,2,aqua)
  if idx==1:
   rim(2,2,16,12,white);at(5,12,10,5);at(4,7,5,4,'152840');at(12,7,4,4,'152840')
   for x in (7,11):at(x,14,2,3,'152840')
  if idx==2:
   for x in [2,11]:
    for y in [2,11]:rim(x,y,7,7,aqua if x==y else white,1)
  if idx==3:
   for k in range(2):
    at(2,5,13,3);poly([(13,2),(18,6),(13,10)],aqua)
    im.paste(im.transpose(Image.Transpose.ROTATE_180))
  if idx==4:
   poly([(1,4),(6,9),(10,2),(14,9),(18,4),(16,14),(3,14)],gold);at(4,16,12,2,white)
  if idx==5:
   rim(6,2,8,8,white,2);rim(2,11,16,7,aqua,2)
  if idx==6:
   rim(2,5,16,12,white,2);at(4,7,12,7,'0b1d39');at(6,8,2,4,aqua);at(12,8,2,4,aqua);at(9,2,2,4);at(8,1,4,2,gold)
  if idx==7:
   at(7,2,10,16);at(7,4,8,12,'152840');at(1,9,10,2,aqua);poly([(8,5),(13,10),(8,14)],aqua)
  save(key)
if __name__=='__main__':
 sky();mascot();logo();glyphs()
