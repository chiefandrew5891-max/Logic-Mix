"""Rebuilds res/drawable-nodpi/nl_* from assets_source/number_logic/originals/ keeping the exact canvas size and placement
of the current files; only colour and alpha are fixed (premultiplied resize, no global alpha loss). Run from the repo root."""
from PIL import Image, ImageFilter, ImageChops
import numpy as np
SRC="assets_source/number_logic/originals/"; DST="app/src/main/res/drawable-nodpi/"
NAMES=["nl_scale_base","nl_scale_pan","nl_scale_beam","nl_weight_1","nl_weight_2","nl_weight_3","nl_coin","nl_coin_glow"]
def bbox(im): return im.getchannel(3).point(lambda v:255 if v>8 else 0).getbbox()
def premul_resize(im,box,size):
    P=int(max(0,-box[0],-box[1],box[2]-im.width,box[3]-im.height))+2   # transparent margin when the old canvas reached past the image
    a=np.pad(np.asarray(im.convert("RGBA"),np.float32)/255,((P,P),(P,P),(0,0))); a[...,:3]*=a[...,3:]
    box=tuple(v+P for v in box)
    ch=[Image.fromarray(a[...,i]).resize(size,Image.LANCZOS,box=box) for i in range(4)]
    o=np.stack([np.asarray(c) for c in ch],-1).clip(0,1); al=o[...,3:]
    rgb=np.where(al>1e-4,o[...,:3]/np.maximum(al,1e-4),0).clip(0,1)
    al=np.where(al>=0.97,1.0,al)                       # opaque metal stays opaque
    return Image.fromarray((np.concatenate([rgb,al],-1)*255+.5).astype(np.uint8),"RGBA")
for n in NAMES:
    o=Image.open(SRC+n+".png").convert("RGBA"); cur=Image.open(DST+n+".png"); W,H=cur.size
    (ox0,oy0,ox1,oy1),(cx0,cy0,cx1,cy1)=bbox(o),bbox(cur)
    s=((cx1-cx0)/(ox1-ox0)+(cy1-cy0)/(oy1-oy0))/2     # previous scale: current px per original px
    if n=="nl_scale_beam": s=W/(ox1-ox0); cx0=cy0=0    # beam was cropped to 768x192 at its bbox origin
    bx0=ox0-cx0/s; by0=oy0-cy0/s                       # original coords of the canvas origin
    box=(bx0,by0,bx0+W/s,by0+H/s)
    if n=="nl_scale_base":
        # fitted transform of the current file; the beam arms and finial were cut out for separate animation and must stay cut
        s,tx,ty=0.42,-7,3; box=(-tx/s,-ty/s,(W-tx)/s,(H-ty)/s)
    out=premul_resize(o,box,(W,H))
    if n=="nl_scale_base":
        keep=cur.getchannel(3).point(lambda v:255 if v>0 else 0).filter(ImageFilter.MaxFilter(5))
        out.putalpha(ImageChops.multiply(out.getchannel(3),keep))
    out.save(DST+n+".png",optimize=True); print(n,(W,H),round(s,4))
