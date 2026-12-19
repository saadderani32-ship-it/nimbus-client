
from pathlib import Path
base = Path(r"C:\Users\saadd\AppData\Local\Temp\opencode\nimbus-client-source-2\nimbus-client-source")
p = base / 'src/main/java/dev/nimbus/gui/Draw.java'
s = p.read_text(encoding='utf-8')
old = """    public static final int BG = 0x1D1F24;
    public static final int SIDEBAR = 0x181A1F;
    public static final int ROW = 0x2A2E36;
    public static final int ROW_HOVER = 0x3A3F49;
    public static final int TEXT = 0xF5F6F8;
    public static final int SUB = 0xB8BDC7;
    public static final int OFF = 0x3A3F48;
    public static final int PANEL = 0x23262D;
    public static final int OUTLINE = 0x4A4F59;
    public static final int SURFACE = 0x2F333B;"""
new = """    public static final int BG = 0x1C1C1E;
    public static final int SIDEBAR = 0x171718;
    public static final int ROW = 0x2C2C2E;
    public static final int ROW_HOVER = 0x3A3A3C;
    public static final int TEXT = 0xF5F5F7;
    public static final int SUB = 0xAEAEB2;
    public static final int OFF = 0x48484A;
    public static final int PANEL = 0x242426;
    public static final int OUTLINE = 0x3A3A3C;
    public static final int SURFACE = 0x2C2C2E;"""
if old not in s:
    print('NOTFOUND')
else:
    p.write_text(s.replace(old,new), encoding='utf-8')
    print('ok')
