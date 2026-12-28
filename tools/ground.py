"""Draws assets/ground.webp, the picture behind the top of every page: the curve of the earth from a plane's window at first
light, and the layers of air over it. Needs numpy and Pillow.   python3 tools/ground.py"""
import numpy as np
from PIL import Image
W,H=780,1700
def h(c): return (np.array([int(c[i:i+2],16) for i in (1,3,5)],float)/255)**2.2
y,x=np.mgrid[0:H,0:W].astype(float); u=(x+.5)/W; v=y/W
rng=np.random.default_rng(3)
def ease(q,a,b):
    k=np.clip((q-a)/(b-a),0,1); return k*k*(3-2*k)
def mix(a,c,k): return a+(h(c)-a)*np.clip(k,0,1)[...,None]
def fold(s,up,fade,p=1.5): return np.where(s<0,np.exp(-(s/up)**2),np.exp(-(np.abs(s)/fade)**p))
def lines(a,k,al,five=5,strong=2.0,col='#E9E0D0'):
    gy,gx=np.gradient(k); d=np.abs(k-np.round(k))/np.maximum(np.hypot(gx,gy),1e-4); n=np.round(k); b=np.mod(n,five)==0
    ln=np.clip(np.where(b,1.5,.7)+.5-d,0,1)*np.where(b,al*strong,al)
    return a,ln,col
def save(n,a,ln,col='#E9E0D0',shade=1):
    a=a+(h(col)-a)*ln[...,None]
    a=np.clip(a,0,1)**(1/2.2)+rng.normal(size=(H,W))[...,None]*.004
    Image.fromarray((np.clip(a,0,1)*255).astype('uint8')).save(n,quality=88)
full=lambda c: np.ones((H,W,3))*h(c)
# 2 navy: the curve of the earth from a plane's window at first light, and the layers of air over it
cx,cy,R=.05,3.63,3.60
r=np.hypot(u-cx,v-cy); s=r-R      # over the edge s > 0: the sky; under it the earth
far=ease(u,.05,.95)
a=full('#080C15'); a=mix(a,'#263247',np.exp(-np.clip(s,0,9)/.32)*(s>0)+ (s<=0)*0)
sky=np.where(s>0,1,0)
a=mix(a,'#45566D',np.exp(-np.clip(s,0,9)/.17)*sky*(.35+.5*far)); a=mix(a,'#937A44',np.exp(-(np.clip(s,0,9)/.12)**1.3)*sky*far*.85); a=mix(a,'#DFD3B8',np.exp(-(np.clip(s,0,9)/.035)**1.2)*sky*far*.7)
e=np.exp(-np.clip(-s,0,9)/.5); earth=full('#080C15'); earth=mix(earth,'#263247',e*(.35+.65*far)*.65); earth=mix(earth,'#476767',e*far*.35); 
k=np.clip(s*W/3+.5,0,1); a=earth+(a-earth)*k[...,None]
_,ln,_=lines(a,(r-R)*W/21,.085); save('assets/ground.webp',a,ln*(.4+.6*far))
