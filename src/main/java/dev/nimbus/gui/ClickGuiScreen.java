package dev.nimbus.gui;

import java.util.ArrayList;
import java.nio.file.Path;
import dev.nimbus.module.SkinChanger;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.mojang.blaze3d.platform.InputConstants;

import dev.nimbus.Config;
import dev.nimbus.Keybinds;
import net.minecraft.client.KeyMapping;
import dev.nimbus.module.Category;
import dev.nimbus.module.InterfaceModule;
import dev.nimbus.module.Module;
import dev.nimbus.module.ModuleManager;
import dev.nimbus.setting.BoolSetting;
import dev.nimbus.setting.ColorSetting;
import dev.nimbus.setting.ModeSetting;
import dev.nimbus.setting.NumberSetting;
import dev.nimbus.setting.Setting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * Single-window ClickGUI: module list on the left, settings of the selected module on the right.
 * Hit regions are rebuilt every frame while drawing, so layout and input can never drift apart.
 */
public class ClickGuiScreen extends Screen {
    private interface Click {
        void run(double mx, double my, int button);
    }

    private interface Drag {
        void run(double mx, double my);
    }

    private static final class Region {
        final int x, y, w, h;
        final boolean scrolled;
        final Click click;
        final Drag drag;

        Region(int x, int y, int w, int h, boolean scrolled, Click click, Drag drag) {
            this.x = x;
            this.y = y;
            this.w = w;
            this.h = h;
            this.scrolled = scrolled;
            this.click = click;
            this.drag = drag;
        }

        boolean hit(double mx, double my) {
            return mx >= x && mx < x + w && my >= y && my < y + h;
        }
    }

    private record Key(Object owner, int id) {
    }

    private final Map<Key, Float> anims = new HashMap<>();
    private final List<Region> regions = new ArrayList<>();
    private Region activeDrag;
    private Module selected;
    private KeyMapping capturingKey;
    private String keyHint = "";
    private ColorSetting openColor;
    private ModeSetting openMode;

    private float scroll;
    private float scrollTarget;
    private float maxScroll;
    private int viewTop;
    private int viewBottom;
    private int sidebarTop, sidebarBottom;
    private int sidebarLeft, sidebarRight;
    private int sidebarScroll, sidebarMaxScroll;

    private long lastNanos = System.nanoTime();
    private float dt;
    private int mouseX;
    private int mouseY;

    public ClickGuiScreen() {
        super(Component.literal("Nimbus"));
        selected = ModuleManager.all().get(0);
        anims.put(new Key("open", 0), 0f);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void removed() {
        capturingKey = null;
        Config.save();
    }

    // ------------------------------------------------------------------ helpers

    private float anim(Object owner, int id, float target) {
        Key k = new Key(owner, id);
        float cur = anims.getOrDefault(k, target);
        float speed = 14f * InterfaceModule.INSTANCE.animSpeed.getF();
        cur += (target - cur) * Math.min(1f, dt * speed);
        if (Math.abs(target - cur) < 0.002f) {
            cur = target;
        }
        anims.put(k, cur);
        return cur;
    }

    private int accent() {
        return InterfaceModule.INSTANCE.accentRgb();
    }

    private boolean hoverInView(int x, int y, int w, int h) {
        return mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h
                && mouseY >= viewTop && mouseY < viewBottom;
    }

    private boolean hover(int x, int y, int w, int h) {
        return mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h;
    }

    private void region(int x, int y, int w, int h, boolean scrolled, Click click, Drag drag) {
        regions.add(new Region(x, y, w, h, scrolled, click, drag));
    }

    private static double clamp01(double v) {
        return Math.max(0.0, Math.min(1.0, v));
    }

    // ------------------------------------------------------------------ render

    @Override
    public void renderBackground(GuiGraphics g,int mouseX,int mouseY,float delta) {
        // Nimbus owns its background; prevent a second vanilla background/blur pass.
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float partialTick) {
        long now = System.nanoTime();
        dt = Math.min(0.05f, (now - lastNanos) / 1.0e9f);
        lastNanos = now;
        mouseX = mx;
        mouseY = my;

        float open = anim("open", 0, 1f);
        Draw.fade = open;
        regions.clear();

        InterfaceModule ui = InterfaceModule.INSTANCE;
        int radius = ui.radius.getInt();
        float winAlpha = ui.opacity.getF() / 100f;
        int accent = ui.accentRgb();
        int accent2 = ui.accent2Rgb();

        // Use Minecraft's actual menu blur, not a simulated texture or extra shader.
        if(ui.blur.get())renderBlurredBackground(g);
        g.nextStratum();
        g.fill(0, 0, width, height, Draw.col(0x090F1B, 0.27f));

        int ww = Math.min(660, width - 22);
        int wh = Math.min(380, height - 20);
        int wx = (width - ww) / 2;
        int wy = (height - wh) / 2 + (int) ((1f - open) * 8);
        int sideW = Math.min(178, Math.max(110, ww / 3));
        int gap = 7;

        // Floating, translucent single-surface panel with a subtle light edge.
        Draw.round(g,wx-3,wy-3,ww+6,wh+6,radius+3,0x05070B,.25f);
        Draw.round(g,wx,wy,ww,wh,radius,0xC0D4F5,.16f);
        Draw.round(g,wx+1,wy+1,ww-2,wh-2,Math.max(0,radius-1),Draw.BG,winAlpha);
        Draw.round(g,wx+5,wy+5,sideW-7,wh-10,Math.max(3,radius-2),Draw.SIDEBAR,.45f);
        Draw.rect(g,wx+sideW,wy+12,1,wh-24,0x9EB7DE,.18f);
        g.nextStratum();
        Draw.bold(g,"Nimbus",wx+15,wy+13,0xFFFFFF,1);
        Draw.text(g,"CLIENT",wx+15,wy+26,Draw.SUB,.86f);
        Draw.rect(g,wx+13,wy+39,sideW-26,1,0xC0D4F5,.14f);
        drawSidebar(g,wx,wy+46,sideW,wh-62,radius);
        Draw.text(g,"v1.4.0",wx+15,wy+wh-15,Draw.SUB,.85f);

        int px=wx+sideW+gap+13;
        int pw=ww-sideW-gap-26;
        drawPane(g,px,wy+15,pw,wy+wh-13);
        Draw.fade = 1;
    }

    private void sidebarRegion(int x,int y,int w,int h,Click click) {
        int top=Math.max(y,sidebarTop), bottom=Math.min(y+h,sidebarBottom);
        if(bottom>top)region(x,top,w,bottom-top,false,click,null);
    }

    private void drawSidebar(GuiGraphics g, int x, int y, int w, int h, int radius) {
        sidebarTop = y;
        sidebarBottom = y + Math.max(0,h);
        sidebarLeft = x;
        sidebarRight = x + w;
        int rowHeight = Math.max(13, Math.min(24, (h - 40) / ModuleManager.all().size() - 1));
        // Two category captions, three gaps, nine module rows.
        int contentHeight=1+24+15+ModuleManager.all().size()*(rowHeight+1);
        sidebarMaxScroll=Math.max(0,contentHeight-h);
        sidebarScroll=Math.max(0,Math.min(sidebarMaxScroll,sidebarScroll));
        g.enableScissor(x+5,sidebarTop,x+w-5,sidebarBottom);
        int cy = y + 1 - sidebarScroll;
        for (Category category : Category.values()) {
            List<Module> modules = ModuleManager.in(category);
            if (modules.isEmpty()) {
                continue;
            }
            if (category != Category.SETTINGS) {
                Draw.text(g, category.label.toUpperCase(), x + 12, cy, Draw.SUB, 0.9f);
                cy += 12;
            }

            for (Module m : modules) {
                int rx = x + 10;
                int rw = w - 20;
                int rh = rowHeight;
                boolean sel = m == selected;
                boolean hov = hover(rx, cy, rw, rh) && mouseY>=sidebarTop && mouseY<sidebarBottom;
                float selA = anim(m, 1, sel ? 1f : 0f);
                float hovA = anim(m, 2, hov ? 1f : 0f);

                float bgA = Math.max(selA * 0.9f, hovA * 0.5f);
                if (bgA > 0.01f) {
                    Draw.round(g, rx, cy, rw, rh, 6, Draw.ROW_HOVER, bgA*.8f);
                }
                if (selA > 0.01f) {
                    Draw.round(g, rx, cy + 2, 2, rh-4, 1, accent(), selA);
                }
                String name = m instanceof InterfaceModule ? "Settings" : m.name;
                KeyMapping binding = Keybinds.forModule(m);
                int buttonWidth = 28;
                int bx = rx + rw - buttonWidth - 18;
                int dotX = rx + rw - 13;
                int nameWidth = m.toggleable ? bx - rx - 10 : rw - 14;
                Draw.text(g, Draw.clip(name,nameWidth), rx+7, cy+(rh-8)/2,
                        sel ? Draw.TEXT : 0xB6C2D5, 1f);

                if (m.toggleable) {
                    float on = anim(m, 3, m.isEnabled() ? 1f : 0f);
                    Draw.round(g, dotX+4, cy+(rh-5)/2, 5, 5, 2,
                            Draw.lerp(Draw.OFF, 0xFFFFFF, on), 1f);
                    String label = capturingKey == binding ? "..." : Keybinds.label(binding);
                    int bh = Math.max(10, Math.min(16, rh - 2));
                    int by = cy + (rh - bh) / 2;
                    Draw.round(g, bx, by, buttonWidth, bh, 3,
                            capturingKey == binding ? accent() : Draw.OFF, .95f);
                    String shortLabel = Draw.clip(label, buttonWidth - 4);
                    Draw.text(g, shortLabel, bx + (buttonWidth - Draw.width(shortLabel))/2,
                            by + (bh - 8)/2, capturingKey == binding ? Draw.BG : Draw.TEXT, 1f);
                    // The dot toggles; the independent key button never toggles the module.
                    sidebarRegion(dotX, cy, rx + rw - dotX, rh,
                            (cx, yy, btn) -> { if (btn == 0 || btn == 1) m.toggle(); });
                    sidebarRegion(bx, cy, buttonWidth, rh, (cx, yy, btn) -> {
                        if (btn == 0) {
                            select(m);
                            beginCapture(binding);
                        } else if (btn == 1) {
                            select(m);
                            keyHint = Keybinds.assign(binding, InputConstants.UNKNOWN);
                            if (keyHint == null) keyHint = "Keybind cleared";
                            capturingKey = null;
                        }
                    });
                }

                // Label click selects, label right-click toggles.
                sidebarRegion(rx, cy, m.toggleable ? bx-rx : rw, rh, (cx, cyy, btn) -> {
                    if (m.toggleable && btn == 1) m.toggle();
                    else select(m);
                });
                cy += rh + 1;
            }
            cy += 5;
        }
        g.disableScissor();
        if(sidebarMaxScroll>0 && h>0){
            int thumb=Math.max(8,h*h/contentHeight);
            Draw.round(g,x+w-5,y+(h-thumb)*sidebarScroll/sidebarMaxScroll,2,thumb,1,accent(),.8f);
        }
    }

    private void select(Module target) {
        if (selected != target) {
            selected = target;
            scroll = 0;
            scrollTarget = 0;
            openColor = null;
            openMode = null;
            if (target instanceof SkinChanger skin) skin.ensureLibrary();
        }
        capturingKey = null;
        keyHint = "";
    }

    private void beginCapture(KeyMapping binding) {
        capturingKey = binding;
        keyHint = "";
        scroll = scrollTarget = 0;
    }

    private int drawBinding(GuiGraphics g, int x, int y, int w, KeyMapping binding, boolean menuKey) {
        String title = menuKey ? "Menu Hotkey" : "Module Hotkey";
        String key = capturingKey == binding ? "Press a key" : Keybinds.label(binding);
        int bw = Math.min(w/2, Math.max(54, Draw.width(key) + 14));
        int bx = x + w - bw - 6;
        Draw.text(g, Draw.clip(title, w-bw-22), x+8, y+8, Draw.TEXT, 1);
        Draw.round(g, bx, y+3, bw, 18, 4,
                capturingKey == binding ? accent() : Draw.OFF, .95f);
        String txt = Draw.clip(key, bw-8);
        Draw.text(g, txt, bx+(bw-Draw.width(txt))/2, y+8,
                capturingKey == binding ? Draw.BG : Draw.TEXT, 1);
        region(x,y,w,24,true,(a,b,btn) -> {
            if (btn == 0) beginCapture(binding);
            else if (btn == 1) {
                String error = Keybinds.assign(binding, menuKey ? binding.getDefaultKey() : InputConstants.UNKNOWN);
                capturingKey = null;
                keyHint = error == null ? (menuKey ? "Default restored" : "Keybind cleared") : error;
            }
        },null);
        String hint = !keyHint.isEmpty() ? keyHint : capturingKey == binding
                ? (menuKey ? "Esc cancels; choose a keyboard key" : "Esc cancels; Backspace clears")
                : (menuKey ? "Right-click to reset" : "Right-click to clear");
        Draw.text(g, Draw.clip(hint,w-16), x+8,y+27,Draw.SUB,1);
        return 42;
    }

    private void drawPane(GuiGraphics g, int px, int py, int pw, int bottom) {
        Module m = selected;

        // module header
        Draw.bold(g, Draw.clip(m instanceof InterfaceModule ? "Settings" : m.name,pw-(m.toggleable?41:4)), px, py, Draw.TEXT, 1f);
        Draw.text(g, Draw.clip(m.description, pw - 50), px, py + 13, Draw.SUB, 1f);
        if (m.toggleable) {
            drawSwitch(g, m, 9, px + pw - 30, py + 3, m.isEnabled());
            region(px + pw - 34, py - 2, 34, 22, false, (cx, cy, b) -> m.toggle(), null);
        }
        Draw.rect(g, px, py + 29, pw, 1, Draw.OFF, 0.6f);

        // scrolling settings
        viewTop = py + 34;
        viewBottom = bottom;
        int viewH = viewBottom - viewTop;
        int rowW = pw - 8;

        scroll += (scrollTarget - scroll) * Math.min(1f, dt * 16f);

        g.enableScissor(px - 2, viewTop, px + pw + 2, viewBottom);
        int startY = viewTop - Math.round(scroll);
        int cy = startY;
        String lastGroup = null;
        if (m instanceof InterfaceModule) cy += drawBinding(g,px,cy,rowW,Keybinds.menu(),true);
        else if (m.toggleable) cy += drawBinding(g,px,cy,rowW,Keybinds.forModule(m),false);
        if (m instanceof SkinChanger skin) cy += drawSkinLibrary(g,skin,px,cy,rowW);
        for (Setting s : m.settings) {
            if (!s.isVisible()) {
                continue;
            }
            if (!s.group.equals(lastGroup)) {
                lastGroup = s.group;
                if (!s.group.isEmpty()) {
                    Draw.text(g, s.group.toUpperCase(), px + 2, cy + 9, accent(), 0.95f);
                    cy += 24;
                }
            }
            cy += drawSetting(g, s, px, cy, rowW);
        }
        g.disableScissor();

        int contentH = cy - startY + 6;
        maxScroll = Math.max(0, contentH - viewH);
        scrollTarget = Math.max(0, Math.min(maxScroll, scrollTarget));
        scroll = Math.max(0, Math.min(maxScroll, scroll));

        if (maxScroll > 0) {
            int trackX = px + pw - 3;
            float frac = viewH / (float) contentH;
            int barH = Math.max(18, (int) (viewH * frac));
            int barY = viewTop + (int) ((viewH - barH) * (scroll / maxScroll));
            Draw.round(g, trackX, viewTop, 3, viewH, 1, Draw.OFF, 0.3f);
            Draw.round(g, trackX, barY, 3, barH, 1, accent(), 0.8f);
        }
    }

    private void drawSwitch(GuiGraphics g, Object owner, int id, int x, int y, boolean on) {
        float a = anim(owner, id, on ? 1f : 0f);
        Draw.round(g, x, y, 26, 12, 6, Draw.lerp(Draw.OFF, 0xF4F8FF, a), 1f);
        int kx = x + 2 + Math.round(a * 14);
        Draw.round(g, kx, y + 2, 8, 8, 4, Draw.lerp(0xA5B6D0, 0x162034, a), 1f);
    }

    // ------------------------------------------------------------------ setting rows

    private int drawSetting(GuiGraphics g, Setting s, int x, int y, int w) {
        if (s instanceof BoolSetting b) {
            return drawBool(g, b, x, y, w);
        }
        if (s instanceof NumberSetting n) {
            return drawNumber(g, n, x, y, w);
        }
        if (s instanceof ModeSetting m) {
            return drawMode(g, m, x, y, w);
        }
        if (s instanceof ColorSetting c) {
            return drawColor(g, c, x, y, w);
        }
        return 0;
    }

    private void rowBackground(GuiGraphics g, Object owner, int x, int y, int w, int h, boolean hov) {
        float a = anim(owner, 100, hov ? 1f : 0f);
        Draw.round(g, x, y + 1, w, h - 2, 4, Draw.ROW_HOVER, a * 0.62f);
    }

    private int drawBool(GuiGraphics g, BoolSetting s, int x, int y, int w) {
        int h = 26;
        rowBackground(g, s, x, y, w, h, hoverInView(x, y, w, h));
        Draw.text(g, Draw.clip(s.name,w-55), x + 10, y + 9, Draw.TEXT, 1f);
        drawSwitch(g, s, 101, x + w - 36, y + 7, s.get());
        region(x, y, w, h, true, (cx, cy, b) -> s.toggle(), null);
        return h + 2;
    }

    private int drawNumber(GuiGraphics g, NumberSetting s, int x, int y, int w) {
        int h = 38;
        rowBackground(g, s, x, y, w, h, hoverInView(x, y, w, h));
        String val = s.display();
        Draw.text(g, Draw.clip(s.name,w-26-Draw.width(val)), x + 10, y + 7, Draw.TEXT, 1f);
        Draw.text(g, val, x + w - 10 - Draw.width(val), y + 7, Draw.SUB, 1f);

        int tx = x + 10;
        int tw = w - 20;
        int ty = y + 25;
        float frac = anim(s, 102, (float) s.fraction());
        Draw.round(g, tx, ty, tw, 4, 2, Draw.OFF, 0.9f);
        int fillW = Math.round(tw * frac);
        Draw.round(g, tx, ty, fillW, 4, 2, 0xDCE8FC, 1f);
        Draw.round(g, tx + Math.round(tw * frac) - 4, ty - 2, 8, 8, 4, 0xFFFFFF, 1f);

        region(x, y, w, h, true, (cx, cy, b) -> {
        }, (cx, cy) -> s.set(s.min + clamp01((cx - tx) / (double) tw) * (s.max - s.min)));
        return h + 2;
    }

    private int drawMode(GuiGraphics g, ModeSetting s, int x, int y, int w) {
        int h=26;
        boolean expanded=openMode==s;
        rowBackground(g,s,x,y,w,h,hoverInView(x,y,w,h));
        int bw=Math.min(w/2,Math.max(64, Draw.width(s.getMode())+20));
        int bx=x+w-bw-6;
        Draw.text(g,Draw.clip(s.name,w-bw-22),x+10,y+9,Draw.TEXT,1);
        Draw.round(g,bx,y+5,bw,16,6,Draw.OFF,.9f);
        Draw.text(g,Draw.clip(s.getMode(),bw-16),bx+5,y+9,Draw.TEXT,1);
        Draw.text(g,expanded?"-":"+",bx+bw-10,y+9,Draw.SUB,1);
        region(x,y,w,h,true,(a,b,btn)-> {openMode=expanded?null:s;openColor=null;},null);
        if(expanded){
            for(int i=0;i<s.modes.length;i++){
                int yy=y+h+i*18;
                Draw.round(g,bx,yy,bw,17,3,i==s.getIndex()?0x425675:Draw.ROW_HOVER,1);
                Draw.text(g,Draw.clip(s.modes[i],bw-10),bx+5,yy+4,Draw.TEXT,1);
                final int index=i;
                region(bx,yy,bw,18,true,(a,b,btn)->{s.setIndex(index);openMode=null;},null);
            }
            h+=s.modes.length*18;
        }
        return h+2;
    }

    private int drawSkinLibrary(GuiGraphics g,SkinChanger skin,int x,int y,int w){
        skin.ensureLibrary();
        Draw.text(g,"SKIN LIBRARY",x+4,y+6,accent(),1);
        Draw.text(g,skin.included()+"/"+skin.count()+" included",x+w-Draw.width(skin.included()+"/"+skin.count()+" included")-4,y+6,Draw.SUB,1);
        int py=y+20;
        Draw.round(g,x+5,py,w-10,54,5,Draw.ROW,.9f);
        var img=skin.preview();
        if(img!=null){
            // Render 8x8 face preview, then the overlay pixels. No extra GPU texture needed.
            for(int j=0;j<8;j++)for(int i=0;i<8;i++){
                g.fill(x+10+i*5,py+7+j*5,x+15+i*5,py+12+j*5,img.getRGB(i+8,j+8)|0xff000000);
                int overlay=img.getRGB(i+40,j+8);
                if((overlay>>>24)>0)g.fill(x+10+i*5,py+7+j*5,x+15+i*5,py+12+j*5,overlay);
            }
        }else Draw.round(g,x+10,py+7,40,40,4,Draw.OFF,1);
        Draw.text(g,Draw.clip(skin.selectedName(),w-70),x+60,py+9,Draw.TEXT,1);
        Draw.text(g,Draw.clip("Active: "+skin.currentName(),w-70),x+60,py+22,Draw.SUB,1);
        int bx=x+60, avail=w-68, step=avail/3;
        if(step>12){
            smallButton(g,bx,py+35,step-2,15,"<",()->skin.browse(-1));
            smallButton(g,bx+step,py+35,step-2,15,skin.selectedIncluded()?"Included":"Excluded",skin::toggleSelected);
            smallButton(g,bx+step*2,py+35,step-2,15,">",()->skin.browse(1));
        }
        Draw.text(g,Draw.clip(skin.status(),w-10),x+5,py+60,Draw.SUB,1);
        int bw=(w-16)/2;
        smallButton(g,x+5,py+74,bw,18,"Open Skin Folder",skin::openFolder);
        smallButton(g,x+11+bw,py+74,bw,18,"Refresh",skin::reload);
        Draw.text(g,Draw.clip("Drag 64x64 PNGs onto this menu.",w-10),x+5,py+98,Draw.SUB,1);
        return 132;
    }

    private void smallButton(GuiGraphics g,int x,int y,int w,int h,String label,Runnable action){
        Draw.round(g,x,y,w,h,4,hoverInView(x,y,w,h)?0x425675:Draw.OFF,1);
        String txt=Draw.clip(label,w-6);
        Draw.text(g,txt,x+(w-Draw.width(txt))/2,y+(h-8)/2,Draw.TEXT,1);
        region(x,y,w,h,true,(a,b,btn)->{if(btn==0)action.run();},null);
    }

    @Override public void onFilesDrop(List<Path> paths){
        if(selected instanceof SkinChanger skin){skin.importFiles(paths);return;}
        super.onFilesDrop(paths);
    }

    private int drawColor(GuiGraphics g, ColorSetting s, int x, int y, int w) {
        int baseH = 26;
        boolean isOpen = openColor == s;
        float exp = anim(s, 104, isOpen ? 1f : 0f);
        int extra = Math.round(exp * 76);
        int h = baseH + extra;

        rowBackground(g, s, x, y, w, h, hoverInView(x, y, w, baseH));
        Draw.text(g, Draw.clip(s.name,w-55), x + 10, y + 9, Draw.TEXT, 1f);

        int rgb = s.getRGB();
        Draw.round(g, x + w - 44, y + 6, 34, 14, 4, 0xFFFFFF, 0.25f);
        Draw.round(g, x + w - 43, y + 7, 32, 12, 3, rgb, 1f);
        region(x, y, w, baseH, true, (cx, cy, b) -> {openColor = (openColor == s ? null : s);openMode=null;}, null);

        if (exp > 0.97f) {
            int sx = x + 10;
            int sy = y + baseH + 2;
            int sw = Math.max(38,Math.min(130,w-105));
            int sh = 60;

            // saturation (x) / value (y) square at the current hue
            for (int i = 0; i < sw; i += 2) {
                float sat = i / (float) (sw - 1);
                int top = net.minecraft.util.Mth.hsvToRgb(s.h, sat, 1f) & 0xFFFFFF;
                g.fillGradient(sx + i, sy, sx + Math.min(sw, i + 2), sy + sh,
                        Draw.col(top, 1f), Draw.col(0x000000, 1f));
            }
            int cxm = sx + Math.round(s.s * (sw - 1));
            int cym = sy + Math.round((1f - s.v) * (sh - 1));
            Draw.round(g, cxm - 3, cym - 3, 6, 6, 3, 0xFFFFFF, 1f);
            Draw.round(g, cxm - 2, cym - 2, 4, 4, 2, rgb, 1f);

            region(sx, sy, sw, sh, true, (cx, cy, b) -> {
            }, (cx, cy) -> {
                s.s = (float) clamp01((cx - sx) / (double) sw);
                s.v = (float) (1.0 - clamp01((cy - sy) / (double) sh));
            });

            // hue bar
            int hx = sx + sw + 10;
            int hw = 12;
            int seg = sh / 6;
            for (int i = 0; i < 6; i++) {
                int c1 = net.minecraft.util.Mth.hsvToRgb(i / 6f, 1f, 1f) & 0xFFFFFF;
                int c2 = net.minecraft.util.Mth.hsvToRgb((i + 1) / 6f % 1f, 1f, 1f) & 0xFFFFFF;
                g.fillGradient(hx, sy + i * seg, hx + hw, sy + (i + 1) * seg, Draw.col(c1, 1f), Draw.col(c2, 1f));
            }
            int hy = sy + Math.round(s.h * (seg * 6 - 1));
            Draw.rect(g, hx - 2, hy - 1, hw + 4, 3, 0xFFFFFF, 1f);

            region(hx - 2, sy, hw + 4, seg * 6, true, (cx, cy, b) -> {
            }, (cx, cy) -> s.h = (float) clamp01((cy - sy) / (double) (seg * 6 - 1)));

            // hex readout
            String hex = String.format("#%06X", rgb);
            Draw.text(g, hex, hx + hw + 12, sy + 2, Draw.TEXT, 1f);
            Draw.text(g, "drag to pick", hx + hw + 12, sy + 14, Draw.SUB, 0.8f);
        }
        return h + 2;
    }

    // ------------------------------------------------------------------ input

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double mx = event.x();
        double my = event.y();
        int button = event.button();

        for (int i = regions.size() - 1; i >= 0; i--) {
            Region r = regions.get(i);
            if (!r.hit(mx, my)) {
                continue;
            }
            if (r.scrolled && (my < viewTop || my >= viewBottom)) {
                continue;
            }
            r.click.run(mx, my, button);
            if (r.drag != null && button == 0) {
                activeDrag = r;
                r.drag.run(mx, my);
            }
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
        if (activeDrag != null) {
            activeDrag.drag.run(event.x(), event.y());
            return true;
        }
        return super.mouseDragged(event, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (activeDrag != null) {
            activeDrag = null;
            return true;
        }
        return super.mouseReleased(event);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double scrollX, double scrollY) {
        if (mx>=sidebarLeft && mx<sidebarRight && my>=sidebarTop && my<sidebarBottom)
            sidebarScroll = Math.max(0, Math.min(sidebarMaxScroll, sidebarScroll-(int)Math.round(scrollY*24)));
        else if (my>=viewTop && my<viewBottom)
            scrollTarget = (float) Math.max(0, Math.min(maxScroll, scrollTarget - scrollY * 28));
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (capturingKey != null) {
            if (event.key() == InputConstants.KEY_ESCAPE) {
                capturingKey = null;
                keyHint = "Canceled";
            } else {
                boolean clear = capturingKey != Keybinds.menu() && event.key() == InputConstants.KEY_BACKSPACE;
                InputConstants.Key key = clear ? InputConstants.UNKNOWN : InputConstants.getKey(event);
                String error = Keybinds.assign(capturingKey, key);
                if (error == null) {
                    capturingKey = null;
                    keyHint = clear ? "Keybind cleared" : "Keybind saved";
                } else keyHint = error;
            }
            return true;
        }
        if (Keybinds.isMenuKey(event)) {
            Keybinds.suppressNextMenuClick();
            onClose();
            return true;
        }
        return super.keyPressed(event);
    }
}

