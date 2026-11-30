package dev.rixsclient.common.modules;

import dev.rixsclient.common.module.Category;
import dev.rixsclient.common.module.Module;
import dev.rixsclient.common.setting.BooleanSetting;
import dev.rixsclient.common.setting.ListSetting;
import dev.rixsclient.common.setting.ModeSetting;
import dev.rixsclient.common.setting.NumberSetting;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Modo Turbo: troca as opções de vídeo pelas mais leves e, ao desligar, devolve exatamente as suas.
 * Os "extras" (distância de baús/placas e de mobs, sem chuva) valem enquanto estiver ligado.
 */
public final class TurboModule extends Module {
    private final NumberSetting viewDistance =
            setting(new NumberSetting("viewDistance", 6, 2, 16, 1, " chunks"));
    private final ModeSetting particles =
            setting(new ModeSetting("particles", "minimal", "all", "decreased", "minimal"));
    private final BooleanSetting noClouds = setting(new BooleanSetting("noClouds", true));
    private final BooleanSetting fastGraphics = setting(new BooleanSetting("fastGraphics", true));
    private final BooleanSetting noSmoothLighting =
            setting(new BooleanSetting("noSmoothLighting", true));
    private final BooleanSetting noVsync = setting(new BooleanSetting("noVsync", true));
    private final BooleanSetting unlimitedFps = setting(new BooleanSetting("unlimitedFps", true));
    private final BooleanSetting noShadows = setting(new BooleanSetting("noShadows", true));
    private final BooleanSetting noMipmap = setting(new BooleanSetting("noMipmap", true));
    private final NumberSetting blockEntityDistance =
            setting(new NumberSetting("blockEntityDistance", 24, 8, 64, 4, " blocos"));
    private final NumberSetting entityDistance =
            setting(new NumberSetting("entityDistance", 48, 16, 128, 8, " blocos"));
    private final BooleanSetting noWeather = setting(new BooleanSetting("noWeather", true));

    /** Suas opções de antes (para voltar mesmo depois de fechar o jogo). */
    private final ListSetting saved =
            setting(new ListSetting("saved", Collections.<String>emptyList()));

    public TurboModule() {
        super("turbo", Category.PERFORMANCE, "turbo", false, false);
        saved.visibleWhen(() -> false);
        defaultToggleKey(49); // N
    }

    /** Opções leves que o Turbo aplica. */
    Map<String, Integer> lightSettings() {
        Map<String, Integer> m = new HashMap<>();
        m.put("viewDistance", viewDistance.asInt());
        m.put("particle", particles.is("all") ? 0 : particles.is("decreased") ? 1 : 2);
        if (noClouds.on()) {
            m.put("cloudMode", 0);
        }
        if (fastGraphics.on()) {
            m.put("fancyGraphics", 0);
        }
        if (noSmoothLighting.on()) {
            m.put("ao", 0);
        }
        if (noVsync.on()) {
            m.put("vsync", 0);
        }
        if (unlimitedFps.on()) {
            m.put("maxFramerate", 260);
        }
        if (noShadows.on()) {
            m.put("entityShadows", 0);
        }
        if (noMipmap.on()) {
            m.put("mipmapLevels", 0);
        }
        return m;
    }

    @Override
    protected void onEnable() {
        if (game == null) {
            return;
        }
        Map<String, Integer> light = lightSettings();
        // Guarda as suas (só as que vamos mexer). Se já havia algo salvo, mantém o original.
        if (saved.get().isEmpty()) {
            Map<String, Integer> now = game.videoSettings();
            List<String> keep = new ArrayList<>();
            for (String k : light.keySet()) {
                Integer v = now.get(k);
                if (v != null) {
                    keep.add(k + "=" + v);
                }
            }
            saved.set(keep);
        }
        game.applyVideo(light);
        game.notify("§aModo Turbo: ligado §7(N para voltar suas opções)");
    }

    @Override
    protected void onDisable() {
        if (game == null) {
            return;
        }
        Map<String, Integer> restore = new HashMap<>();
        for (String e : saved.get()) {
            String[] kv = e.split("=", 2);
            if (kv.length == 2) {
                try {
                    restore.put(kv[0], Integer.parseInt(kv[1]));
                } catch (NumberFormatException ignored) {
                    // entrada estranha: pula
                }
            }
        }
        if (!restore.isEmpty()) {
            game.applyVideo(restore);
        }
        saved.set(Collections.<String>emptyList());
        game.notify("§cModo Turbo: desligado §7(suas opções voltaram)");
    }

    /** Distância máxima (em blocos) para baús, placas, cabeças e afins; 0 = sem limite. */
    public int blockEntityDistance() {
        return isEnabled() ? blockEntityDistance.asInt() : 0;
    }

    /** Distância máxima (em blocos) para mobs e outras entidades (jogadores sempre aparecem). */
    public int entityDistance() {
        return isEnabled() ? entityDistance.asInt() : 0;
    }

    public boolean noWeather() {
        return isEnabled() && noWeather.on();
    }
}
