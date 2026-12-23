package dev.plane;

import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;
import java.nio.file.*;

public class Config {
    public boolean targetHud = true, jumpCircles = true, trails = true, hitParticles = true,
            armorHud = true, keystrokes = true, info = true, crosshair = true,
            targetRing = true, chinaHat = true, halo = false, worldParticles = true, hitSound = true;
    public int theme = 0;

    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("planevisuals.json");
    private static Config instance;

    public static Config get() {
        if (instance == null) {
            try { instance = new GsonBuilder().create().fromJson(Files.readString(FILE), Config.class); }
            catch (Exception e) { instance = null; }
            if (instance == null) instance = new Config();
        }
        return instance;
    }

    public static void save() {
        try { Files.writeString(FILE, new GsonBuilder().setPrettyPrinting().create().toJson(get())); }
        catch (Exception e) { System.err.println("PlaneVisuals: " + e); }
    }

    private static final int[][] THEMES = {{0x8B5CF6, 0x22D3EE}, {0xF43F5E, 0xFBBF24}, {0x10B981, 0x3B82F6}};

    /** Плавно переливающийся цвет темы; offset сдвигает фазу. */
    public static int color(float offset, int alpha) {
        int[] t = THEMES[Math.floorMod(get().theme, THEMES.length)];
        float k = (float) (Math.sin(System.currentTimeMillis() / 600.0 + offset) * 0.5 + 0.5);
        int rgb = 0;
        for (int s = 16; s >= 0; s -= 8) {
            int a = t[0] >> s & 255, b = t[1] >> s & 255;
            rgb |= (int) (a + (b - a) * k) << s;
        }
        return alpha << 24 | rgb;
    }
}
