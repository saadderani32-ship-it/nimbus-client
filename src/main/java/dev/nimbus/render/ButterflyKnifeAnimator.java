package dev.nimbus.render;

import net.minecraft.client.Minecraft;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public final class ButterflyKnifeAnimator {
    public enum Phase { IDLE, EQUIP, INSPECT, SWING, RETURN }

    private static Phase phase = Phase.IDLE;
    private static float phaseTime = 0f;
    private static float phaseDuration = 1f;
    private static float lastMainHandAttackStrength = 1f;
    private static int lastSelectedSlot = -1;
    private static ItemStack lastMainStack = ItemStack.EMPTY;
    private static boolean inspectQueued = false;

    // output angles in degrees
    public static float handleA;
    public static float handleB;
    public static float blade;
    public static float knifeRotY;
    public static float knifeRotZ;
    public static float knifePosX;
    public static float knifePosY;
    public static float knifePosZ;

    private ButterflyKnifeAnimator() {}

    public static boolean isButterflySword(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return false;
        return stack.is(Items.WOODEN_SWORD) || stack.is(Items.STONE_SWORD) || stack.is(Items.IRON_SWORD)
                || stack.is(Items.GOLDEN_SWORD) || stack.is(Items.DIAMOND_SWORD) || stack.is(Items.NETHERITE_SWORD);
    }

    public static void triggerInspect() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        ItemStack main = mc.player.getMainHandItem();
        if (!isButterflySword(main)) return;
        // Don't interrupt attack mid-swing harshly; queue or restart inspect smoothly
        inspectQueued = true;
    }

    public static void clientTick() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) {
            reset();
            return;
        }
        ItemStack main = mc.player.getMainHandItem();
        int slot = mc.player.getInventory().getSelectedSlot();
        boolean holding = isButterflySword(main);

        if (!holding) {
            phase = Phase.IDLE;
            phaseTime = 0f;
            lastMainStack = main;
            lastSelectedSlot = slot;
            inspectQueued = false;
            applyPose(0f);
            return;
        }

        // Equip when switching to a sword or swapping sword item
        if (slot != lastSelectedSlot || !ItemStack.isSameItemSameComponents(main, lastMainStack) && isButterflySword(main) && !isButterflySword(lastMainStack)) {
            start(Phase.EQUIP, 0.55f);
            inspectQueued = false;
        }

        // Attack/swing detection
        float atk = mc.player.getAttackStrengthScale(0.0f);
        // Detect swing animation via swingTime
        boolean swinging = mc.player.swinging;
        if (swinging && phase != Phase.SWING && phase != Phase.EQUIP) {
            start(Phase.SWING, 0.28f);
        }

        lastMainStack = main.copy();
        lastSelectedSlot = slot;
        lastMainHandAttackStrength = atk;

        if (inspectQueued && (phase == Phase.IDLE || phase == Phase.RETURN)) {
            inspectQueued = false;
            start(Phase.INSPECT, 1.45f);
        } else if (inspectQueued && phase == Phase.SWING && progress() > 0.85f) {
            inspectQueued = false;
            start(Phase.INSPECT, 1.45f);
        }

        float dt = 1f / 20f;
        phaseTime += dt;
        if (phaseTime >= phaseDuration) {
            if (phase == Phase.EQUIP || phase == Phase.INSPECT || phase == Phase.SWING) {
                start(Phase.RETURN, 0.18f);
            } else if (phase == Phase.RETURN) {
                phase = Phase.IDLE;
                phaseTime = 0f;
            } else {
                phaseTime = phaseDuration;
            }
        }

        applyPose(progress());
    }

    private static void start(Phase p, float duration) {
        phase = p;
        phaseTime = 0f;
        phaseDuration = Math.max(0.05f, duration);
    }

    private static float progress() {
        if (phaseDuration <= 0f) return 1f;
        return Math.min(1f, Math.max(0f, phaseTime / phaseDuration));
    }

    private static void reset() {
        phase = Phase.IDLE;
        phaseTime = 0f;
        inspectQueued = false;
        handleA = handleB = blade = 0f;
        knifeRotY = knifeRotZ = knifePosX = knifePosY = knifePosZ = 0f;
    }

    private static float smooth(float t) {
        t = clamp01(t);
        return t * t * (3f - 2f * t);
    }

    private static float clamp01(float t) { return Math.max(0f, Math.min(1f, t)); }

    private static float lerp(float a, float b, float t) { return a + (b - a) * t; }

    private static void applyPose(float t) {
        // Defaults: open butterfly knife
        float ha = 0f;   // handle A rotation around pivot
        float hb = 0f;   // handle B rotation around pivot (opposite side)
        float bl = 0f;   // blade relative rotation for flourish
        float ry = 0f; float rz = 0f; float px = 0f; float py = 0f; float pz = 0f;

        switch (phase) {
            case EQUIP -> {
                // CS2-like flip open: starts folded, handles flip around blade
                // 0..0.35: folded in hand, 0.35..0.75: flip/spin, 0.75..1: snap open
                if (t < 0.35f) {
                    float k = smooth(t / 0.35f);
                    ha = lerp(-165f, -90f, k);
                    hb = lerp(165f, 90f, k);
                    bl = lerp(-20f, -10f, k);
                    rz = lerp(-35f, -10f, k);
                    ry = lerp(30f, 10f, k);
                    py = lerp(-0.25f, -0.05f, k);
                } else if (t < 0.75f) {
                    float k = t / 0.75f; // 0.466..1
                    float p = smooth((t - 0.35f) / 0.40f);
                    ha = lerp(-90f, 20f, p);
                    hb = lerp(90f, -20f, p);
                    bl = lerp(-10f, 18f, (float)Math.sin(p * Math.PI));
                    rz = lerp(-10f, 20f, (float)Math.sin(p * Math.PI));
                    ry = lerp(10f, -25f, p);
                    px = lerp(0f, 0.08f, (float)Math.sin(p * Math.PI));
                    py = lerp(-0.05f, 0.06f, (float)Math.sin(p * Math.PI));
                } else {
                    float p = smooth((t - 0.75f) / 0.25f);
                    ha = lerp(20f, 0f, p);
                    hb = lerp(-20f, 0f, p);
                    bl = lerp(0f, 0f, p);
                    rz = lerp(10f, 0f, p);
                    ry = lerp(-25f, 0f, p);
                    px = lerp(0.02f, 0f, p);
                    py = lerp(0.02f, 0f, p);
                }
            }
            case INSPECT -> {
                // Multi-part balisong inspect: open -> fan/spin handles -> close-ish flourish -> open
                float p = t;
                if (p < 0.18f) {
                    float k = smooth(p / 0.18f);
                    ry = lerp(0f, -35f, k); rz = lerp(0f, 25f, k); py = lerp(0f, 0.08f, k);
                    ha = lerp(0f, -35f, k); hb = lerp(0f, 25f, k);
                } else if (p < 0.42f) {
                    float k = (p - 0.18f) / 0.24f;
                    float s = smooth(k);
                    ry = lerp(-35f, 55f, s); rz = lerp(25f, -20f, (float)Math.sin(s*Math.PI));
                    ha = lerp(-35f, -140f, s);
                    hb = lerp(25f, 35f, (float)Math.sin(s*Math.PI));
                    bl = lerp(0f, 10f, (float)Math.sin(s*Math.PI));
                    px = lerp(0f, 0.05f, (float)Math.sin(s*Math.PI));
                    py = lerp(0.08f, 0.02f, s);
                } else if (p < 0.68f) {
                    float k = smooth((p - 0.42f) / 0.26f);
                    // flip other handle
                    ha = lerp(-140f, -20f, k);
                    hb = lerp(35f, 150f, k);
                    ry = lerp(55f, -20f, k);
                    rz = lerp(-10f, 30f, (float)Math.sin(k*Math.PI));
                    bl = lerp(10f, -8f, k);
                    py = lerp(0.02f, 0.07f, (float)Math.sin(k*Math.PI));
                } else if (p < 0.86f) {
                    float k = smooth((p - 0.68f) / 0.18f);
                    ha = lerp(-20f, -110f, k);
                    hb = lerp(150f, 110f, k);
                    ry = lerp(-20f, 20f, k);
                    rz = lerp(10f, -10f, k);
                    bl = lerp(-8f, 0f, k);
                    py = lerp(0.05f, 0.0f, k);
                } else {
                    float k = smooth((p - 0.86f) / 0.14f);
                    ha = lerp(-110f, 0f, k);
                    hb = lerp(110f, 0f, k);
                    ry = lerp(20f, 0f, k);
                    rz = lerp(-10f, 0f, k);
                }
            }
            case SWING -> {
                // Fast butterfly-knife style slash: slight bite open then snap closed through swing
                float k = t;
                if (k < 0.25f) {
                    float p = smooth(k / 0.25f);
                    ha = lerp(0f, -28f, p);
                    hb = lerp(0f, 28f, p);
                    ry = lerp(0f, -35f, p);
                    rz = lerp(0f, 30f, p);
                    px = lerp(0f, -0.08f, p);
                    py = lerp(0f, 0.04f, p);
                    bl = lerp(0f, -6f, p);
                } else if (k < 0.65f) {
                    float p = smooth((k - 0.25f) / 0.40f);
                    ha = lerp(-28f, 12f, p);
                    hb = lerp(28f, -12f, p);
                    ry = lerp(-35f, 65f, p);
                    rz = lerp(30f, -45f, p);
                    px = lerp(-0.08f, 0.16f, p);
                    py = lerp(0.04f, -0.06f, p);
                    pz = lerp(0f, -0.05f, (float)Math.sin(p*Math.PI));
                    bl = lerp(-6f, 8f, p);
                } else {
                    float p = smooth((k - 0.65f) / 0.35f);
                    ha = lerp(12f, 0f, p);
                    hb = lerp(-12f, 0f, p);
                    ry = lerp(65f, 0f, p);
                    rz = lerp(-45f, 0f, p);
                    px = lerp(0.16f, 0f, p);
                    py = lerp(-0.06f, 0f, p);
                    pz = lerp(-0.02f, 0f, p);
                    bl = lerp(8f, 0f, p);
                }
            }
            case RETURN -> {
                float k = smooth(t);
                ha = lerp(handleA, 0f, k);
                hb = lerp(handleB, 0f, k);
                bl = lerp(blade, 0f, k);
                ry = lerp(knifeRotY, 0f, k);
                rz = lerp(knifeRotZ, 0f, k);
                px = lerp(knifePosX, 0f, k);
                py = lerp(knifePosY, 0f, k);
                pz = lerp(knifePosZ, 0f, k);
                handleA = ha; handleB = hb; blade = bl; knifeRotY = ry; knifeRotZ = rz; knifePosX = px; knifePosY = py; knifePosZ = pz;
                return;
            }
            case IDLE -> {
                // subtle breathing/ready motion
                float bob = (float)Math.sin((System.currentTimeMillis() % 4000L) / 4000.0 * Math.PI * 2.0);
                rz = bob * 1.5f;
                py = bob * 0.004f;
            }
        }

        handleA = ha;
        handleB = hb;
        blade = bl;
        knifeRotY = ry;
        knifeRotZ = rz;
        knifePosX = px;
        knifePosY = py;
        knifePosZ = pz;
    }

    public static Phase phase() { return phase; }
}
