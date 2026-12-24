package pl.nopush;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.function.*;

public class Menu extends Screen {
    public Menu() {
        super(Component.literal("Nemos Helper"));
    }

    private static final String[] NAMES = {"NoPush", "Fast place", "Error killer", "Auto lever"};
    private static final String[] INFO = {"bez wypychania", "szybkie stawianie", "woda na dźwignię", "dźwignia na wodę"};

    private int left() { return width / 2 - 170; }

    private int top() { return height / 2 - 92; }

    @Override
    protected void init() {
        addRenderableWidget(Button.builder(Component.literal(Mod.COLOR_NAMES[Math.floorMod(Mod.color, 6)]), b -> {
            Mod.color = Math.floorMod(Mod.color + 1, 6);
            b.setMessage(Component.literal(Mod.COLOR_NAMES[Mod.color]));
        }).bounds(left() + 6, top() + 5, 70, 20).build());
        addRenderableWidget(Button.builder(Component.literal("HUD »"), b -> minecraft.setScreen(new HudScreen()))
                .bounds(left() + 282, top() + 5, 52, 20).build());
        esp(0, "Tracer gracze", () -> Esp.tracerPlayers, v -> Esp.tracerPlayers = v);
        esp(1, "Tracer moby", () -> Esp.tracerMobs, v -> Esp.tracerMobs = v);
        esp(2, "Tagi gracze", () -> Esp.tagPlayers, v -> Esp.tagPlayers = v);
        esp(3, "Tagi moby", () -> Esp.tagMobs, v -> Esp.tagMobs = v);
        toggle(0, () -> Mod.noPush, v -> Mod.noPush = v);
        toggle(1, () -> Mod.fastPlace, v -> Mod.fastPlace = v);
        toggle(2, () -> Mod.errorKiller, v -> Mod.errorKiller = v);
        toggle(3, () -> Mod.autoLever, v -> Mod.autoLever = v);
        slider(0, (Mod.placeDelay - 1) / 3.0, v -> Mod.placeDelay = 1 + (int) Math.round(v * 3),
                () -> "Co " + Mod.placeDelay + " tick.");
        slider(1, Mod.delay / 10.0, v -> Mod.delay = (int) Math.round(v * 10),
                () -> "Przerwa " + Mod.delay + " tick.");
        slider(2, (Mod.reach - 1) / 3.5, v -> Mod.reach = Math.round((1 + v * 3.5) * 10) / 10.0,
                () -> "Zasięg " + Mod.reach);
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float delta) {
        int x = left(), y = top();
        g.fill(0, 0, width, height, 0xA0000000);
        g.fill(x - 1, y - 1, x + 341, y + 185, Mod.accent());
        g.fill(x, y, x + 340, y + 184, 0xFA0E0E15);
        g.fillGradient(x, y, x + 340, y + 30, (Mod.accent() >> 1 & 0x7F7F7F) | 0xFF000000, 0xFF1D1B2A);
        boolean[] on = {Mod.noPush, Mod.fastPlace, Mod.errorKiller, Mod.autoLever};
        for (int i = 0; i < 4; i++) {
            int row = y + 38 + i * 36;
            g.fill(x + 8, row, x + 196, row + 30, 0xFF1A1926);
            g.fill(x + 8, row, x + 11, row + 30, on[i] ? 0xFF4ADE80 : 0xFF4B4B58);
        }
        g.fill(x + 204, y + 38, x + 332, y + 176, 0xFF15141F);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
        super.render(g, mouseX, mouseY, delta);
        int x = left(), y = top();
        g.drawCenteredString(font, "§lNemos §r Helper", width / 2, y + 11, 0xFFFFFFFF);
        for (int i = 0; i < 4; i++) {
            g.drawString(font, NAMES[i], x + 18, y + 44 + i * 36, 0xFFFFFFFF);
            g.drawString(font, INFO[i], x + 18, y + 56 + i * 36, 0xFF8E8BA8);
        }
        String[] headers = {"Fast place", "Error killer", "Auto lever"};
        for (int i = 0; i < 3; i++) g.drawString(font, headers[i], x + 210, y + 46 + i * 44, Mod.accent());
    }

    private void toggle(int row, BooleanSupplier get, Consumer<Boolean> set) {
        Supplier<Component> text = () -> Component.literal(get.getAsBoolean() ? "§aWŁ" : "§7WYŁ");
        addRenderableWidget(Button.builder(text.get(), b -> {
            set.accept(!get.getAsBoolean());
            b.setMessage(text.get());
        }).bounds(left() + 146, top() + 43 + row * 36, 44, 20).build());
    }

    private void esp(int column, String name, BooleanSupplier get, Consumer<Boolean> set) {
        Supplier<Component> text = () -> Component.literal((get.getAsBoolean() ? "§a" : "§7") + name);
        addRenderableWidget(Button.builder(text.get(), b -> {
            set.accept(!get.getAsBoolean());
            b.setMessage(text.get());
        }).bounds(left() + column * 86, top() + 190, 82, 20).build());
    }

    private void slider(int row, double value, DoubleConsumer set, Supplier<String> label) {
        addRenderableWidget(new AbstractSliderButton(left() + 208, top() + 58 + row * 44, 120, 20,
                Component.literal(label.get()), value) {
            @Override
            protected void updateMessage() {
                setMessage(Component.literal(label.get()));
            }

            @Override
            protected void applyValue() {
                set.accept(this.value);
            }
        });
    }

    @Override
    public void removed() {
        Mod.save();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
