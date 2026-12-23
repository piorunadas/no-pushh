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
    public static int delay = 2;
    public static double reach = 4.5;

    private int step, wait, blockSlot, oldSlot, ownWater, ticks;
    private BlockPos lever;
    private Direction face;
    private Set<BlockPos> known;

    @Override
    public void onInitializeClient() {
        load();
        KeyMapping key = KeyBindingHelper.registerKeyBinding(new KeyMapping("Menu NoPush",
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
                ((pl.nopush.mixin.MinecraftAccessor) mc).nopush$setRightClickDelay(0);
            }
            if (errorKiller) errorKiller(mc, mc.player);
            if (autoLever && step == 0) autoLever(mc, mc.player);
        });
    }

    private static int find(LocalPlayer p, Item item) {
        for (int i = 0; i < 9; i++) if (p.getInventory().getItem(i).is(item)) return i;
        return -1;
    }

    // punkt przy rogu ściany, żeby promień ominął dźwignię
    private static void look(LocalPlayer p, BlockPos pos, Direction face) {
        Vec3 n = Vec3.atLowerCornerOf(face.getUnitVec3i());
        Vec3 corner = new Vec3(n.x == 0 ? 0.42 : 0, n.y == 0 ? 0.42 : 0, n.z == 0 ? 0.42 : 0);
        Vec3 d = Vec3.atCenterOf(pos).subtract(n.scale(0.5)).add(corner).subtract(p.getEyePosition());
        p.setYRot((float) Math.toDegrees(Math.atan2(d.z, d.x)) - 90);
        p.setXRot((float) -Math.toDegrees(Math.atan2(d.y, Math.hypot(d.x, d.z))));
    }

    private static void place(Minecraft mc, BlockPos pos, Direction face, InteractionHand hand) {
        BlockPos support = pos.relative(face.getOpposite());
        Vec3 hit = Vec3.atCenterOf(support).add(Vec3.atLowerCornerOf(face.getUnitVec3i()).scale(0.5));
        mc.gameMode.useItemOn(mc.player, hand, new BlockHitResult(hit, face, support, false));
        mc.player.swing(hand);
    }

    private void errorKiller(Minecraft mc, LocalPlayer p) {
        if (step == 0) {
            if (!mc.options.keyUse.isDown() || !(p.getMainHandItem().getItem() instanceof BlockItem)
                    || !(mc.hitResult instanceof BlockHitResult hit)) return;
            BlockState state = mc.level.getBlockState(hit.getBlockPos());
            if (!(state.getBlock() instanceof LeverBlock) || find(p, Items.WATER_BUCKET) < 0) return;
            lever = hit.getBlockPos().immutable();
            AttachFace at = state.getValue(LeverBlock.FACE);
            face = at == AttachFace.FLOOR ? Direction.UP : at == AttachFace.CEILING ? Direction.DOWN
                    : state.getValue(LeverBlock.FACING);
            blockSlot = oldSlot = p.getInventory().getSelectedSlot();
            step = 1;
            wait = 0;
        }
        if (wait-- > 0) return;
        wait = delay;
        ownWater = ticks + 30;
        if (step == 1 || step == 2) {
            int slot = find(p, step == 1 ? Items.WATER_BUCKET : Items.BUCKET);
            if (slot >= 0) {
                p.getInventory().setSelectedSlot(slot);
                look(p, lever, face);
                mc.gameMode.useItem(p, InteractionHand.MAIN_HAND);
            }
            step++;
        } else {
            p.getInventory().setSelectedSlot(blockSlot);
            place(mc, lever, face, InteractionHand.MAIN_HAND);
            p.getInventory().setSelectedSlot(oldSlot);
            step = 0;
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
        boolean off = p.getOffhandItem().is(Items.LEVER);
        int slot = find(p, Items.LEVER);
        if (!off && slot < 0) return;
        for (Direction d : Direction.values()) {
            BlockPos support = water.relative(d.getOpposite());
            if (!mc.level.getBlockState(support).isFaceSturdy(mc.level, support, d)) continue;
            int before = p.getInventory().getSelectedSlot();
            if (!off) p.getInventory().setSelectedSlot(slot);
            place(mc, water, d, off ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND);
            p.getInventory().setSelectedSlot(before);
            return;
        }
    }

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("nopush.properties");
    }

    static void save() {
        Properties c = new Properties();
        c.setProperty("noPush", "" + noPush);
        c.setProperty("fastPlace", "" + fastPlace);
        c.setProperty("errorKiller", "" + errorKiller);
        c.setProperty("autoLever", "" + autoLever);
        c.setProperty("delay", "" + delay);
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
            noPush = Boolean.parseBoolean(c.getProperty("noPush"));
            fastPlace = Boolean.parseBoolean(c.getProperty("fastPlace"));
            errorKiller = Boolean.parseBoolean(c.getProperty("errorKiller"));
            autoLever = Boolean.parseBoolean(c.getProperty("autoLever"));
            delay = Integer.parseInt(c.getProperty("delay"));
            reach = Double.parseDouble(c.getProperty("reach"));
        } catch (IOException | RuntimeException ignored) {
        }
    }
}
