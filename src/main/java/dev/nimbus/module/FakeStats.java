package dev.nimbus.module;

import dev.nimbus.gui.Draw;
import dev.nimbus.setting.BoolSetting;
import dev.nimbus.setting.ColorSetting;
import dev.nimbus.setting.StringSetting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;

import java.util.ArrayList;
import java.util.List;

/** Shows fake/custom stats on the HUD (client-side only). */
public final class FakeStats extends Module {
    public static FakeStats INSTANCE;

    public final StringSetting money;
    public final StringSetting shards;
    public final StringSetting playtime;
    public final StringSetting deaths;
    public final StringSetting kills;
    public final StringSetting custom1Name;
    public final StringSetting custom1Value;
    public final StringSetting custom2Name;
    public final StringSetting custom2Value;
    public final BoolSetting showTitle;
    public final BoolSetting showMoney;
    public final BoolSetting showShards;
    public final BoolSetting showPlaytime;
    public final BoolSetting showDeaths;
    public final BoolSetting showKills;
    public final ColorSetting color;

    public FakeStats() {
        super("Fake Stats", "Displays custom/fake stats on your HUD (client-side).", Category.PLAYER);
        INSTANCE = this;

        group("Stats");
        showMoney = add(new BoolSetting("Show Money", true));
        money = add(new StringSetting("Money", "$1,000,000"));
        showShards = add(new BoolSetting("Show Shards", true));
        shards = add(new StringSetting("Shards", "5000"));
        showPlaytime = add(new BoolSetting("Show Playtime", true));
        playtime = add(new StringSetting("Playtime", "100h"));
        showDeaths = add(new BoolSetting("Show Deaths", true));
        deaths = add(new StringSetting("Deaths", "0"));
        showKills = add(new BoolSetting("Show Kills", true));
        kills = add(new StringSetting("Kills", "999"));

        group("Custom");
        custom1Name = add(new StringSetting("Custom 1 Name", "Rank"));
        custom1Value = add(new StringSetting("Custom 1 Value", "Elite"));
        custom2Name = add(new StringSetting("Custom 2 Name", ""));
        custom2Value = add(new StringSetting("Custom 2 Value", ""));

        group("Display");
        showTitle = add(new BoolSetting("Show Title", true));
        color = add(new ColorSetting("Title Color", 0xFFB74D));
    }

    public int render(GuiGraphics g, Minecraft mc, int bottom) {
        List<String> rows = new ArrayList<>();
        if (showMoney.get()) rows.add("Money: " + money.get());
        if (showShards.get()) rows.add("Shards: " + shards.get());
        if (showPlaytime.get()) rows.add("Playtime: " + playtime.get());
        if (showDeaths.get()) rows.add("Deaths: " + deaths.get());
        if (showKills.get()) rows.add("Kills: " + kills.get());
        if (custom1Name.get() != null && !custom1Name.get().isBlank() && custom1Value.get() != null && !custom1Value.get().isBlank()) {
            rows.add(custom1Name.get() + ": " + custom1Value.get());
        }
        if (custom2Name.get() != null && !custom2Name.get().isBlank() && custom2Value.get() != null && !custom2Value.get().isBlank()) {
            rows.add(custom2Name.get() + ": " + custom2Value.get());
        }
        if (rows.isEmpty()) return bottom;
        return HudPanel.draw(g, bottom, showTitle.get() ? "Stats" : " ", rows, color.getRGB());
    }
}
