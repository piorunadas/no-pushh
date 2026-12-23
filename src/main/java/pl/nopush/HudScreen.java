package pl.nopush;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.List;

public class HudScreen extends Screen {
    private int dragged = -1, dx, dy;
    private boolean wasDown;

    public HudScreen() {
        super(Component.literal("HUD"));
    }

    @Override
    protected void init() {
        addRenderableWidget(Button.builder(Component.literal("« Funkcje"), b -> minecraft.setScreen(new Menu()))
                .bounds(width / 2 - 40, height / 2 - 46, 80, 20).build());
        for (int i = 0; i < Hud.NAMES.length; i++) {
            int n = i;
            addRenderableWidget(Button.builder(text(n), b -> {
                Hud.on[n] = !Hud.on[n];
                b.setMessage(text(n));
            }).bounds(width / 2 - 162 + (i % 4) * 82, height / 2 - 20 + (i / 4) * 24, 78, 20).build());
        }
    }

    private static Component text(int i) {
        return Component.literal((Hud.on[i] ? "§a" : "§7") + Hud.NAMES[i]);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
        // przy otwartym oknie gra nie śledzi przycisku, więc pytamy system
        boolean down = org.lwjgl.glfw.GLFW.glfwGetMouseButton(org.lwjgl.glfw.GLFW.glfwGetCurrentContext(),
                org.lwjgl.glfw.GLFW.GLFW_MOUSE_BUTTON_LEFT) == org.lwjgl.glfw.GLFW.GLFW_PRESS;
        if (down && !wasDown) {
            for (int i = 0; i < Hud.NAMES.length; i++) {
                if (!Hud.on[i]) continue;
                List<String> list = Hud.lines(i, true);
                if (mouseX >= Hud.x[i] && mouseX <= Hud.x[i] + Hud.width(list)
                        && mouseY >= Hud.y[i] && mouseY <= Hud.y[i] + list.size() * 10 + 3) {
                    dragged = i;
                    dx = mouseX - Hud.x[i];
                    dy = mouseY - Hud.y[i];
                }
            }
        }
        if (!down) dragged = -1;
        if (dragged >= 0) {
            Hud.x[dragged] = Math.max(0, mouseX - dx);
            Hud.y[dragged] = Math.max(0, mouseY - dy);
        }
        wasDown = down;
        super.render(g, mouseX, mouseY, delta);
        g.drawCenteredString(font, "Włącz element i przeciągnij go myszką", width / 2, height / 2 + 34, 0xFFC4B5FD);
        Hud.draw(g, true);
    }

    @Override
    public void removed() {
        Hud.save();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
