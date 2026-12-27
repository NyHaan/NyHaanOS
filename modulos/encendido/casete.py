"""Animacion de encendido "Casete" de NyHaanOS. python casete.py a b [paso] -> dibuja los cuadros a..b-1 en boot_casete/"""
import sys,os,math; sys.path.insert(0,os.path.dirname(os.path.abspath(__file__)))
from arte import *
W,H,FPS=1080,1500,24; N0,N1,N2=72,144,22            # aparecer, sonar (bucle: 5,2 s sonando y 0,8 s rebobinando), apagarse
OUT=os.path.join(os.path.dirname(os.path.abspath(__file__)),'boot_casete'); K,OX,OY=4.2,116,470
PINK=np.array((224,166,244),np.float32); CYAN=np.array((255,216,63),np.float32); ROSE=np.array((134,47,255),np.float32)
CAS=[[(2,6),(8,0),(196,-1),(202,5),(201,122),(195,128),(6,127),(0,121),(2,6)],[(18,16),(184,14),(185,84),(17,85),(18,16)],[(42,127),(52,101),(150,100),(160,127)],[(62,52),(140,51),(141,75),(61,76),(62,52)]]
ease=lambda x:(lambda x:x*x*(3-2*x))(min(1,max(0,x))); cl=lambda x:min(1,max(0,x))
CP=pts(CAS,2.9,3,jit=.5); LP=pts(LOGO,5.4,4,jit=.6); RP=pts([[(15*math.cos(i/6*6.2832),15*math.sin(i/6*6.2832)) for i in range(7)]]+[[(14*math.cos(q),14*math.sin(q)),(9.5*math.cos(q),9.5*math.sin(q))] for q in (i/6*6.2832 for i in range(6))],1.7,5,jit=.15)
_c={}
def cached(n,f):
    if n not in _c: _c[n]=f()
    return _c[n]
def wheel(a):
    m=cached('w',lambda:ink(RP,(260,260),K,130,130,blur=.6)); return cv2.warpAffine(m,cv2.getRotationMatrix2D((130,130),-math.degrees(a),1),(260,260))
def put(m,q,cx,cy,a=1):
    h,w=q.shape; x,y=int(cx-w/2),int(cy-h/2); m[y:y+h,x:x+w]=np.maximum(m[y:y+h,x:x+w],q*a)
def text(s,x,y,k):
    m=np.zeros((H,W),np.float32)
    for c in s:
        if c==':': cv2.circle(m,(int(x+6),int(y+34*k)),6,1,-1,cv2.LINE_AA); cv2.circle(m,(int(x+6),int(y+72*k)),6,1,-1,cv2.LINE_AA); x+=30; continue
        m=np.maximum(m,ink(pts(DIG[c],8,4,jit=.6),(W,H),k,x,y)); x+=66*k+4
    return m
def arrow(back):
    T=[[(0,0),(0,20),(16,10),(0,0)]]; T=[[(16-x,y) for x,y in T[0]],[(36-x,y) for x,y in T[0]]] if back else T
    return ink(pts(T,3.2,4,jit=.3),(W,H),3,118,176,blur=.9)
yy,xx=np.mgrid[0:H,0:W].astype(np.float32)
EDGE=np.clip(np.minimum(yy,H-1-yy)/230,0,1)**1.5     # se funde con el negro del telefono arriba y abajo
LINES=np.where((np.arange(H)%6)<2,.80,1.).astype(np.float32)[:,None,None]
def frame(i):
    r=np.random.default_rng(1000+i); t=i/FPS
    if i<N0: play=max(0,t-1.7); sac=1 if t<.75 else (.7 if r.random()<.10 else 0); draw=cl((t-.55)/1.35); name=cl((t-1.7)/1.2); sec=int(t); back=False; end=0
    elif i<N0+N1:
        u=(i-N0)/FPS; back=u>=5.2; p=u if not back else 5.2*(1-(u-5.2)/.8); play=1.3+p; sec=3+min(5,int(p+1e-6)); draw=name=1; end=0
        sac=(1 if back else (.8 if i%47 in(20,21,22) else 0))
    else: play=1.3; sec=3; draw=name=1; back=False; end=(i-N0-N1+1)/N2; sac=.8 if end<.35 else .3
    sh=int(sac*(r.random()-.5)*34); o=int(8+sac*12)
    m=ink(CP,(W,H),K,OX,OY,draw) if draw<1 else cached('c',lambda:ink(CP,(W,H),K,OX,OY)); m=m.copy(); reel=np.zeros((H,W),np.float32)
    if draw>=1:
        f=cl(play/8); a=play*2.6
        for x,z in ((62,22-5*f),(140,17+5*f)): cv2.circle(reel,(int(OX+x*K),int(OY+64*K)),int(z*K),.26,-1,cv2.LINE_AA); cv2.circle(reel,(int(OX+x*K),int(OY+64*K)),int(13.5*K),0,-1,cv2.LINE_AA); put(m,wheel(a),OX+x*K,OY+64*K)
    fino=np.zeros((H,W),np.float32)
    if name>0: fino=np.maximum(fino,ink(LP,(W,H),.70,OX+57*K,OY+23.5*K,name) if name<1 else cached('l',lambda:ink(LP,(W,H),.70,OX+57*K,OY+23.5*K)))
    hud=np.maximum(cached('h%d'%sec,lambda:text('00:%02d'%sec,720,170,.78)),cached('b' if back else 'p',lambda:arrow(back))*(1 if back or i%24<17 else .25))
    if t>.45: fino=np.maximum(fino,hud)
    if sac>0:                                        # la imagen se tuerce por franjas
        for _ in range(int(5+9*sac)): y=int(r.integers(150,H-190)); h=int(r.integers(8,60)); d=int(r.integers(-46,46)*sac); m[y:y+h]=np.roll(m[y:y+h],d,1); fino[y:y+h]=np.roll(fino[y:y+h],d//2,1)
    im=np.zeros((H,W,3),np.float32); q=cv2.resize(np.maximum(m,fino),(W//4,H//4),interpolation=cv2.INTER_AREA); g=cv2.resize(cv2.GaussianBlur(q,(0,0),5)*.42+cv2.GaussianBlur(q,(0,0),18)*.5,(W,H),interpolation=cv2.INTER_CUBIC)
    im+=g[...,None]*PINK*.6
    for c,d in ((CYAN,-o),(ROSE,o)): im+=(np.roll(m+reel*.6,d+sh,1)+np.roll(fino,d//3+sh,1))[...,None]*c*.62
    m=np.maximum(m,fino); a=np.roll(np.clip(m+reel,0,1),sh,1)[...,None]; im=im*(1-a)+PINK*a
    n=int(26+(900 if sac>=1 else 260*sac)); k=np.zeros((H,W),np.float32)
    for y,x,w,v in zip(r.integers(0,H-3,n),r.integers(0,W,n),r.integers(6,24+int(80*sac),n),r.random(n)): k[y:y+3,x:x+w]=v*.55
    y=int((t*400)%(H+300))-150                       # banda de la cinta
    if i<N0+N1 and -80<y<H: b=slice(max(0,y),max(0,min(H,y+78))); k[b]=np.maximum(k[b],.11)
    im+=(k*EDGE)[...,None]*np.array((248,226,255),np.float32)
    im*=LINES
    if end:                                          # se apaga como una tele vieja
        s=max(.004,1-ease((end-.3)/.4)); wd=1-ease((end-.72)/.24)
        if s<1:
            z=max(2,int(H*s)); q=cv2.resize(im,(W,z),interpolation=cv2.INTER_AREA); im=np.zeros_like(im); im[(H-z)//2:(H-z)//2+z]=q*(1+1.4*(1-s))
            if s<.35: hw=int(520*wd); L=np.zeros((H,W),np.float32); cv2.line(L,(540-hw,H//2),(540+hw,H//2),1,7,cv2.LINE_AA); L=cv2.GaussianBlur(L,(0,0),7)*1.6+L; im=im*wd+L[...,None]*np.array((250,220,255),np.float32)*(1 if hw>4 else 0)
        if i==N0+N1+N2-1: im[:]=0
    return np.clip(im,0,255).astype(np.uint8)
def path(i):
    p,j=(0,i) if i<N0 else (1,i-N0) if i<N0+N1 else (2,i-N0-N1); return os.path.join(OUT,f'part{p}',f'{j:04d}.png')
if __name__=='__main__':
    from PIL import Image
    for p in range(3): os.makedirs(os.path.join(OUT,f'part{p}'),exist_ok=True)
    for i in range(int(sys.argv[1]),min(int(sys.argv[2]),N0+N1+N2),int(sys.argv[3]) if len(sys.argv)>3 else 1):
        f=frame(i); Image.fromarray(f[...,::-1]).quantize(128,method=Image.Quantize.MAXCOVERAGE,kmeans=1,dither=Image.Dither.NONE).save(path(i),compress_level=9)
