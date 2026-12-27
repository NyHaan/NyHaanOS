"""Une los cuadros en encendido.zip SIN comprimir. python empaquetar.py boot_casete 24   (o: boot 30)"""
import sys,os,zipfile
D=os.path.dirname(os.path.abspath(__file__)); O=os.path.join(D,sys.argv[1]); F=sys.argv[2]; Z=os.path.join(D,'modulo','encendido.zip')
desc=f'1080 1500 {F}\np 1 0 part0\n'+'p 1 0 part1\n'*40+'c 1 0 part2\n'
with zipfile.ZipFile(Z+'.nuevo','w',zipfile.ZIP_STORED) as z:
    z.writestr('desc.txt',desc)
    for p in('part0','part1','part2'):
        L=sorted(os.listdir(os.path.join(O,p))); assert L==[f'{i:04d}.png' for i in range(len(L))],p
        for n in L: z.write(os.path.join(O,p,n),f'{p}/{n}')
with zipfile.ZipFile(Z+'.nuevo') as z: assert z.testzip() is None; print(len(z.namelist())-1,'cuadros',os.path.getsize(Z+'.nuevo')//1048576,'MB')
os.replace(Z+'.nuevo',Z)
