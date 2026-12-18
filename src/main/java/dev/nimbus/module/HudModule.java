package dev.nimbus.module;

import java.util.Comparator;
import java.util.List;
import dev.nimbus.setting.*;
import dev.nimbus.gui.Draw;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.Minecraft;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

public final class HudModule extends Module {
    public static HudModule INSTANCE;
    public final BoolSetting logo, modules, rainbow, background, showSelf;
    public final ColorSetting logoColor, listColor;
    public final NumberSetting logoSize, listScale, opacity;
    public HudModule() {
        super("HUD", "Nimbus logo and active module list.", Category.SETTINGS);
        INSTANCE = this;
        group("Logo");
        logo = add(new BoolSetting("Show Nimbus", true));
        logoColor = add(new ColorSetting("Logo Color", 0xFFFFFF));
        rainbow = add(new BoolSetting("Rainbow Logo", false));
        logoSize = add(new NumberSetting("Logo Size", 2.5, 1, 4, .1, "x"));
        group("Module List");
        modules = add(new BoolSetting("Enabled Module List", true));
        listColor = add(new ColorSetting("Module Color", 0xFFFFFF));
        listScale = add(new NumberSetting("List Size", 1, .8, 2, .1, "x"));
        showSelf = add(new BoolSetting("Include HUD", true));
        background = add(new BoolSetting("List Background", true));
        opacity = add(new NumberSetting("Background Opacity", 55, 0, 100, 1, "%"));
    }

    private record Entry(String name,int width,int y) {}
    public void renderHud(GuiGraphics g) {
        var font=Minecraft.getInstance().font;
        int right=g.guiWidth()-9;
        int y=9;
        // Explicit GUI strata keep the overlay on top of vanilla elements and
        // prevent the translucent rectangles from ever covering the text.
        g.nextStratum();
        if(logo.get()){
            float scale=Math.min(logoSize.getF(),Math.max(1f,g.guiWidth()/110f));
            int rgb=rainbow.get()?Mth.hsvToRgb((System.currentTimeMillis()%6000L)/6000f,.7f,1f):logoColor.getRGB();
            Component word=Component.literal("Nimbus").withStyle(ChatFormatting.BOLD);
            g.pose().pushMatrix();
            try{
                g.pose().translate(right-font.width(word)*scale,y);
                g.pose().scale(scale);
                g.drawString(font,word,0,0,0xFF000000|(rgb&0xFFFFFF),true);
            }finally{g.pose().popMatrix();}
            y+=Math.round((font.lineHeight+4)*scale)+3;
        }
        if(!modules.get())return;
        // Read the current module state each frame, rather than rely on menu or cached toggle state.
        List<String> names=ModuleManager.all().stream()
            .filter(m->m.toggleable&&m.isEnabled()&&(m!=this||showSelf.get()))
            .map(Module::displayName)
            .sorted(Comparator.comparingInt((String name)->font.width(name)).reversed()).toList();
        if(names.isEmpty())names=List.of("No active modules");
        float scale=listScale.getF();
        int rowH=Math.max(12,(int)Math.ceil((font.lineHeight+5)*scale));
        List<Entry> entries=new java.util.ArrayList<>();
        int rgb=listColor.getRGB()&0xFFFFFF;
        g.nextStratum();
        for(String name:names){
            if(y+rowH>g.guiHeight()-4)break;
            int w=(int)Math.ceil((font.width(name)+12)*scale);
            if(background.get())Draw.round(g,right-w,y,w,rowH-1,3,0x11151D,opacity.getF()/100f);
            Draw.rect(g,right-2,y+1,2,rowH-3,rgb,1);
            entries.add(new Entry(name,w,y));
            y+=rowH;
        }
        // Render glyphs on their own layer behind no fills; explicit opaque alpha and shadow.
        g.nextStratum();
        for(Entry e:entries){
            g.pose().pushMatrix();
            try{
                g.pose().translate(right-(font.width(e.name)+7)*scale,e.y+3*scale);
                g.pose().scale(scale);
                g.drawString(font,e.name,0,0,0xFF000000|rgb,true);
            }finally{g.pose().popMatrix();}
        }
    }
}
