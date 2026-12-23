package dev.plane;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.PlayerSkinDrawer;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.ItemStack;

public class Hud {
    private static LivingEntity target;
    private static long hitAt;
    private static float shownHp;

    static void setTarget(LivingEntity e) {
        if (e != target) shownHp = e.getHealth();
        target = e;
        hitAt = System.currentTimeMillis();
    }

    static LivingEntity activeTarget() {
        return target != null && target.isAlive() && System.currentTimeMillis() - hitAt < 4000 ? target : null;
    }

    static void render(DrawContext ctx, RenderTickCounter tick) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null || mc.options.hudHidden) return;
        Config c = Config.get();
        int w = ctx.getScaledWindowWidth(), h = ctx.getScaledWindowHeight();

        if (c.targetHud && target != null && target.isAlive() && System.currentTimeMillis() - hitAt < 4000) {
            int x = w / 2 + 20, y = h / 2 + 20;
            panel(ctx, x, y, 140, 40);
            if (target instanceof AbstractClientPlayerEntity p)
                PlayerSkinDrawer.draw(ctx, p.getSkinTextures(), x + 5, y + 5, 30);
            ctx.drawTextWithShadow(mc.textRenderer, mc.textRenderer.trimToWidth(target.getName().getString(), 94), x + 40, y + 6, -1);
            // Полоска здоровья плавно догоняет реальное значение (независимо от FPS)
            shownHp += (target.getHealth() - shownHp) * Math.min(1f, tick.getLastFrameDuration() * 0.35f);
            float part = Math.max(0, Math.min(1, shownHp / target.getMaxHealth()));
            ctx.drawTextWithShadow(mc.textRenderer, String.format("%.1f HP", target.getHealth()), x + 40, y + 18, 0xFFCCCCCC);
            ctx.fill(x + 40, y + 31, x + 134, y + 35, 0x60000000);
            ctx.fill(x + 40, y + 31, x + 40 + (int) (94 * part), y + 35, Config.color(0, 255));
        }

        if (c.crosshair && mc.options.getPerspective().isFirstPerson()) {
            int x = w / 2, y = h / 2, col = Config.color(0, 255);
            int gap = 2 + (int) ((1 - mc.player.getAttackCooldownProgress(0)) * 5); // раскрывается при перезарядке удара
            ctx.fill(x - gap - 4, y, x - gap, y + 1, col);
            ctx.fill(x + gap + 1, y, x + gap + 5, y + 1, col);
            ctx.fill(x, y - gap - 4, x + 1, y - gap, col);
            ctx.fill(x, y + gap + 1, x + 1, y + gap + 5, col);
        }

        if (c.armorHud) {
            EquipmentSlot[] slots = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
            for (int i = 0; i < 4; i++) {
                ItemStack s = mc.player.getEquippedStack(slots[i]);
                if (s.isEmpty()) continue;
                ctx.drawItem(s, w / 2 + 98 + i * 18, h - 20);
                ctx.drawStackOverlay(mc.textRenderer, s, w / 2 + 98 + i * 18, h - 20);
            }
        }

        if (c.keystrokes) {
            var o = mc.options;
            key(ctx, o.forwardKey, "W", 28, h - 100, 20);
            key(ctx, o.leftKey, "A", 6, h - 78, 20);
            key(ctx, o.backKey, "S", 28, h - 78, 20);
            key(ctx, o.rightKey, "D", 50, h - 78, 20);
            key(ctx, o.attackKey, "ЛКМ", 6, h - 56, 31);
            key(ctx, o.useKey, "ПКМ", 39, h - 56, 31);
        }

        if (c.info) {
            var entry = mc.getNetworkHandler() == null ? null : mc.getNetworkHandler().getPlayerListEntry(mc.player.getUuid());
            String text = "Plane | " + mc.getCurrentFps() + " FPS | " + (entry == null ? 0 : entry.getLatency()) + " ms";
            panel(ctx, 6, 6, mc.textRenderer.getWidth(text) + 12, 18);
            ctx.drawTextWithShadow(mc.textRenderer, text, 12, 11, -1);
        }
    }

    private static void panel(DrawContext ctx, int x, int y, int w, int h) {
        ctx.fill(x, y, x + w, y + h, 0xA0101018);
        for (int i = 0; i < w; i++) ctx.fill(x + i, y, x + i + 1, y + 1, Config.color(i * 0.05f, 255));
    }

    private static void key(DrawContext ctx, KeyBinding k, String name, int x, int y, int w) {
        ctx.fill(x, y, x + w, y + 20, k.isPressed() ? Config.color(x * 0.02f, 200) : 0x90101018);
        ctx.drawCenteredTextWithShadow(MinecraftClient.getInstance().textRenderer, name, x + w / 2, y + 6, -1);
    }
}
