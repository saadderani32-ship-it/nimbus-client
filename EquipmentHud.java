package dev.nimbus.module;
import java.util.ArrayList;
import java.util.List;
import dev.nimbus.setting.ColorSetting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
public final class EquipmentHud extends Module {
    private final boolean armor;
    private final ColorSetting color;
    public EquipmentHud(boolean armor){
        super(armor?"Armor HUD":"Equipment Display",armor?"Display your armor and remaining durability.":"Display your held and off-hand equipment.",Category.PLAYER);
        this.armor=armor;color=add(new ColorSetting("Color",0xC1CCFF));
    }
    private static String row(String slot,ItemStack item){
        if(item.isEmpty())return slot+": Empty";
        String durability=item.isDamageableItem()?"  "+Math.round(100f*(item.getMaxDamage()-item.getDamageValue())/Math.max(1,item.getMaxDamage()))+"%":" x"+item.getCount();
        return slot+": "+item.getHoverName().getString()+durability;
    }
    public int render(GuiGraphics g,Minecraft mc,int bottom){
        List<String> rows=new ArrayList<>();
        if(armor){
            rows.add(row("Head",mc.player.getItemBySlot(EquipmentSlot.HEAD)));
            rows.add(row("Chest",mc.player.getItemBySlot(EquipmentSlot.CHEST)));
            rows.add(row("Legs",mc.player.getItemBySlot(EquipmentSlot.LEGS)));
            rows.add(row("Feet",mc.player.getItemBySlot(EquipmentSlot.FEET)));
        }else{
            rows.add(row("Main",mc.player.getMainHandItem()));
            rows.add(row("Off",mc.player.getOffhandItem()));
        }
        return HudPanel.draw(g,bottom,armor?"ARMOR":"EQUIPMENT",rows,color.getRGB());
    }
}
