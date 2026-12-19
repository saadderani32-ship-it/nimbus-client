
import struct,zlib,math,os
w=h=128
def px(x,y):
    in_cloud = (((x-64)**2 + ((y-48)*1.25)**2) < 30**2) or (((x-42)**2 + ((y-56)*1.15)**2) < 18**2) or (((x-86)**2 + ((y-56)*1.15)**2) < 18**2) or (y>=54 and y<=70 and x>=36 and x<=92)
    r=28; bx,by,bw,bh=64,64,56,56
    in_bg = (abs(x-bx)<=bw-r and abs(y-by)<=bh) or (abs(x-bx)<=bw and abs(y-by)<=bh-r) or ((abs(x-bx)-(bw-r))**2 + (abs(y-by)-(bh-r))**2 <= r*r)
    r2=28; bw2,bh2=54,54
    in_border = (abs(x-bx)<=bw2-r2 and abs(y-by)<=bh2) or (abs(x-bx)<=bw2 and abs(y-by)<=bh2-r2) or ((abs(x-bx)-(bw2-r2))**2 + (abs(y-by)-(bh2-r2))**2 <= r2*r2)
    in_shadow = (((x-64)**2 + ((y-74)*2.2)**2) < 26**2)
    star = (x==96 and 24<=y<=32) or (y==28 and 92<=x<=100) or ((abs(x-96)+abs(y-28))<=2)
    return in_bg,in_border,in_cloud,in_shadow,star
def lerp(a,b,t): return int(a+(b-a)*t)
rows=[]
for y in range(h):
    row=bytearray([0])
    for x in range(w):
        in_bg,in_border,in_cloud,in_shadow,star = px(x,y)
        a=r=g=b=0
        if in_bg:
            t=y/(h-1)
            r=lerp(72,30,t); g=lerp(28,12,t); b=lerp(110,58,t); a=255
            dx=(x-64)/64; dy=(y-64)/64
            v=dx*dx+dy*dy
            dark=int(min(40, v*45))
            r=max(0,r-dark); g=max(0,g-dark); b=max(0,b-dark)
            if not in_border:
                r,g,b,a = 170,120,230,255
        if in_bg and in_shadow and not in_cloud:
            t=max(0,1-((x-64)**2 + ((y-74)*2.2)**2)/(26**2))
            r=int(r*(1-0.25*t)); g=int(g*(1-0.25*t)); b=int(b*(1-0.25*t))
        if in_cloud and in_bg:
            t=min(1,max(0,(y-35)/40))
            cr=lerp(250,200,t); cg=lerp(245,185,t); cb=lerp(255,235,t)
            hl=max(0,1-(((x-54)**2 + ((y-46)*1.4)**2)/(22**2)))
            cr=min(255,cr+int(20*hl)); cg=min(255,cg+int(20*hl)); cb=min(255,cb+int(15*hl))
            r,g,b,a=cr,cg,cb,255
        if in_bg and star:
            r,g,b,a=255,245,255,255
        row += bytes([r,g,b,a])
    rows.append(bytes(row))
raw=b''.join(rows)
def chunk(t,d):
    return struct.pack('>I',len(d))+t+d+struct.pack('>I',zlib.crc32(t+d)&0xffffffff)
png=b'\x89PNG\r\n\x1a\n'+chunk(b'IHDR',struct.pack('>IIBBBBB',w,h,8,6,0,0,0))+chunk(b'IDAT',zlib.compress(raw,9))+chunk(b'IEND',b'')
out = r'''C:\Users\saadd\AppData\Local\Temp\opencode\nimbus-client-source-2\nimbus-client-source\src\main\resources\assets\nimbus\icon.png'''
os.makedirs(os.path.dirname(out), exist_ok=True)
open(out,'wb').write(png)
print('ok',len(png))
