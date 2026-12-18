package dev.nimbus.setting;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

import net.minecraft.util.Mth;

/** A color stored as hue/saturation/value so the picker keeps its position on grays. */
public class ColorSetting extends Setting {
    public float h;
    public float s;
    public float v;

    public ColorSetting(String name, int rgb) {
        super(name);
        setRGB(rgb);
    }

    public int getRGB() {
        return Mth.hsvToRgb(h, s, v) & 0xFFFFFF;
    }

    public void setRGB(int rgb) {
        float r = ((rgb >> 16) & 255) / 255f;
        float g = ((rgb >> 8) & 255) / 255f;
        float b = (rgb & 255) / 255f;
        float max = Math.max(r, Math.max(g, b));
        float min = Math.min(r, Math.min(g, b));
        float d = max - min;
        v = max;
        s = max == 0 ? 0 : d / max;
        if (d == 0) {
            h = 0;
        } else if (max == r) {
            h = ((g - b) / d + (g < b ? 6 : 0)) / 6f;
        } else if (max == g) {
            h = ((b - r) / d + 2) / 6f;
        } else {
            h = ((r - g) / d + 4) / 6f;
        }
    }

    @Override
    public void save(JsonObject out) {
        JsonArray a = new JsonArray();
        a.add(h);
        a.add(s);
        a.add(v);
        out.add(name, a);
    }

    @Override
    public void load(JsonObject in) {
        if (in.has(name) && in.get(name).isJsonArray()) {
            try {
                JsonArray a = in.getAsJsonArray(name);
                float nh=a.get(0).getAsFloat(), ns=a.get(1).getAsFloat(), nv=a.get(2).getAsFloat();
                if(Float.isFinite(nh)&&Float.isFinite(ns)&&Float.isFinite(nv)){
                    h=Math.max(0,Math.min(.999999f,nh));s=Math.max(0,Math.min(1,ns));v=Math.max(0,Math.min(1,nv));
                }
            } catch (Exception ignored) {
            }
        }
    }
}

