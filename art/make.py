import os,sys; sys.path.insert(0,os.path.dirname(os.path.abspath(__file__)))
from logo import *; from PIL import ImageEnhance, ImageDraw
P=os.environ.get('SHOTS','')  # folder with the screenshots behind the banner
def menu():
    k=4.75; e=3.5
    im,cs,W,H=word(["BRASS ACC*RD"],k,pad=6); im=outline(im,e); im.save(OUT+'logo.png'); 
    fs=int(math.ceil(k*38/8)*8); sheet=Image.new('RGBA',(fs*8,fs*4))
    for i in range(32): sheet.alpha_composite(gearframe(k,fs,i*90/32,edge=e),(i%8*fs,i//8*fs))
    sheet.save(OUT+'gear.png'); print('LOGO_W',W,'LOGO_H',H,'GEAR_X %.5f GEAR_Y %.5f GEAR_SIZE %.5f FRAME %d'%(cs[0][0]/W,cs[0][1]/H,fs/W,fs))
def shadow(im,off,blur,a=.6):
    s=Image.new('RGBA',im.size,(8,5,3,0)); s.putalpha(im.getchannel('A').point(lambda v:int(v*a)))
    c=Image.new('RGBA',im.size,(0,0,0,0)); c.paste(s,off); return c.filter(ImageFilter.GaussianBlur(blur))
def bg(src,w,h,blur,box=None,dark=.8):
    b=Image.open(P+src).convert('RGB'); W,H=b.size; r=w/h
    if box: b=b.crop(tuple(int(v*(W if i%2==0 else H)) for i,v in enumerate(box)))
    W,H=b.size; cw=min(W,int(H*r)); ch=min(H,int(W/r)); b=b.crop(((W-cw)//2,(H-ch)//2,(W-cw)//2+cw,(H-ch)//2+ch)).resize((w,h),Image.LANCZOS)
    if blur: b=b.filter(ImageFilter.GaussianBlur(blur))
    b=ImageEnhance.Brightness(b).enhance(dark)
    v=np.asarray(b).astype(float); y,x=np.mgrid[0:h,0:w]; d=np.hypot((x-w/2)/(w/2),(y-h/2)/(h/2)); v*=np.clip(1.06-.38*np.clip(d-.45,0,1),0,1.06)[...,None]
    return Image.fromarray(v.clip(0,255).astype('uint8')).convert('RGBA')
def icon():
    v=roty(math.radians(-24))@rotx(math.radians(-20)); S=1024
    g=outline(gear(Scene(),8).render(v,24.5,(S,S),(S/2,S/2),ss=2,spin=rotz(math.radians(-22.5+11))),11)
    b=bg('gallery-3-ridge-golden-hour-over-the-bay.jpg',S,S,5,dark=.86); b.alpha_composite(shadow(g,(10,26),22,.75)); b.alpha_composite(g)
    b=b.convert('RGB'); b.resize((512,512),Image.LANCZOS).save(OUT+'icon.png'); 
    g2=outline(gear(Scene(),8).render(v,24.5,(S,S),(S/2,S/2),ss=2,spin=rotz(math.radians(-11))),22); g2.resize((64,64),Image.LANCZOS).save(OUT+'server-icon.png'); g.resize((512,512),Image.LANCZOS).save(OUT+'gear-512.png')
def banner():
    w,h=1600,520; b=bg('gallery-1-front-range-over-the-plains.jpg',w,h,1.2,dark=.82)
    k=5.1; im,cs,W,H=word(["BRASS ACC*RD"],k,pad=60); im=outline(im,4); fs=int(k*40); im.alpha_composite(gearframe(k,fs,10,edge=4),(int(cs[0][0]-fs/2),int(cs[0][1]-fs/2)))
    x,y=(w-W)//2,(h-H)//2; s=shadow(im,(0,12),12,.85); b.alpha_composite(s,(x,y)); b.alpha_composite(im,(x,y)); b.convert('RGB').save(OUT+'banner.jpg',quality=92); im.save(OUT+'logo-full.png')
menu(); icon(); banner()
