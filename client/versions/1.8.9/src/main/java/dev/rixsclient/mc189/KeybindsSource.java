package dev.rixsclient.mc189;

import dev.rixsclient.common.core.RixsCore;
import dev.rixsclient.common.ui.KeybindsScreen;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.option.GameOptions;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.resource.language.I18n;

/** Liga a tela de teclas da Rixs às teclas do Minecraft 1.8.9. */
public final class KeybindsSource implements KeybindsScreen.Source {
    private final MinecraftClient mc = MinecraftClient.getInstance();
    private final Screen back;

    private KeybindsSource(Screen back) {
        this.back = back;
    }

    /** A tela de teclas; ao sair, volta para {@code back}. */
    public static RixsScreen screen(RixsCore core, Screen back) {
        return new RixsScreen(core, new KeybindsScreen(core, new KeybindsSource(back)));
    }

    @Override
    public List<KeybindsScreen.Bind> minecraft() {
        List<KeybindsScreen.Bind> out = new ArrayList<>();
        KeyBinding[] keys = Arrays.copyOf(mc.options.allKeys, mc.options.allKeys.length);
        List<String> order =
                Arrays.asList(
                        "key.categories.movement",
                        "key.categories.gameplay",
                        "key.categories.inventory",
                        "key.categories.multiplayer",
                        "key.categories.misc");
        Arrays.sort(
                keys,
                (x, y) -> {
                    int a = order.indexOf(x.getCategory());
                    int c = order.indexOf(y.getCategory());
                    a = a < 0 ? 99 : a;
                    c = c < 0 ? 99 : c;
                    return a != c ? Integer.compare(a, c) : 0;
                });
        for (KeyBinding k : keys) {
            if ("key.categories.stream".equals(k.getCategory())) {
                continue;
            }
            out.add(
                    new KeybindsScreen.Bind(
                            I18n.translate(k.getCategory()),
                            () -> I18n.translate(k.getTranslationKey()),
                            k::getCode,
                            k.getDefaultCode(),
                            code -> {
                                mc.options.setKeyBindingCode(k, code);
                                KeyBinding.updateKeysByCode();
                            },
                            true));
        }
        return out;
    }

    @Override
    public String keyName(int code) {
        return GameOptions.getFormattedNameForKeyCode(code);
    }

    @Override
    public boolean inWorld() {
        return mc.world != null;
    }

    @Override
    public void save() {
        mc.options.save();
    }

    @Override
    public void back() {
        mc.setScreen(back);
    }
}
