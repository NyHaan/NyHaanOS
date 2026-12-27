from fontTools.ttLib import TTFont
from fontTools.varLib.instancer import instantiateVariableFont as inst
from fontTools.pens.recordingPen import DecomposingRecordingPen
import math
f=TTFont('inter/Inter.ttf'); print([(a.axisTag,a.minValue,a.maxValue) for a in f['fvar'].axes])
f=inst(f,{'wght':100,'opsz':32}); gs=f.getGlyphSet(); cm=f.getBestCmap(); cap=f['OS/2'].sCapHeight
from fontTools.pens.boundsPen import BoundsPen
bp=BoundsPen(gs); gs[cm[ord('1')]].draw(bp); cap=bp.bounds[3]; print('alto',cap)
out=[]
def seg(P,n):
    k=len(P)-1
    for i in range(1,n+1):
        t=i/n; x=y=0
        for j,p in enumerate(P):
            b=math.comb(k,j)*(1-t)**(k-j)*t**j; x+=b*p[0]; y+=b*p[1]
        yield x,y
def dist(a,b): return math.hypot(a[0]-b[0],a[1]-b[1])
for d in '0123456789':
    pen=DecomposingRecordingPen(gs); gs[cm[ord(d)]].draw(pen); cs=[];c=None
    for op,a in pen.value:
        if op=='moveTo': c=[a[0]]
        elif op=='lineTo': c+=list(seg([c[-1],a[0]],max(1,int(dist(c[-1],a[0])/25))))
        elif op=='qCurveTo':
            pts=list(a); 
            for i in range(len(pts)-1):
                e=pts[i+1] if i==len(pts)-2 else ((pts[i][0]+pts[i+1][0])/2,(pts[i][1]+pts[i+1][1])/2)
                P=[c[-1],pts[i],e]; c+=list(seg(P,max(3,int((dist(P[0],P[1])+dist(P[1],P[2]))/14))))
        elif op=='curveTo': c+=list(seg([c[-1]]+list(a),24))
        elif op in('closePath','endPath'):
            if dist(c[0],c[-1])>1: c+=list(seg([c[-1],c[0]],max(1,int(dist(c[0],c[-1])/25))))
            cs.append(c)
    xs=[p[0] for c in cs for p in c]; x0=min(xs)
    out.append('|'.join(' '.join(f'{(x-x0)/cap:.4f},{1-y/cap:.4f}' for x,y in c) for c in cs))
    ys=[1-p[1]/cap for c in cs for p in c]; print(d,len(cs),sum(map(len,cs)),'ancho %.3f y %.3f..%.3f'%((max(xs)-x0)/cap,min(ys),max(ys)))
N="/c/Users"; open('numeros.txt','w',newline='\n').write('\n'.join(out)+'\n')
