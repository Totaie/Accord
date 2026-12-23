"""Small software renderer for block models: textured boxes, orthographic view, z-buffer, supersampling."""
import numpy as np, math
from PIL import Image, ImageFilter

BRASS = [(66,34,14),(96,53,20),(128,75,27),(160,99,34),(190,125,44),(214,152,57),(235,183,80),(249,212,118),(255,238,176)]
STEEL = [(24,24,30),(36,36,44),(50,51,60),(68,70,80),(90,93,104),(118,122,134),(150,155,166),(184,189,198),(214,218,224)]
def ramp(pal, v):
    v = min(max(v, 0), len(pal)-1); i = int(v); f = v-i
    a = np.array(pal[i], float); b = np.array(pal[min(i+1, len(pal)-1)], float)
    return a+(b-a)*f

def rotx(a): c,s=math.cos(a),math.sin(a); return np.array([[1,0,0],[0,c,-s],[0,s,c]])
def roty(a): c,s=math.cos(a),math.sin(a); return np.array([[c,0,s],[0,1,0],[-s,0,c]])
def rotz(a): c,s=math.cos(a),math.sin(a); return np.array([[c,-s,0],[s,c,0],[0,0,1]])

class Scene:
    """x right, y up, z towards the viewer. Quads are (4 corners, normal, colour)."""
    def __init__(self): self.q=[]
    def box(self, lo, hi, shade, m=None, off=(0,0,0), pal=BRASS, skip=()):
        """A box cut into one-unit texels. shade(face, u, v, nu, nv) gives the palette level."""
        lo=np.array(lo,float); hi=np.array(hi,float); m=np.eye(3) if m is None else m; off=np.array(off,float)
        for name,(ax,s,ua,va) in dict(front=(2,1,0,1),back=(2,-1,0,1),right=(0,1,2,1),left=(0,-1,2,1),top=(1,1,0,2),bottom=(1,-1,0,2)).items():
            if name in skip: continue
            n=np.zeros(3); n[ax]=s
            us=np.linspace(lo[ua],hi[ua],max(1,round(hi[ua]-lo[ua]))+1); vs=np.linspace(lo[va],hi[va],max(1,round(hi[va]-lo[va]))+1)
            nu,nv=len(us)-1,len(vs)-1
            for i in range(nu):
                for j in range(nv):
                    c=np.zeros((4,3)); c[:,ax]=hi[ax] if s>0 else lo[ax]
                    c[:,ua]=[us[i],us[i+1],us[i+1],us[i]]; c[:,va]=[vs[j],vs[j],vs[j+1],vs[j+1]]
                    self.q.append((c@m.T+off, m@n, ramp(pal,shade(name,i,j,nu,nv))))
    def render(self, view, scale, size, centre, light=(-0.35,0.75,0.65), ss=3, amb=0.60, spin=None):
        W,H=size[0]*ss,size[1]*ss; k=scale*ss
        rgb=np.zeros((H,W,3)); a=np.zeros((H,W)); zb=np.full((H,W),-1e9)
        L=np.array(light,float); L/=np.linalg.norm(L)
        for c,n,col in self.q:
            if spin is not None: c=c@spin.T; n=spin@n
            nn=view@n
            if nn[2]<=1e-3: continue
            p=c@view.T; x=p[:,0]*k+centre[0]*ss; y=-p[:,1]*k+centre[1]*ss; z=p[:,2]
            x0,x1=max(0,int(math.floor(x.min()))),min(W,int(math.ceil(x.max()))+1); y0,y1=max(0,int(math.floor(y.min()))),min(H,int(math.ceil(y.max()))+1)
            if x1<=x0 or y1<=y0: continue
            e1=(x[1]-x[0],y[1]-y[0]); e2=(x[3]-x[0],y[3]-y[0]); d=e1[0]*e2[1]-e1[1]*e2[0]
            if abs(d)<1e-9: continue
            X,Y=np.meshgrid(np.arange(x0,x1)+.5-x[0],np.arange(y0,y1)+.5-y[0])
            u=(X*e2[1]-Y*e2[0])/d; v=(Y*e1[0]-X*e1[1])/d
            Z=z[0]+u*(z[1]-z[0])+v*(z[3]-z[0])
            sub=zb[y0:y1,x0:x1]; ok=(u>=-1e-3)&(u<=1.001)&(v>=-1e-3)&(v<=1.001)&(Z>sub)
            if not ok.any(): continue
            br=amb+(1-amb)*1.45*max(0,float(n@L)); br=min(br,1.25)
            sub[ok]=Z[ok]; rgb[y0:y1,x0:x1][ok]=np.clip(col*br,0,255); a[y0:y1,x0:x1][ok]=1
        rgb=rgb.reshape(size[1],ss,size[0],ss,3).sum((1,3)); al=a.reshape(size[1],ss,size[0],ss).sum((1,3))
        rgb=np.where(al[...,None]>0,rgb/np.maximum(al,1)[...,None],0)
        return Image.fromarray(np.dstack([rgb,al/(ss*ss)*255]).round().clip(0,255).astype('uint8'),'RGBA')

def noise(*k):
    h=2166136261
    for x in k: h=((h^(int(x)&0xffff))*16777619)&0xffffffff
    h^=h>>13; h=(h*0x5bd1e995)&0xffffffff; h^=h>>15
    return (h&0xffff)/65535

def outline(im, r, col=(38,20,10), blur=0):
    """A dark edge of r pixels around the shape, as Minecraft's own title has."""
    a=np.asarray(im.getchannel('A')).astype(float)/255; H,W=a.shape; g=a.copy(); R=int(math.ceil(r))
    for dy in range(-R,R+1):
        for dx in range(-R,R+1):
            if dx*dx+dy*dy<=r*r+.3: g=np.maximum(g,np.roll(np.roll(a,dy,0),dx,1))
    m=Image.fromarray((g*255).astype('uint8'))
    base=Image.new('RGBA',im.size,col+(0,)); base.putalpha(m); return Image.alpha_composite(base,im)

def gear(sc, depth=5.0):
    """Eight-tooth brass cog, 34 units across, from boxes turned in 45 degree steps (as Create's own cog is).
    Everything repeats after a quarter turn, so an animation only needs 90 degrees."""
    def ring(f,i,j,nu,nv):
        n=noise(f=='front',i,j,1)
        if f=='front':
            if j==nv-1: return 7.3+n*.5
            if j==0: return 2.6+n*.5
            if i in (nu//2-2,nu//2+1) and j==nv//2: return 2.2     # rivets
            if j==1: return 5.6+n*.5
            return 4.6+n*.9
        return 3.2+n*.9
    def tooth(f,i,j,nu,nv):
        n=noise(i,j,f=='front',7)
        if f=='front':
            if j==nv-1: return 7.4+n*.6
            if j==0: return 3.6+n*.4
            if i in (0,nu-1): return 6.4+n*.5
            return 5.2+n*.8
        return 3.4+n*1.1
    def spoke(f,i,j,nu,nv):
        n=noise(i,j,11); return (4.0 if i==1 else 3.0)+n*.6 if f=='front' else 2.0+n*.6
    def hub(f,i,j,nu,nv):
        n=noise(i,j,13)
        if f=='front': return 7.0+n*.5 if i in (0,nu-1) or j in (0,nv-1) else 4.6+n*.5
        return 3.4+n*.8
    def axle(f,i,j,nu,nv):
        n=noise(i,j,17)
        if f=='front': return 5.4+n*.6 if i in (0,nu-1) or j in (0,nv-1) else 3.2+n*.5
        return 2.5+n*.6
    h=depth/2
    for k in range(8):
        m=rotz(k*math.pi/4); e=.03*(k%2)
        sc.box((-4.75,7.4,-h+e),(4.75,12.0,h-e),ring,m)
        sc.box((-2.7,11.8,-h+.7+e),(2.7,17.0,h-.7-e),tooth,m)
    for k in range(4):
        sc.box((-1.5,2.5,-h+1.3),(1.5,8.2,h-1.3),spoke,rotz(k*math.pi/2))
    sc.box((-3.5,-3.5,-h-.6),(3.5,3.5,h+.6),hub)
    sc.box((-2.6,-2.6,-h-.2),(2.6,2.6,h+.2),lambda *a:3.0,rotz(math.pi/4))
    sc.box((-2,-2,-h-1.8),(2,2,h+2.0),axle,pal=STEEL)
    return sc

FONT={ # 6 x 9 blocks, strokes two thick
'B':["XXXXX.","XXXXXX","XX..XX","XXXXX.","XXXXX.","XX..XX","XX..XX","XXXXXX","XXXXX."],
'R':["XXXXX.","XXXXXX","XX..XX","XX..XX","XXXXX.","XXXXX.","XX.XXX","XX..XX","XX..XX"],
'A':[".XXXX.","XXXXXX","XX..XX","XX..XX","XXXXXX","XXXXXX","XX..XX","XX..XX","XX..XX"],
'S':[".XXXXX","XXXXXX","XX....","XXXXX.",".XXXXX","....XX","....XX","XXXXXX","XXXXX."],
'C':[".XXXXX","XXXXXX","XX....","XX....","XX....","XX....","XX....","XXXXXX",".XXXXX"],
'D':["XXXXX.","XXXXXX","XX..XX","XX..XX","XX..XX","XX..XX","XX..XX","XXXXXX","XXXXX."],
'O':[".XXXX.","XXXXXX","XX..XX","XX..XX","XX..XX","XX..XX","XX..XX","XXXXXX",".XXXX."]}
def letter(sc, ch, x, y=0, u=3.0, depth=9.0, sub=3):
    """One letter; every block of it is `sub` texels wide, bright on top and left, dark below, warm in the middle."""
    g=FONT[ch]; H=len(g); f=lambda c,r: 0<=r<H and 0<=c<6 and g[r][c]=='X'; t=u/sub
    for r in range(H):
        for c in range(6):
            if not f(c,r): continue
            x0=x+c*u; y0=y+(H-1-r)*u
            def shade(face,i,j,nu,nv,c=c,r=r):
                n=noise(i+c*sub+ord(ch)*31+int(x)*3,j+(H-r)*sub,face=='front',5)
                if face!='front': return (1.7 if face in('right','left') else 1.2)+n*1.1
                up=(H-1-r)*sub+j; base=3.6+2.9*(up/(H*sub-1))
                if j==nv-1 and not f(c,r-1): return 7.7+n*.4
                if i==0 and not f(c-1,r): return base+1.5+n*.3
                if j==0 and not f(c,r+1): return base-1.5+n*.3
                if i==nu-1 and not f(c+1,r): return base-1.1+n*.3
                return base+(n-.5)*1.1
            skip=['back']+[s for s,(dc,dr) in dict(right=(1,0),left=(-1,0),top=(0,-1),bottom=(0,1)).items() if f(c+dc,r+dr)]
            # texel size is t: scale the box so that one unit = one texel
            m=np.diag([t,t,depth/ round(depth/t)])
            sc.box((0,0,-round(depth/t)/2),(sub,sub,round(depth/t)/2),shade,m,(x0,y0,0),skip=skip)
