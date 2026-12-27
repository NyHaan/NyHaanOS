# Marcos de telefono y portada del README:  python herramientas/marcos.py <carpeta con las capturas> <carpeta del repo>
import sys
from PIL import Image, ImageDraw
S,R=sys.argv[1],sys.argv[2]
def rr(size,box,r,k=4):
    m=Image.new('L',(size[0]*k,size[1]*k),0); ImageDraw.Draw(m).rounded_rectangle([v*k for v in box[:2]]+[v*k-1 for v in box[2:]],r*k,fill=255); return m.resize(size,Image.LANCZOS)
def marco(src,w=474,h=1024):
    q=w/474; b=round(12*q); o=Image.new('RGBA',(w,h),(0,0,0,0))
    o.paste((74,51,70,255),(0,0),rr((w,h),(0,0,w,h),50*q)); e=1.6*q
    o.paste((10,8,10,255),(0,0),rr((w,h),(e,e,w-e,h-e),49*q))
    p=Image.open(src).convert('RGB').resize((w-2*b,h-2*b),Image.LANCZOS); o.paste(p,(b,b),rr(p.size,(0,0)+p.size,38*q))
    k=4; c=Image.new('L',(w*k,h*k),0); r=9.5*q; cx,cy=w/2,33*q; ImageDraw.Draw(c).ellipse([(cx-r)*k,(cy-r)*k,(cx+r)*k,(cy+r)*k],fill=255)
    o.paste((10,8,10,255),(0,0),c.resize((w,h),Image.LANCZOS)); return o
for a,b in {'bloqueo':'bloqueo','bloqueo-musica':'bloqueo-musica','carga':'carga','isla-musica':'isla-musica','isla-llamada':'isla-llamada','isla-mapa':'isla-mapa','isla-temporizador':'isla-temporizador','a3':'acerca'}.items(): marco(f'{S}/{a}.png').save(f'{R}/img/{b}.png',optimize=True)
c=Image.open(R+'/img/portada.jpg').convert('RGB'); lim=c.crop((1160,50,1589,900))
for n,x in (('bloqueo',931),('carga',1431)):
    f=marco(f'{S}/{n}.png',390,843); c.paste(f,(x,131),f)
c.paste(lim,(1160,50),rr((429,1000),(0,0,429,1000),46).crop((0,0,429,850))); c.save(R+'/img/portada.jpg',quality=95)
