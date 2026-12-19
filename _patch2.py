
from pathlib import Path
base = Path(r"C:\Users\saadd\AppData\Local\Temp\opencode\nimbus-client-source-2\nimbus-client-source")
# HudPanel
p = base / 'src/main/java/dev/nimbus/module/HudPanel.java'
s = p.read_text(encoding='utf-8')
s = s.replace('Draw.round(g,8,y,w,h,5,0x101722,.84f);','Draw.round(g,8,y,w,h,8,Draw.BG,.90f);')
s = s.replace('Draw.text(g,Draw.clip(title,w-12),14,y+5,color,1);','Draw.text(g,Draw.clip(title,w-12),14,y+5,color,1);')
p.write_text(s, encoding='utf-8')
# HudRenderer
p = base / 'src/main/java/dev/nimbus/render/HudRenderer.java'
s = p.read_text(encoding='utf-8')
s = s.replace('Draw.round(g,x,6,w,16,5,0x101722,.85f);','Draw.round(g,x,6,w,16,8,Draw.BG,.92f);')
s = s.replace('Draw.text(g,msg,x+7,10,0xE4F0FF,1);','Draw.text(g,msg,x+7,10,Draw.TEXT,1);')
p.write_text(s, encoding='utf-8')
# PlayerRadar uses hardcoded panel color
p = base / 'src/main/java/dev/nimbus/module/PlayerRadar.java'
s = p.read_text(encoding='utf-8')
s = s.replace('Draw.round(g,x,y,side,side+14,5,0x101722,.88f);','Draw.round(g,x,y,side,side+14,8,Draw.BG,.92f);')
p.write_text(s, encoding='utf-8')
print('ok')
