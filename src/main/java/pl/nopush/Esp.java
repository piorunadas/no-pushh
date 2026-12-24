package pl.nopush;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** Tracersy i nametagi rysowane na HUD-zie (tylko widok z pierwszej osoby). */
public class Esp {
    public static boolean tracerPlayers, tracerMobs, tagPlayers, tagMobs;
    private static final double RANGE = 64;

    static void draw(GuiGraphics g, float partial) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || mc.options.hideGui
                || !mc.options.getCameraType().isFirstPerson()) return;
        if (!tracerPlayers && !tracerMobs && !tagPlayers && !tagMobs) return;
        Vec3 eye = mc.player.getEyePosition(partial);
        Vec3 view = mc.player.getViewVector(partial);
        float cx = g.guiWidth() / 2f, cy = g.guiHeight() / 2f;

        for (Entity e : mc.level.entitiesForRendering()) {
            if (e == mc.player || !(e instanceof LivingEntity living) || !living.isAlive()) continue;
            boolean isPlayer = e instanceof Player;
            if (!isPlayer && !(e instanceof Mob)) continue;
            boolean tracer = isPlayer ? tracerPlayers : tracerMobs;
            boolean tag = isPlayer ? tagPlayers : tagMobs;
            if (!tracer && !tag) continue;
            double distance = mc.player.distanceTo(e);
            if (distance > RANGE) continue;

            Vec3 pos = e.getPosition(partial);
            if (tracer) {
                Vec3 middle = pos.add(0, e.getBbHeight() / 2, 0);
                Vec3 ndc = mc.gameRenderer.projectPointToScreen(middle);
                float dx = (float) ndc.x * cx, dy = (float) -ndc.y * cy;
                float length = (float) Math.hypot(dx, dy);
                // cel za plecami: rzutowanie odwraca kierunek
                if (middle.subtract(eye).dot(view) <= 0) {
                    float scale = g.guiWidth() / Math.max(length, 0.001f);
                    dx *= -scale;
                    dy *= -scale;
                    length = g.guiWidth();
                }
                g.pose().pushMatrix();
                g.pose().translate(cx, cy);
                g.pose().rotate((float) Math.atan2(dy, dx));
                g.fill(0, 0, (int) Math.min(length, g.guiWidth()), 1, isPlayer ? Mod.accent() : 0xFFFBBF24);
                g.pose().popMatrix();
            }
            if (tag) {
                Vec3 head = pos.add(0, e.getBbHeight() + 0.5, 0);
                if (head.subtract(eye).dot(view) <= 0) continue;
                Vec3 ndc = mc.gameRenderer.projectPointToScreen(head);
                int x = (int) (cx + ndc.x * cx), y = (int) (cy - ndc.y * cy);
                String text = e.getName().getString() + " §c" + (int) Math.ceil(living.getHealth()) + " HP §7"
                        + (int) distance + "m";
                int w = mc.font.width(text);
                g.fill(x - w / 2 - 2, y - 11, x + w / 2 + 2, y, 0x90000000);
                g.drawString(mc.font, text, x - w / 2, y - 9, 0xFFFFFFFF);
            }
        }
    }
}
