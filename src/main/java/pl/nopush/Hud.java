package pl.nopush;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.io.*;
import java.nio.file.*;
import java.util.*;

public class Hud {
    static final String[] NAMES = {"FPS", "Ping", "Koordy", "Kierunek", "Cooldowny", "Efekty", "Zbroja", "Moduły"};
    static final boolean[] on = new boolean[NAMES.length];
    static final int[] x = {4, 4, 4, 4, 4, 120, 120, 220};
    static final int[] y = {4, 18, 32, 46, 60, 4, 70, 4};

    static List<String> lines(int i, boolean preview) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        List<String> out = new ArrayList<>();
        if (p == null) return out;
        switch (i) {
            case 0 -> out.add("FPS: " + mc.getFps());
            case 1 -> {
                var info = mc.getConnection() == null ? null : mc.getConnection().getPlayerInfo(p.getUUID());
                out.add("Ping: " + (info == null ? 0 : info.getLatency()) + " ms");
            }
            case 2 -> out.add("XYZ: " + p.blockPosition().getX() + " " + p.blockPosition().getY() + " " + p.blockPosition().getZ());
            case 3 -> out.add("Kierunek: " + p.getDirection().getName());
            case 4 -> {
                int attack = (int) (p.getAttackStrengthScale(0) * 100);
                if (attack < 100) out.add("Atak: " + attack + "%");
                for (var item : new net.minecraft.world.item.Item[]{Items.ENDER_PEARL, Items.CHORUS_FRUIT,
                        Items.GOLDEN_APPLE, Items.ENCHANTED_GOLDEN_APPLE, Items.SHIELD, Items.WIND_CHARGE}) {
                    ItemStack stack = new ItemStack(item);
                    float left = p.getCooldowns().getCooldownPercent(stack, 0);
                    if (left > 0) out.add(stack.getHoverName().getString() + ": " + (int) (left * 100) + "%");
                }
            }
            case 5 -> {
                for (MobEffectInstance e : p.getActiveEffects()) {
                    int s = e.getDuration() / 20;
                    out.add(e.getEffect().value().getDisplayName().getString() + " " + (e.getAmplifier() + 1)
                            + (s < 0 ? "" : String.format(" %d:%02d", s / 60, s % 60)));
                }
            }
            case 6 -> {
                for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST,
                        EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
                    ItemStack s = p.getItemBySlot(slot);
                    if (s.isDamageableItem()) {
                        out.add(s.getHoverName().getString() + ": " + (s.getMaxDamage() - s.getDamageValue()));
                    }
                }
            }
            default -> {
                if (Mod.noPush) out.add("NoPush");
                if (Mod.fastPlace) out.add("Fast place");
                if (Mod.errorKiller) out.add("Error killer");
                if (Mod.autoLever) out.add("Auto lever");
            }
        }
        // w edytorze pusty element też musi być widoczny
        if (out.isEmpty() && preview) out.add(NAMES[i]);
        return out;
    }

    static int width(List<String> lines) {
        int w = 0;
        for (String s : lines) w = Math.max(w, Minecraft.getInstance().font.width(s));
        return w + 8;
    }

    static void draw(GuiGraphics g, boolean preview) {
        for (int i = 0; i < NAMES.length; i++) {
            if (!on[i]) continue;
            List<String> list = lines(i, preview);
            if (list.isEmpty()) continue;
            int px = Math.max(0, Math.min(x[i], g.guiWidth() - width(list)));
            int py = Math.max(0, Math.min(y[i], g.guiHeight() - list.size() * 10 - 4));
            g.fill(px, py, px + width(list), py + list.size() * 10 + 3, 0x90101018);
            g.fill(px, py, px + 2, py + list.size() * 10 + 3, Mod.accent());
            for (int n = 0; n < list.size(); n++) {
                g.drawString(Minecraft.getInstance().font, list.get(n), px + 5, py + 3 + n * 10, 0xFFFFFFFF);
            }
        }
    }

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("nemos-hud.properties");
    }

    static void load() {
        Properties c = new Properties();
        try (Reader r = Files.newBufferedReader(file())) {
            c.load(r);
            for (int i = 0; i < NAMES.length; i++) {
                String[] v = c.getProperty("e" + i, "false," + x[i] + "," + y[i]).split(",");
                on[i] = Boolean.parseBoolean(v[0]);
                x[i] = Integer.parseInt(v[1]);
                y[i] = Integer.parseInt(v[2]);
            }
        } catch (IOException | RuntimeException ignored) {
        }
    }

    static void save() {
        Properties c = new Properties();
        for (int i = 0; i < NAMES.length; i++) c.setProperty("e" + i, on[i] + "," + x[i] + "," + y[i]);
        try (Writer w = Files.newBufferedWriter(file())) {
            c.store(w, null);
        } catch (IOException ignored) {
        }
    }
}
