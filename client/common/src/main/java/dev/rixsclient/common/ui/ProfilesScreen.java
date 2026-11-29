package dev.rixsclient.common.ui;

import dev.rixsclient.common.core.RixsCore;
import dev.rixsclient.render.Renderer2D;
import java.io.IOException;
import java.util.Collections;
import java.util.List;

/** Perfis de configuração: trocar, criar, e exportar/importar por código. */
public final class ProfilesScreen extends UiScreen {
    private final RixsCore core;
    private final UiScreen back;
    private String message = "";
    private TextField name;
    private float panelX;
    private float panelY;

    public ProfilesScreen(RixsCore core, UiScreen back) {
        this.core = core;
        this.back = back;
    }

    private String t(String k, Object... a) {
        return core.lang().t(k, a);
    }

    private List<String> profiles() {
        try {
            return core.config().profiles();
        } catch (IOException e) {
            return Collections.singletonList(core.config().activeProfile());
        }
    }

    @Override
    protected void layout() {
        float pw = 220;
        panelX = (width - pw) / 2;
        panelY = (height - 230) / 2;
        float y = panelY + 26;
        for (String p : profiles()) {
            if (y > panelY + 120) {
                break;
            }
            final String profile = p;
            widgets.add(
                    new Button(
                                    () ->
                                            (profile.equals(core.config().activeProfile())
                                                            ? "✔ "
                                                            : "")
                                                    + profile,
                                    false,
                                    () -> {
                                        switchTo(profile);
                                    })
                            .bounds(panelX + 10, y, pw - 20, 16));
            y += 20;
        }
        name = new TextField(t("configProfiles.newName"), 32, s -> {});
        name.bounds(panelX + 10, panelY + 134, pw - 80, 16);
        widgets.add(name);
        widgets.add(
                new Button(
                                () -> t("configProfiles.create"),
                                false,
                                () -> {
                                    if (!name.text().trim().isEmpty()) {
                                        switchTo(name.text());
                                    }
                                })
                        .bounds(panelX + pw - 66, panelY + 134, 56, 16));
        widgets.add(
                new Button(
                                () -> t("configProfiles.export"),
                                false,
                                () -> {
                                    core.game().setClipboard(core.config().exportCode());
                                    message = t("configProfiles.exported");
                                })
                        .bounds(panelX + 10, panelY + 158, (pw - 26) / 2, 16));
        widgets.add(
                new Button(
                                () -> t("configProfiles.import"),
                                false,
                                () -> {
                                    try {
                                        core.config().importCode(core.game().clipboard());
                                        core.save();
                                        message = t("configProfiles.imported");
                                    } catch (IllegalArgumentException e) {
                                        message = t("configProfiles.invalidCode");
                                    }
                                })
                        .bounds(panelX + 16 + (pw - 26) / 2, panelY + 158, (pw - 26) / 2, 16));
        widgets.add(
                new Button(() -> t("menu.back"), true, () -> host.open(back))
                        .bounds(panelX + pw - 70, panelY + 204, 60, 16));
    }

    private void switchTo(String profile) {
        try {
            core.config().switchProfile(profile);
            message = t("configProfiles.switched", "name", core.config().activeProfile());
        } catch (IOException e) {
            message = e.getMessage();
        }
        attach(host, width, height);
    }

    @Override
    public void render(Renderer2D r, float mx, float my) {
        r.fillRect(0, 0, width, height, 0x66000000);
        r.fillRoundedRect(panelX, panelY, 220, 230, 6, Theme.BG);
        r.drawText(t("configProfiles.title"), panelX + 10, panelY + 9, Theme.TEXT, false);
        r.drawText(message, panelX + 10, panelY + 184, Theme.SUCCESS, false);
        super.render(r, mx, my);
    }

    @Override
    public void keyTyped(char c, int key) {
        if (key == KEY_ESCAPE && !name.focused()) {
            host.open(back);
            return;
        }
        super.keyTyped(c, key);
    }
}
