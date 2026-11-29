package dev.rixsclient.mc189.tweak;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.launchwrapper.ITweaker;
import net.minecraft.launchwrapper.LaunchClassLoader;

/**
 * Tweaker principal quando o OptiFine não está no perfil: devolve ao jogo os argumentos que o
 * LaunchWrapper tira (versão, pastas). Com o OptiFine, quem faz isso é o próprio OptiFineTweaker.
 */
public final class RixsTweaker implements ITweaker {
    private final List<String> args = new ArrayList<>();

    @Override
    public void acceptOptions(List<String> options, File gameDir, File assetsDir, String profile) {
        args.addAll(options);
        if (gameDir != null) {
            args.add("--gameDir");
            args.add(gameDir.getAbsolutePath());
        }
        if (assetsDir != null) {
            args.add("--assetsDir");
            args.add(assetsDir.getAbsolutePath());
        }
        if (profile != null) {
            args.add("--version");
            args.add(profile);
        }
    }

    @Override
    public void injectIntoClassLoader(LaunchClassLoader classLoader) {
        // O Mixin (próximo tweaker) cuida das classes.
    }

    @Override
    public String getLaunchTarget() {
        return "net.minecraft.client.main.Main";
    }

    @Override
    public String[] getLaunchArguments() {
        return args.toArray(new String[0]);
    }
}
