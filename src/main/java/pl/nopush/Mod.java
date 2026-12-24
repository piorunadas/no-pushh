package pl.nopush;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.glfw.GLFW;

import java.io.*;
import java.nio.file.*;
import java.util.*;

public class Mod implements ClientModInitializer {
    public static boolean noPush = true, fastPlace = false, errorKiller = false, autoLever = false;
    public static int delay = 2, placeDelay = 1;
    public static double reach = 4.5;
    public static int color = 0;
    static final int[] COLORS = {0xFF8B5CF6, 0xFF3B82F6, 0xFF22C55E, 0xFFEF4444, 0xFFF97316, 0xFFEC4899};
    static final String[] COLOR_NAMES = {"Fiolet", "Niebieski", "Zielony", "Czerwony", "Pomarańcz", "Róż"};

    static int accent() {
        return COLORS[Math.floorMod(color, COLORS.length)];
    }

    private int step, wait, blockSlot, oldSlot, ownWater, ticks;
    private BlockPos lever;
    private Direction face;
    private Set<BlockPos> known;
    private int tries;

    @Override
    public void onInitializeClient() {
        instance = this;
        load();
        Hud.load();
        net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry.addLast(
                Identifier.fromNamespaceAndPath("nopush", "hud"), (g, tracker) -> {
                    Esp.draw(g, tracker.getGameTimeDeltaPartialTick(true));
                    if (!(Minecraft.getInstance().screen instanceof HudScreen)) Hud.draw(g, false);
                });
        KeyMapping key = KeyBindingHelper.registerKeyBinding(new KeyMapping("Nemos Helper",
                InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_N,
                KeyMapping.Category.register(Identifier.fromNamespaceAndPath("nopush", "main"))));
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            while (key.consumeClick()) if (mc.screen == null) mc.setScreen(new Menu());
            if (mc.player == null || mc.level == null || mc.gameMode == null) {
                known = null;
                step = 0;
                return;
            }
            ticks++;
            if (mc.screen != null) return;
            if (mc.player.getMainHandItem().is(Items.WATER_BUCKET) && mc.options.keyUse.isDown()) ownWater = ticks + 30;
            if (fastPlace && mc.player.getMainHandItem().getItem() instanceof BlockItem) {
                var click = (pl.nopush.mixin.MinecraftAccessor) mc;
                if (click.nopush$getRightClickDelay() > placeDelay) click.nopush$setRightClickDelay(placeDelay);
            }
            if (step != 0) run(mc);
            // w trakcie sekwencji gra nie może sama klikać wiadrem
            if (step != 0) ((pl.nopush.mixin.MinecraftAccessor) mc).nopush$setRightClickDelay(10);
            if (autoLever && step == 0) autoLever(mc, mc.player);
        });
    }

    private static void say(LocalPlayer p, String text) {
        p.displayClientMessage(net.minecraft.network.chat.Component.literal(text), true);
    }

    private static int find(LocalPlayer p, Item item) {
        for (int i = 0; i < 9; i++) if (p.getInventory().getItem(i).is(item)) return i;
        return -1;
    }

    // szuka punktu na ścianie za dźwignią, którego dźwignia nie zasłania
    private static boolean aim(LocalPlayer p, BlockPos pos, Direction face) {
        BlockPos support = pos.relative(face.getOpposite());
        Vec3 n = Vec3.atLowerCornerOf(face.getUnitVec3i());
        Vec3 eye = p.getEyePosition();
        double[] steps = {0.45, -0.45, 0.3, -0.3, 0};
        for (double u : steps) {
            for (double v : steps) {
                Vec3 off = n.x != 0 ? new Vec3(0, u, v) : n.y != 0 ? new Vec3(u, 0, v) : new Vec3(u, v, 0);
                Vec3 point = Vec3.atCenterOf(support).add(n.scale(0.5)).add(off);
                BlockHitResult ray = p.level().clip(new ClipContext(eye, point.subtract(n.scale(0.05)),
                        ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, p));
                if (!ray.getBlockPos().equals(support) || ray.getDirection() != face) continue;
                Vec3 d = point.subtract(eye);
                p.setYRot((float) Math.toDegrees(Math.atan2(d.z, d.x)) - 90);
                p.setXRot((float) -Math.toDegrees(Math.atan2(d.y, Math.hypot(d.x, d.z))));
                return true;
            }
        }
        return false;
    }

    private static void place(Minecraft mc, BlockPos pos, Direction face, InteractionHand hand) {
        BlockPos support = pos.relative(face.getOpposite());
        Vec3 hit = Vec3.atCenterOf(support).add(Vec3.atLowerCornerOf(face.getUnitVec3i()).scale(0.5));
        mc.gameMode.useItemOn(mc.player, hand, new BlockHitResult(hit, face, support, false));
        mc.player.swing(hand);
    }

    private static Mod instance;

    // wywoływane przy każdym prawym kliknięciu, zanim zrobi to gra
    public static boolean onUse() {
        return instance != null && instance.click(Minecraft.getInstance());
    }

    private boolean click(Minecraft mc) {
        if (step != 0) return true;
        LocalPlayer p = mc.player;
        if (!errorKiller || p == null || !(p.getMainHandItem().getItem() instanceof BlockItem)
                || !(mc.hitResult instanceof BlockHitResult)) return false;
        BlockPos found = leverNearCrosshair(mc, p);
        if (found == null) return false;
        BlockState state = mc.level.getBlockState(found);
        if (find(p, Items.WATER_BUCKET) < 0) {
            say(p, "Error killer: brak wiadra z wodą na pasku");
            return false;
        }
        say(p, "Error killer: start");
        lever = found;
        AttachFace at = state.getValue(LeverBlock.FACE);
        face = at == AttachFace.FLOOR ? Direction.UP : at == AttachFace.CEILING ? Direction.DOWN
                : state.getValue(LeverBlock.FACING);
        blockSlot = oldSlot = p.getInventory().getSelectedSlot();
        step = 1;
        wait = 0;
        run(mc);
        return true;
    }

    // dźwignia w zasięgu, najbliżej linii patrzenia (do 1,2 bloku od celownika)
    private static BlockPos leverNearCrosshair(Minecraft mc, LocalPlayer p) {
        Vec3 eye = p.getEyePosition();
        Vec3 view = p.getViewVector(1);
        double range = p.blockInteractionRange();
        BlockPos best = null;
        double bestDist = 1.2;
        for (BlockPos pos : BlockPos.betweenClosed(p.blockPosition().offset(-5, -5, -5), p.blockPosition().offset(5, 6, 5))) {
            if (!(mc.level.getBlockState(pos).getBlock() instanceof LeverBlock)) continue;
            Vec3 to = Vec3.atCenterOf(pos).subtract(eye);
            double along = to.dot(view);
            if (along < 0 || to.length() > range + 0.5) continue;
            double off = to.subtract(view.scale(along)).length();
            if (off < bestDist) {
                bestDist = off;
                best = pos.immutable();
            }
        }
        return best;
    }

    // przerwa 0 = cała sekwencja w jednym ticku
    private void run(Minecraft mc) {
        do {
            // obrót tylko na czas pakietu, kamera zostaje na miejscu
            float yaw = mc.player.getYRot(), pitch = mc.player.getXRot();
            errorStep(mc, mc.player);
            mc.player.setYRot(yaw);
            mc.player.setXRot(pitch);
        } while (step != 0 && delay == 0);
    }

    private void errorStep(Minecraft mc, LocalPlayer p) {
        if (wait-- > 0) return;
        wait = delay;
        ownWater = ticks + 30;
        if (step == 1) {
            int slot = find(p, Items.WATER_BUCKET);
            if (slot < 0 || !aim(p, lever, face)) {
                say(p, "Error killer: nie widzę ściany za dźwignią, podejdź z innej strony");
                p.getInventory().setSelectedSlot(oldSlot);
                step = 0;
                return;
            }
            p.getInventory().setSelectedSlot(slot);
            mc.gameMode.useItem(p, InteractionHand.MAIN_HAND);
            step = 2;
        } else if (step == 2) {
            int slot = find(p, Items.BUCKET);
            if (slot >= 0 && mc.level.getFluidState(lever).isSource() && aim(p, lever, face)) {
                p.getInventory().setSelectedSlot(slot);
                mc.gameMode.useItem(p, InteractionHand.MAIN_HAND);
            }
            step = 3;
        } else {
            // stawiamy blok i ponawiamy, jeśli nie wszedł
            p.getInventory().setSelectedSlot(blockSlot);
            BlockState now = mc.level.getBlockState(lever);
            if (step < 6 && (now.canBeReplaced() || now.getBlock() instanceof LeverBlock)) {
                place(mc, lever, face, InteractionHand.MAIN_HAND);
                step++;
            } else {
                p.getInventory().setSelectedSlot(oldSlot);
                step = 0;
            }
        }
    }

    private void autoLever(Minecraft mc, LocalPlayer p) {
        Set<BlockPos> now = new HashSet<>();
        BlockPos water = null;
        for (BlockPos pos : BlockPos.betweenClosed(p.blockPosition().offset(-7, -5, -7), p.blockPosition().offset(7, 7, 7))) {
            var fluid = mc.level.getFluidState(pos);
            if (!fluid.is(FluidTags.WATER) || !fluid.isSource()) continue;
            now.add(pos.immutable());
            if (known != null && !known.contains(pos) && ticks > ownWater
                    && p.getEyePosition().distanceTo(Vec3.atCenterOf(pos)) <= reach) water = pos.immutable();
        }
        known = now;
        if (water == null) return;
        say(p, "Auto lever: widzę wodę");
        boolean off = p.getOffhandItem().is(Items.LEVER);
        int slot = find(p, Items.LEVER);
        if (!off && slot < 0) {
            say(p, "Auto lever: brak dźwigni");
            return;
        }
        // najpierw ściany widoczne z miejsca gracza
        for (Direction d : Direction.values()) {
            BlockPos support = water.relative(d.getOpposite());
            if (!mc.level.getBlockState(support).isFaceSturdy(mc.level, support, d)) continue;
            float yaw = p.getYRot(), pitch = p.getXRot();
            if (!aim(p, water, d)) continue;
            int before = p.getInventory().getSelectedSlot();
            if (!off) p.getInventory().setSelectedSlot(slot);
            place(mc, water, d, off ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND);
            p.getInventory().setSelectedSlot(before);
            p.setYRot(yaw);
            p.setXRot(pitch);
            // jeśli woda nadal jest, spróbujemy jeszcze raz w następnym ticku
            if (mc.level.getFluidState(water).isSource() && ++tries < 5) known.remove(water);
            else tries = 0;
            return;
        }
        say(p, "Auto lever: nie widzę ściany przy wodzie");
        if (++tries < 5) known.remove(water);
        else tries = 0;
    }

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("nopush.properties");
    }

    static void save() {
        Properties c = new Properties();
        c.setProperty("noPush", "" + noPush);
        c.setProperty("tracerPlayers", "" + Esp.tracerPlayers);
        c.setProperty("tracerMobs", "" + Esp.tracerMobs);
        c.setProperty("tagPlayers", "" + Esp.tagPlayers);
        c.setProperty("tagMobs", "" + Esp.tagMobs);
        c.setProperty("fastPlace", "" + fastPlace);
        c.setProperty("errorKiller", "" + errorKiller);
        c.setProperty("autoLever", "" + autoLever);
        c.setProperty("delay", "" + delay);
        c.setProperty("color", "" + color);
        c.setProperty("placeDelay", "" + placeDelay);
        c.setProperty("reach", "" + reach);
        try (Writer w = Files.newBufferedWriter(file())) {
            c.store(w, null);
        } catch (IOException ignored) {
        }
    }

    private static void load() {
        Properties c = new Properties();
        try (Reader r = Files.newBufferedReader(file())) {
            c.load(r);
            Esp.tracerPlayers = Boolean.parseBoolean(c.getProperty("tracerPlayers"));
            Esp.tracerMobs = Boolean.parseBoolean(c.getProperty("tracerMobs"));
            Esp.tagPlayers = Boolean.parseBoolean(c.getProperty("tagPlayers"));
            Esp.tagMobs = Boolean.parseBoolean(c.getProperty("tagMobs"));
            noPush = Boolean.parseBoolean(c.getProperty("noPush"));
            fastPlace = Boolean.parseBoolean(c.getProperty("fastPlace"));
            errorKiller = Boolean.parseBoolean(c.getProperty("errorKiller"));
            autoLever = Boolean.parseBoolean(c.getProperty("autoLever"));
            delay = Integer.parseInt(c.getProperty("delay"));
            color = Integer.parseInt(c.getProperty("color", "0"));
            placeDelay = Integer.parseInt(c.getProperty("placeDelay", "1"));
            reach = Double.parseDouble(c.getProperty("reach"));
        } catch (IOException | RuntimeException ignored) {
        }
    }
}
