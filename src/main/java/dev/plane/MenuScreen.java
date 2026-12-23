package dev.plane;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;

public class MenuScreen extends Screen {
    private static final String[][] ITEMS = {
            {"targetHud", "Target HUD"}, {"jumpCircles", "Jump Circles"}, {"trails", "Trails"},
            {"hitParticles", "Hit Particles"}, {"armorHud", "Armor HUD"}, {"keystrokes", "Keystrokes"},
            {"info", "FPS / Ping"}, {"crosshair", "Crosshair"},
            {"targetRing", "Target Ring"}, {"chinaHat", "China Hat"}, {"halo", "Nimbus"},
            {"worldParticles", "World Particles"}, {"hitSound", "Hit Sound"}};

    public MenuScreen() { super(Text.literal("PlaneVisuals")); }

    @Override
    protected void init() {
        for (int i = 0; i < ITEMS.length; i++) {
            String[] item = ITEMS[i];
            addDrawableChild(ButtonWidget.builder(label(item), b -> {
                try {
                    var f = Config.class.getField(item[0]);
                    f.setBoolean(Config.get(), !f.getBoolean(Config.get()));
                    b.setMessage(label(item));
                } catch (ReflectiveOperationException e) { throw new RuntimeException(e); }
            }).dimensions(width / 2 - 155 + (i % 2) * 160, height / 2 - 100 + (i / 2) * 24, 150, 20).build());
        }
        addDrawableChild(ButtonWidget.builder(Text.literal("Сменить тему"), b -> Config.get().theme++)
                .dimensions(width / 2 - 75, height / 2 + 72, 150, 20).build());
    }

    private Text label(String[] item) {
        try {
            boolean on = Config.class.getField(item[0]).getBoolean(Config.get());
            return Text.literal(item[1] + (on ? ": §aВКЛ" : ": §cВЫКЛ"));
        } catch (ReflectiveOperationException e) { throw new RuntimeException(e); }
    }

    @Override
    public void render(DrawContext ctx, int mx, int my, float delta) {
        super.render(ctx, mx, my, delta);
        ctx.drawCenteredTextWithShadow(textRenderer, title, width / 2, height / 2 - 115, Config.color(0, 255));
    }

    @Override public void close() { Config.save(); super.close(); }
    @Override public boolean shouldPause() { return false; }
}
