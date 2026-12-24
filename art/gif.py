"""gif.py <folder>: the logo and the gear as .png and as .gif with a turning gear, all with a transparent background"""
import os,sys; sys.path.insert(0,os.path.dirname(os.path.abspath(__file__)))
from logo import *; from PIL import Image; from multiprocessing import Pool
OUTDIR=sys.argv[1] if len(sys.argv)>1 else '.'; N=32
def logo(k,degs):
    im,cs,W,H=word(["BRASS ACC*RD"],k,pad=14); im=outline(im,k*.737); fs=int(math.ceil(k*38/8)*8); m=max(0,int(fs/2-min(cs[0][1],H-cs[0][1]))+4); out=[]
    for d in degs:
        c=Image.new('RGBA',(W,H+2*m)); c.alpha_composite(im,(0,m)); c.alpha_composite(gearframe(k,fs,d,edge=k*.737),(int(cs[0][0]-fs/2),int(cs[0][1]+m-fs/2))); out.append(c)
    return out
def gearpic(a):
    d,S=a; return outline(gear(Scene(),8).render(roty(math.radians(-24))@rotx(math.radians(-20)),24.5*S/1024,(S,S),(S/2,S/2),ss=2,spin=rotz(math.radians(-11-d))),22*S/1024)
def lg(a): return logo(*a)[0]
def gif(fr,name,ms=60):
    box=None
    for f in fr: b=f.getchannel('A').getbbox(); box=b if box is None else (min(box[0],b[0]),min(box[1],b[1]),max(box[2],b[2]),max(box[3],b[3]))
    fr=[f.crop(box) for f in fr]; w,h=fr[0].size; s=Image.new('RGB',(w,h*4))
    for i in range(4): s.paste(fr[i*8].convert('RGB'),(0,i*h))
    px=[p for f in fr[::8] for p in f.convert('RGB').getdata() if max(p)-min(p)<40 and max(p)>50]
    if px: t=Image.new('RGB',(w,h*2)); t.putdata([px[i*len(px)//(w*h*2)] for i in range(w*h*2)]); u=Image.new('RGB',(w,h*6)); u.paste(s,(0,0)); u.paste(t,(0,h*4)); s=u
    pal=s.quantize(255,dither=0); out=[]
    for f in fr:
        q=f.convert('RGB').quantize(palette=pal,dither=0); q.paste(255,mask=f.getchannel('A').point(lambda v:255 if v<128 else 0)); q.info['transparency']=255; out.append(q)
    out[0].save(os.path.join(OUTDIR,name),save_all=True,append_images=out[1:],duration=ms,loop=0,disposal=2,transparency=255,optimize=False)
if __name__=='__main__':
    degs=[i*90/N for i in range(N)]
    with Pool(6) as p:
        a=p.map_async(lg,[(9.5,[0])]); b=p.map_async(gearpic,[(0,1024)]); c=p.map_async(lg,[(4.75,[d]) for d in degs]); e=p.map_async(gearpic,[(d,384) for d in degs])
        a.get()[0].save(os.path.join(OUTDIR,'accord-logo.png')); b.get()[0].save(os.path.join(OUTDIR,'accord-gear.png')); gif(c.get(),'accord-logo.gif'); gif(e.get(),'accord-gear.gif')
