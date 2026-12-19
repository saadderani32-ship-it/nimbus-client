
from pathlib import Path
base = Path(r"C:\Users\saadd\AppData\Local\Temp\opencode\nimbus-client-source-2\nimbus-client-source")
draw = (base / 'src/main/java/dev/nimbus/gui/Draw.java').read_text(encoding='utf-8')
old = """    public static final int BG = 0x111722;
    public static final int SIDEBAR = 0x161E2B;
    public static final int ROW = 0x202B3B;
    public static final int ROW_HOVER = 0x354359;
    public static final int TEXT = 0xF1F5FF;
    public static final int SUB = 0xAAB9D0;
    public static final int OFF = 0x344258;"""
new = """    public static final int BG = 0x1D1F24;
    public static final int SIDEBAR = 0x181A1F;
    public static final int ROW = 0x2A2E36;
    public static final int ROW_HOVER = 0x3A3F49;
    public static final int TEXT = 0xF5F6F8;
    public static final int SUB = 0xB8BDC7;
    public static final int OFF = 0x3A3F48;
    public static final int PANEL = 0x23262D;
    public static final int OUTLINE = 0x4A4F59;
    public static final int SURFACE = 0x2F333B;"""
assert old in draw
(base / 'src/main/java/dev/nimbus/gui/Draw.java').write_text(draw.replace(old,new), encoding='utf-8')

iface = (base / 'src/main/java/dev/nimbus/module/InterfaceModule.java').read_text(encoding='utf-8')
repls = [
    ('super("Interface", "Colors and animation of this menu.", Category.SETTINGS);',
     'super("Interface", "Colors and appearance of the menu.", Category.SETTINGS);'),
    ('accent = add(new ColorSetting("Accent Color", 0xAFC9FF));',
     'accent = add(new ColorSetting("Accent Color", 0xB48CFF));'),
    ('radius = add(new NumberSetting("Corner Radius", 9, 0, 12, 1, " px"));',
     'radius = add(new NumberSetting("Corner Radius", 12, 2, 16, 1, " px"));'),
    ('opacity = add(new NumberSetting("Glass Opacity", 76, 40, 100, 1, "%"));',
     'opacity = add(new NumberSetting("Panel Opacity", 96, 40, 100, 1, "%"));'),
]
for a,b in repls:
    assert a in iface, a
    iface = iface.replace(a,b)
(base / 'src/main/java/dev/nimbus/module/InterfaceModule.java').write_text(iface, encoding='utf-8')
print('ok')
