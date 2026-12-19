package dev.nimbus.gui;

import java.util.ArrayList;
import java.nio.file.Path;
import dev.nimbus.module.SkinChanger;
import dev.nimbus.module.ConfigManager;
import dev.nimbus.module.Waypoints;
import net.minecraft.client.input.CharacterEvent;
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
    private Category categoryFilter;
    private String search="";
    private boolean searchEditing;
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
        int radius = Math.max(8, ui.radius.getInt());
        float winAlpha = ui.opacity.getF() / 100f;
        int accent = ui.accentRgb();
        int accent2 = ui.accent2Rgb();

        if (ui.blur.get()) renderBlurredBackground(g);
        g.nextStratum();
        g.fill(0, 0, width, height, Draw.col(0x000000, 0.28f));

        int ww = Math.min(700, width - 24);
        int wh = Math.min(420, height - 24);
        int wx = (width - ww) / 2;
        int wy = (height - wh) / 2 + (int) ((1f - open) * 10);
        int sideW = Math.min(210, Math.max(170, ww / 3));
        int gap = 10;

        // Quest-style floating panel
        Draw.round(g, wx - 4, wy - 4, ww + 8, wh + 8, radius + 6, 0x000000, 0.18f);
        Draw.round(g, wx, wy, ww, wh, radius + 2, Draw.OUTLINE, 0.20f);
        Draw.round(g, wx + 1, wy + 1, ww - 2, wh - 2, radius + 1, Draw.BG, winAlpha);
        Draw.round(g, wx + 10, wy + 10, sideW - 10, wh - 20, radius, Draw.SIDEBAR, 0.98f * winAlpha);
        Draw.rect(g, wx + sideW + 6, wy + 18, 1, wh - 36, 0xFFFFFF, 0.06f);

        g.nextStratum();
        Draw.bold(g, "Nimbus", wx + 22, wy + 22, Draw.TEXT, 1f);
        Draw.text(g, "Settings", wx + 22, wy + 35, Draw.SUB, 0.95f);
        Draw.round(g, wx + 22, wy + 50, sideW - 34, 1, 0, 0xFFFFFF, 0.08f);

        int listY = drawNavigation(g, wx + 10, wy + 58, sideW - 10);
        drawSidebar(g, wx + 10, listY, sideW - 10, Math.max(0, wy + wh - 28 - listY), radius);
        Draw.text(g, "v1.5.0", wx + 22, wy + wh - 22, Draw.SUB, 0.80f);

        int px = wx + sideW + gap + 18;
        int pw = ww - sideW - gap - 34;
        drawPane(g, px, wy + 22, pw, wy + wh - 18);
        Draw.fade = 1;
    }

    private void sidebarRegion(int x,int y,int w,int h,Click click) {
        int top=Math.max(y,sidebarTop), bottom=Math.min(y+h,sidebarBottom);
        if(bottom>top)region(x,top,w,bottom-top,false,click,null);
    }

    private List<Module> visibleModules() {
        String q=search.strip().toLowerCase(java.util.Locale.ROOT);
        return ModuleManager.all().stream().filter(m->(categoryFilter==null||m.category==categoryFilter)
                &&(q.isEmpty()||(m.displayName()+" "+m.name+" "+m.description+" "+m.category.label).toLowerCase(java.util.Locale.ROOT).contains(q))).toList();
    }

    private void refreshFilter(){
        sidebarScroll=0;
        List<Module> visible=visibleModules();
        if(!visible.isEmpty()&&!visible.contains(selected))select(visible.getFirst());
    }

    private int drawNavigation(GuiGraphics g, int x, int y, int w) {
        int rx = x + 10, rw = w - 20;
        int sh = 22;
        Draw.round(g, rx, y, rw, sh, sh / 2, searchEditing ? Draw.ROW_HOVER : Draw.ROW, 1f);
        Draw.round(g, rx, y, rw, sh, sh / 2, Draw.OUTLINE, searchEditing ? 0.20f : 0.08f);
        String displayed = search.isEmpty() && !searchEditing ? "Search" : search + (searchEditing ? "|" : "");
        Draw.text(g, Draw.clip(displayed, rw - 34), rx + 10, y + 7, search.isEmpty() && !searchEditing ? Draw.SUB : Draw.TEXT, 1f);
        if (!search.isEmpty()) Draw.text(g, "x", rx + rw - 14, y + 7, Draw.SUB, 1f);
        region(rx, y, rw - 18, sh, false, (a, b, btn) -> { if (btn == 0) { searchEditing = true; capturingKey = null; } }, null);
        region(rx + rw - 18, y, 18, sh, false, (a, b, btn) -> { search = ""; searchEditing = false; refreshFilter(); }, null);

        int cy = y + 30;
        Category[] cats = Category.values();
        int gap = 6;
        int bw = (rw - gap) / 2;
        for (int i = 0; i <= cats.length; i++) {
            final Category c = i == 0 ? null : cats[i - 1];
            String label = c == null ? "All" : c.shortLabel;
            int bx = rx + (i % 2) * (bw + gap);
            int by = cy + (i / 2) * 24;
            boolean active = categoryFilter == c;
            boolean hov = hover(bx, by, bw, 20);
            int fill = active ? accent() : (hov ? Draw.ROW_HOVER : Draw.ROW);
            Draw.round(g, bx, by, bw, 20, 10, fill, active ? 0.95f : 0.92f);
            String clipped = Draw.clip(label, bw - 10);
            int textColor = active ? 0x181A1F : Draw.TEXT;
            Draw.text(g, clipped, bx + (bw - Draw.width(clipped)) / 2, by + 6, textColor, 1f);
            region(bx, by, bw, 20, false, (a, b, btn) -> { categoryFilter = c; searchEditing = false; refreshFilter(); }, null);
        }
        int rows = (cats.length + 2) / 2;
        return cy + rows * 24 + 8;
    }

    private void drawSidebar(GuiGraphics g, int x, int y, int w, int h, int radius) {
        sidebarTop = y;
        sidebarBottom = y + Math.max(0, h);
        sidebarLeft = x;
        sidebarRight = x + w;
        if (h <= 0) return;
        List<Module> visible = visibleModules();
        if (visible.isEmpty()) {
            Draw.text(g, "No matching modules", x + 16, y + 8, Draw.SUB, 1f);
            return;
        }
        int rowHeight = 28;
        int groups = (int) visible.stream().map(m -> m.category).distinct().count();
        int contentHeight = 6 + groups * 20 + visible.size() * (rowHeight + 4);
        sidebarMaxScroll = Math.max(0, contentHeight - h);
        sidebarScroll = Math.max(0, Math.min(sidebarMaxScroll, sidebarScroll));
        g.enableScissor(x + 6, sidebarTop, x + w - 6, sidebarBottom);
        int cy = y + 4 - sidebarScroll;
        for (Category category : Category.values()) {
            List<Module> modules = visible.stream().filter(m -> m.category == category).toList();
            if (modules.isEmpty()) continue;
            Draw.text(g, category.label.toUpperCase(), x + 16, cy, Draw.SUB, 0.82f);
            cy += 16;

            for (Module m : modules) {
                int rx = x + 10;
                int rw = w - 20;
                int rh = rowHeight;
                boolean sel = m == selected;
                boolean hov = hover(rx, cy, rw, rh) && mouseY >= sidebarTop && mouseY < sidebarBottom;
                float selA = anim(m, 1, sel ? 1f : 0f);
                float hovA = anim(m, 2, hov ? 1f : 0f);

                int fill = sel ? Draw.ROW_HOVER : (hov ? Draw.ROW : 0);
                float bgA = sel ? 0.98f : (hov ? 0.62f : 0f);
                if (bgA > 0.01f) Draw.round(g, rx, cy, rw, rh, 10, fill, bgA);
                if (selA > 0.01f) Draw.round(g, rx + 4, cy + 7, 3, rh - 14, 2, accent(), selA);

                String name = m.displayName();
                KeyMapping binding = Keybinds.forModule(m);
                int nameW = rw - (m.toggleable ? 26 : 12);
                Draw.text(g, Draw.clip(name, nameW), rx + 12, cy + (rh - 8) / 2, sel ? Draw.TEXT : 0xD6DAE1, 1f);

                if (m.toggleable) {
                    float on = anim(m, 3, m.isEnabled() ? 1f : 0f);
                    int dotX = rx + rw - 16;
                    int dotY = cy + (rh - 8) / 2;
                    Draw.round(g, dotX, dotY, 8, 8, 4, Draw.lerp(0x6A6F79, accent(), on), 1f);
                    // whole row selects; right side dot toggles.
                    sidebarRegion(dotX - 4, cy, 20, rh, (cx, yy, btn) -> { if (btn == 0 || btn == 1) m.toggle(); });
                }

                sidebarRegion(rx, cy, m.toggleable ? rw - 22 : rw, rh, (cx, cyy, btn) -> {
                    if (m.toggleable && btn == 1) m.toggle();
                    else select(m);
                });
                cy += rh + 4;
            }
            cy += 6;
        }
        g.disableScissor();
        if (sidebarMaxScroll > 0 && h > 0) {
            int thumb = Math.max(18, h * h / Math.max(1, contentHeight));
            int trackH = h - 8;
            int barY = y + 4 + (trackH - thumb) * sidebarScroll / Math.max(1, sidebarMaxScroll);
            Draw.round(g, x + w - 6, barY, 3, thumb, 2, accent(), 0.55f);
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
        searchEditing=false;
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
        Draw.bold(g, Draw.clip(m.displayName(),pw-(m.toggleable?41:4)), px, py, Draw.TEXT, 1f);
        boolean locked=m.localOnly&&!dev.nimbus.module.WorldScope.local(net.minecraft.client.Minecraft.getInstance());
        Draw.text(g, Draw.clip(locked?"Host-only (singleplayer/LAN)":m.description, pw - 50), px, py + 13, locked?0xF2B776:Draw.SUB, 1f);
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
        if (m instanceof Waypoints waypoints) cy += drawWaypointControls(g,waypoints,px,cy,rowW);
        if (m instanceof ConfigManager config) cy += drawConfigControls(g,config,px,cy,rowW);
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
        int track = Draw.lerp(0x5A5F69, accent(), a);
        Draw.round(g, x, y, 30, 16, 8, track, 1f);
        int kx = x + 2 + Math.round(a * 14);
        Draw.round(g, kx, y + 2, 12, 12, 6, 0xF4F5F7, 1f);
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
        Draw.round(g, x, y + 1, w, h - 2, 8, Draw.ROW, 0.55f + a * 0.25f);
    }

    private int drawBool(GuiGraphics g, BoolSetting s, int x, int y, int w) {
        int h = 30;
        rowBackground(g, s, x, y, w, h, hoverInView(x, y, w, h));
        Draw.text(g, Draw.clip(s.name, w - 62), x + 12, y + 11, Draw.TEXT, 1f);
        drawSwitch(g, s, 101, x + w - 42, y + 7, s.get());
        region(x, y, w, h, true, (cx, cy, b) -> s.toggle(), null);
        return h + 4;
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
        Draw.round(g, tx, ty, tw, 4, 2, 0x5A5F69, 0.9f);
        int fillW = Math.round(tw * frac);
        Draw.round(g, tx, ty, fillW, 4, 2, accent(), 1f);
        Draw.round(g, tx + Math.round(tw * frac) - 5, ty - 3, 10, 10, 5, 0xF4F5F7, 1f);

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

    private int drawWaypointControls(GuiGraphics g, Waypoints wpt,int x,int y,int w){
        int bw=(w-14)/2;
        smallButton(g,x+3,y+3,bw,18,"Mark current XYZ",wpt::mark);
        smallButton(g,x+7+bw,y+3,bw,18,"Remove nearest",wpt::removeNearest);
        Draw.text(g,Draw.clip(wpt.status(),w-8),x+4,y+26,Draw.SUB,1);
        return 40;
    }

    private int drawConfigControls(GuiGraphics g,ConfigManager cm,int x,int y,int w){
        int bw=(w-14)/2;
        smallButton(g,x+3,y+3,bw,18,"Save selected slot",cm::saveSelected);
        smallButton(g,x+7+bw,y+3,bw,18,"Load selected slot",cm::loadSelected);
        Draw.text(g,Draw.clip(cm.status,w-8),x+4,y+26,Draw.SUB,1);
        return 40;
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
        searchEditing=false;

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
    public boolean charTyped(CharacterEvent event){
        if(searchEditing){
            if(event.isAllowedChatCharacter()&&search.length()<64){
                search+=event.codepointAsString();
                refreshFilter();
            }
            return true;
        }
        return super.charTyped(event);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if(searchEditing){
            if(event.key()==InputConstants.KEY_ESCAPE||event.key()==InputConstants.KEY_RETURN){
                searchEditing=false;
            }else if(event.key()==InputConstants.KEY_BACKSPACE&&!search.isEmpty()){
                search=search.substring(0,search.offsetByCodePoints(search.length(),-1));
                refreshFilter();
            }
            return true;
        }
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

