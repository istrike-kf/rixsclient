package dev.rixsclient.mc189;

import dev.rixsclient.common.core.RixsCore;
import dev.rixsclient.common.ui.HudEditorScreen;
import dev.rixsclient.common.ui.UiScreen;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import org.lwjgl.input.Mouse;

/** Tela do Minecraft que hospeda uma tela da RixsUI. */
public final class RixsScreen extends Screen {
    private final RixsCore core;
    private final UiScreen ui;
    private boolean switching;

    public RixsScreen(RixsCore core, UiScreen ui) {
        this.core = core;
        this.ui = ui;
    }

    private final UiScreen.Host host =
            new UiScreen.Host() {
                @Override
                public void close() {
                    MinecraftClient.getInstance().setScreen(null);
                }

                @Override
                public void open(UiScreen screen) {
                    switching = true;
                    MinecraftClient.getInstance().setScreen(new RixsScreen(core, screen));
                }
            };

    @Override
    public void init() {
        ui.attach(host, width, height);
    }

    @Override
    public void render(int mouseX, int mouseY, float delta) {
        if (ui instanceof HudEditorScreen) {
            ((HudEditorScreen) ui).mouseMoved(mouseX, mouseY);
        }
        ui.render(McRenderer.INSTANCE, mouseX, mouseY);
    }

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int button) {
        ui.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    protected void mouseReleased(int mouseX, int mouseY, int button) {
        ui.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    protected void mouseDragged(int mouseX, int mouseY, int button, long time) {
        ui.mouseDragged(mouseX, mouseY, button);
    }

    @Override
    protected void keyPressed(char c, int key) {
        ui.keyTyped(c, key);
    }

    @Override
    public void handleMouse() {
        super.handleMouse();
        int wheel = Mouse.getEventDWheel();
        if (wheel != 0) {
            float mx = Mouse.getEventX() * width / (float) client.width;
            float my = height - Mouse.getEventY() * height / (float) client.height - 1;
            ui.scrolled(mx, my, wheel);
        }
    }

    @Override
    public void removed() {
        if (!switching) {
            ui.onClose();
        } else {
            core.save();
        }
    }

    @Override
    public boolean shouldPauseGame() {
        return false;
    }
}
