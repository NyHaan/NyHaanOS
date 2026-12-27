import math,random
from PIL import Image,ImageDraw,ImageFilter
# trazos en coordenadas de la palabra entera: rectos, cuadrados y encadenados
T=[
 [(2,112),(16,22),(20,14)],[(18,16),(38,62),(62,108)],[(62,109),(70,52),(84,-4)],          # N
 [(88,48),(92,78),(120,84)],[(130,34),(118,88),(98,146)],                                   # y
 [(150,6),(147,60),(138,116)],[(206,-6),(200,50),(196,108)],[(134,66),(170,58),(226,55)],   # H
 [(262,52),(226,55),(220,100),(250,106),(262,52)],[(264,42),(262,78),(270,112)],[(268,106),(280,100)],  # a
 [(320,46),(284,54),(279,104),(308,102),(320,46)],[(323,38),(319,74),(328,110)],            # a
 [(340,46),(343,80),(338,114)],[(342,68),(356,46),(382,44),(381,80),(390,114)],             # n
 [(446,4),(406,14),(400,98),(452,110),(466,60),(462,2),(438,-4)],                           # O
 [(534,2),(492,4),(484,44),(526,52),(518,104),(474,116)],                                   # S
 [(424,-46),(429,-28),(433,-12)],[(414,-34),(428,-31),(440,-38)],                           # cruz
]
def render(px=2400,w=3.5,seed=4,blur=2.1,color=(244,166,224)):
    rnd=random.Random(seed); k=px/560; H=int(230*k); m=Image.new('L',(px,H),0); d=ImageDraw.Draw(m)
    X=lambda x,y:((x+10)*k,(y+62)*k)
    for s in T:
        P=[(x+rnd.uniform(-1,1),y+rnd.uniform(-1,1)) for x,y in s]
        for i,(a,b) in enumerate(zip(P,P[1:])):
            n=60; q=math.dist(a,b) or 1; nx,ny=-(b[1]-a[1])/q,(b[0]-a[0])/q; bow=rnd.uniform(-1.3,1.3); ph=rnd.uniform(0,6)
            for j in range(n+1):
                t=j/n; o=bow*math.sin(math.pi*t)+.35*math.sin(ph+t*q/6)
                e=min(t,1-t)*q                       # distancia a la esquina
                ww=w*(.78+.75*math.exp(-e/3.2)+.10*math.sin(ph+t*q/9))
                x,y=X(a[0]+(b[0]-a[0])*t+nx*o,a[1]+(b[1]-a[1])*t+ny*o); r=ww*k/2
                d.ellipse([x-r,y-r,x+r,y+r],fill=255)
    m=m.filter(ImageFilter.GaussianBlur(blur*k)).point(lambda v:max(0,min(255,int((v-88)*12))))  # tinta en las esquinas
    im=Image.new('RGBA',m.size,color+(0,)); im.putalpha(m); return im.crop(im.getbbox())
if __name__=='__main__':
    s=Image.new('RGB',(1700,1500),(28,28,28)); y=20
    for sd,w,c in ((4,3.6,(244,166,224)),(9,4.3,(255,255,255))):
        i=render(2400,w,sd,color=c); i=i.resize((1500,int(1500*i.height/i.width)),Image.LANCZOS); s.paste(i,(90,y),i); y+=i.height+40
    r=Image.open('peep/ref/r3.img').convert('RGBA'); b=Image.new('RGBA',r.size,(255,)*4); b.alpha_composite(r); s.paste(b.convert('RGB').resize((500,int(500*r.height/r.width))),(600,1200)); s.save('hoja.png')
