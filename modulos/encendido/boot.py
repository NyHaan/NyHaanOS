"""Animacion de encendido de NyHaanOS. python boot.py a b  -> dibuja los cuadros a..b-1"""
import sys,os,math; sys.path.insert(0,os.path.dirname(os.path.abspath(__file__)))
from arte import *
W,H,FPS=1080,1500,30; N0,N1,N2=96,120,24            # dibujarse, latir (bucle), coserse
OUT=os.path.join(os.path.dirname(os.path.abspath(__file__)),'boot'); K,CX,CY=5.0,540,470; LK,LX,LY=1.62,108,1010
PINK=np.array((224,166,244),np.float32); HOT=np.array((250,215,255),np.float32)
rng=np.random.default_rng(11)
def noise(n,sig,seed):
    r=np.random.default_rng(seed).standard_normal((n,n)); f=np.fft.fft2(r); q=np.fft.fftfreq(n)*n; d=np.hypot(*np.meshgrid(q,q))
    x=np.real(np.fft.ifft2(f*np.exp(-(d/sig)**2))); x-=x.min(); return (x/x.max()).astype(np.float32)
A,B=noise(256,5,1),noise(256,9,2)
def smoke(t):                                        # t en vueltas del bucle: periodico
    a=np.roll(A,(-int(t*256)%256,int(20*math.sin(2*math.pi*t))),(0,1)); b=np.roll(B,(-int(2*t*256)%256,-int(16*math.sin(2*math.pi*t+1))),(0,1))
    s=np.clip(a*b*2.6-.42,0,1)**1.25; s=cv2.resize(s,(W,H),interpolation=cv2.INTER_CUBIC)
    y,x=np.mgrid[0:H,0:W].astype(np.float32); v=np.exp(-(((x-540)/430)**2+((y-760)/560)**2)); return s*v
ease=lambda x:(lambda x:x*x*(3-2*x))(min(1,max(0,x)))
def beat(t):                                         # dos golpes por segundo y medio
    u=(t*3)%1; return math.exp(-((u-.08)/.05)**2)+.7*math.exp(-((u-.27)/.06)**2)
LP=pts(LOGO); FL,FR=None,None
_c={}
def cached(n,f):
    if n not in _c: _c[n]=f()
    return _c[n]
STITCH=[[( -9,-22),(13,-16)],[(-7,-4),(15,2)],[(-14,12),(8,16)],[(-6,30),(14,33)]]
SP=pts(STITCH,3.4,5,jit=.8)
def frame(i):
    im=np.zeros((H,W,3),np.float32)
    if i<N0: ph=(i-N0)/N1; draw=ease(i/40); crack=ease((i-40)/7); logo=min(1,max(0,(i-34)/52)); sm=ease(i/50); end=0; bt=0; shake=math.exp(-(i-41)/4)*9 if i>=41 else 0
    elif i<N0+N1: ph=(i-N0)/N1; draw=crack=logo=sm=1; end=0; bt=beat(ph); shake=0
    else: ph=0; draw=crack=logo=sm=1; end=(i-N0-N1)/(N2-1); bt=0; shake=0
    heal=ease(end/.45); fade=1-ease((end-.62)/.38); flash=math.exp(-((end-.5)/.09)**2) if end else (math.exp(-(i-41)/3.5) if 41<=i<60 else 0)
    im+=smoke(ph)[...,None]*np.array((92,58,84),np.float32)*sm
    gap=(13+3.0*bt)*crack*(1-heal); s=1+.022*bt+.03*flash
    glow=np.zeros((H,W),np.float32); lay=[]
    for S,P,sg,n in ((HL,LEFT+CRACK[::-1],-1,'l'),(HR,RIGHT+CRACK[::-1],1,'r')):
        if draw>=1 and i>=47: m=cached(n,lambda:ink(S,(W,H),K,CX,CY))
        else:
            o,c=S; m=ink([o],(W,H),K,CX,CY,draw) if draw>0 else np.zeros((H,W),np.float32)
            if crack>0: m=np.maximum(m,ink([c],(W,H),K,CX,CY,crack))
        M=cv2.getRotationMatrix2D((CX,CY+56*K),-sg*gap*.42,s); M[0,2]+=sg*gap+shake*math.sin(i*2.6); M[1,2]+=shake*.5*math.cos(i*3.1)
        lay.append((cv2.warpAffine(m,M,(W,H)),1.0))
        f=cached('f'+n,lambda:fill(P,(W,H),K,CX,CY)); lay.append((cv2.warpAffine(f,M,(W,H)),(.13+.10*bt)*crack*(1-heal)+.55*heal))
    if heal>0: lay.append((ink(SP,(W,H),K,CX,CY,ease(end/.4)),1.0))
    if logo>0: lay.append((cached('g',lambda:ink(LP,(W,H),LK,LX,LY)) if logo>=1 else ink(LP,(W,H),LK,LX,LY,logo),1.0))
    if N0<=i<N0+N1:                                  # lagrima que cae de la grieta
        u=((ph-.10)%1)/.42
        if u<1:
            y=CY+60*K+18+260*u*u; r=9*min(1,u*6); m=np.zeros((H,W),np.uint8); cv2.circle(m,(CX+6,int(y)),max(1,int(r)),255,-1,cv2.LINE_AA)
            cv2.fillPoly(m,[np.array([[CX+6-r*.9,y-r*.4],[CX+6+r*.9,y-r*.4],[CX+6,y-r*2.6]],np.int32)],255,cv2.LINE_AA); lay.append((m.astype(np.float32)/255,1-ease((u-.7)/.3)))
    for m,a in lay: glow=np.maximum(glow,m*a)
    q=cv2.resize(glow,(W//4,H//4),interpolation=cv2.INTER_AREA); g=cv2.resize(cv2.GaussianBlur(q,(0,0),5)*.55+cv2.GaussianBlur(q,(0,0),18)*.75,(W,H),interpolation=cv2.INTER_CUBIC)
    im+=g[...,None]*PINK*(.62+.35*bt+1.1*flash)
    for m,a in lay: m=(m*a)[...,None]; im=im*(1-m)+PINK*m
    im+=(HOT-PINK)*glow[...,None]*(.35*bt+flash)
    return np.clip(im*fade,0,255).astype(np.uint8)
def path(i):
    p,j=(0,i) if i<N0 else (1,i-N0) if i<N0+N1 else (2,i-N0-N1); return os.path.join(OUT,f'part{p}',f'{j:04d}.png')
if __name__=='__main__':
    from PIL import Image
    for p in range(3): os.makedirs(os.path.join(OUT,f'part{p}'),exist_ok=True)
    for i in range(int(sys.argv[1]),min(int(sys.argv[2]),N0+N1+N2),int(sys.argv[3]) if len(sys.argv)>3 else 1):
        f=frame(i); Image.fromarray(f[...,::-1]).quantize(256,method=Image.Quantize.MAXCOVERAGE,kmeans=1,dither=Image.Dither.NONE).save(path(i),compress_level=9)
