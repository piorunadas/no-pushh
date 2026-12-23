package pl.nopush;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.function.*;

public class Menu extends Screen {
    public Menu() {
        super(Component.literal("NoPush"));
    }

    @Override
    protected void init() {
        toggle(0, "NoPush", () -> Mod.noPush, v -> Mod.noPush = v);
        toggle(1, "Fast place", () -> Mod.fastPlace, v -> Mod.fastPlace = v);
        toggle(2, "Error killer", () -> Mod.errorKiller, v -> Mod.errorKiller = v);
        toggle(3, "Auto lever", () -> Mod.autoLever, v -> Mod.autoLever = v);
        slider(4, Mod.delay / 10.0, v -> Mod.delay = (int) Math.round(v * 10),
                () -> "Error killer: przerwa " + Mod.delay + " tick.");
        slider(5, (Mod.reach - 1) / 3.5, v -> Mod.reach = Math.round((1 + v * 3.5) * 10) / 10.0,
                () -> "Auto lever: zasięg " + Mod.reach);
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float delta) {
        int x = width / 2, y = height / 2;
        g.fill(0, 0, width, height, 0x90000000);
        g.fill(x - 113, y - 101, x + 113, y + 87, 0xFF8B5CF6);
        g.fill(x - 112, y - 100, x + 112, y + 86, 0xF5111118);
        g.fill(x - 112, y - 100, x + 112, y - 78, 0xFF1D1B2A);
        g.fill(x - 112, y - 78, x + 112, y - 76, 0xFF8B5CF6);
        // paski przy włączonych funkcjach
        boolean[] on = {Mod.noPush, Mod.fastPlace, Mod.errorKiller, Mod.autoLever};
        for (int i = 0; i < on.length; i++) {
            g.fill(x - 107, y - 70 + i * 24, x - 104, y - 50 + i * 24, on[i] ? 0xFF4ADE80 : 0xFF3F3F4A);
        }
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
        super.render(g, mouseX, mouseY, delta);
        g.drawCenteredString(font, "§lNoPush §r§dmenu", width / 2, height / 2 - 93, 0xFFFFFFFF);
    }

    private void toggle(int row, String name, BooleanSupplier get, Consumer<Boolean> set) {
        Supplier<Component> text = () -> Component.literal(name + ": " + (get.getAsBoolean() ? "§a● WŁ" : "§7○ WYŁ"));
        addRenderableWidget(Button.builder(text.get(), b -> {
            set.accept(!get.getAsBoolean());
            b.setMessage(text.get());
        }).bounds(width / 2 - 100, height / 2 - 70 + row * 24, 200, 20).build());
    }

    private void slider(int row, double value, DoubleConsumer set, Supplier<String> label) {
        addRenderableWidget(new AbstractSliderButton(width / 2 - 100, height / 2 - 70 + row * 24, 200, 20,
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
