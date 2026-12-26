"""mkmap.py <map png, 1 px = 1 block> <x0> <z0> <heights.bin> <out dir>: the files for the recon map station (four zoom levels and the height of the ground)"""
import sys,struct,numpy as np; from PIL import Image; Image.MAX_IMAGE_PIXELS=None
src,x0,z0,hb,out=sys.argv[1],int(sys.argv[2]),int(sys.argv[3]),sys.argv[4],sys.argv[5]; import os; os.makedirs(out,exist_ok=True)
im=Image.open(src); 
bg=Image.new("RGB",im.size,(14,17,22)); a=im.convert("RGBA"); bg.paste(a,mask=a.getchannel("A")); info={}
for n,s,c in(("all",40,96),("wide",24,96),("far",16,96),("near",8,24)):
    p=bg.reduce(s).quantize(c,method=Image.Quantize.MEDIANCUT,dither=Image.Dither.NONE); f=f"{out}/map.{n}"; p.save(f,"PNG",optimize=True); info[n]=(s,p.size,os.path.getsize(f))
d=np.fromfile(hb,dtype=np.dtype([("x",">i4"),("z",">i4"),("h",">i2",(4,))])); cx,cz=d["x"]*16//32,d["z"]*16//32; X,Z=cx.min(),cz.min(); g=np.zeros((cz.max()-Z+1,cx.max()-X+1),int)
np.maximum.at(g,(cz-Z,cx-X),(d["h"].max(1)+64+1)//2+0); g=np.clip(g,0,255); h,w=g.shape
raw=f"reconmap {X*32} {Z*32} 32 {w} {h}\n".encode()+g.astype("u1").tobytes(); open(f"{out}/map.heights","wb").write(raw)
open(f"{out}/map.info","w").write("{ x = %d, z = %d, w = %d, h = %d, all = 40, wide = 24, far = 16, near = 8 }"%(x0,z0,im.size[0],im.size[1])); print(info,"heights",len(raw),"highest",g.max()*2-64,"total",sum(os.path.getsize(f"{out}/{f}") for f in os.listdir(out)))
