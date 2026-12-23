import sys,math,json,os; HERE=os.path.dirname(os.path.abspath(__file__)); sys.path.insert(0,HERE)
from vox import *
OUT=os.path.join(HERE,'images','')
U=3.0; ADV=7*U; H=9*U
VIEW=roty(math.radians(-10))@rotx(math.radians(-20))
def word(lines, k, pad=16, ss=3, gearscale=1.12):
    """lines: list of strings, '*' is the gear. Returns (image without gear, gear centres in px, gear size)."""
    sc=Scene(); centres=[]; wmax=0; ys=[]
    for li,t in enumerate(lines):
        y=-li*(H+4.5*U); x=0
        for ch in t:
            if ch==' ': x+=3.2*U; continue
            if ch=='*': x+=1.4*U; centres.append((x+4.7*U,y+H/2)); x+=11.8*U; continue
            letter(sc,ch,x,y,U); x+=ADV
        ys.append(x-U); wmax=max(wmax,x-U)
    pts=np.array([[x,y,z] for x in (0,wmax) for y in (-(len(lines)-1)*(H+4.5*U),H) for z in (-4.5,4.5)])@VIEW.T*k
    x0,x1=pts[:,0].min(),pts[:,0].max(); y0,y1=pts[:,1].min(),pts[:,1].max()
    W=int(x1-x0+2*pad); Ht=int(y1-y0+2*pad); c=(pad-x0,pad+y1)
    im=sc.render(VIEW,k,(W,Ht),c,ss=ss)
    cs=[]
    for gx,gy in centres:
        p=VIEW@np.array([gx,gy,0]); cs.append((c[0]+p[0]*k,c[1]-p[1]*k))
    return im,cs,W,Ht
def gearframe(k,size,deg,ss=3,depth=6,scale=1.0,view=VIEW,edge=0):
    im=gear(Scene(),depth).render(view,k*scale,(size,size),(size/2,size/2),ss=ss,spin=rotz(math.radians(-deg)))
    return outline(im,edge) if edge else im
if __name__=='__main__':
    k=float(sys.argv[1]) if len(sys.argv)>1 else 5
    im,cs,W,Ht=word(["BRASS ACC*RD"],k,pad=30)
    print(W,Ht,cs)
    im=outline(im,k*.75); gs=int(k*40)
    bg=Image.new('RGBA',(W,Ht+60),(60,70,88,255)); bg.alpha_composite(im,(0,30))
    g=gearframe(k,gs,0,edge=k*.75); bg.alpha_composite(g,(int(cs[0][0]-gs/2),int(cs[0][1]-gs/2)+30)); bg.save('/tmp/l.png')
