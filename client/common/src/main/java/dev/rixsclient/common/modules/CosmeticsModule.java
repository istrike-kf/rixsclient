package dev.rixsclient.common.modules;

import dev.rixsclient.common.module.Category;
import dev.rixsclient.common.module.Module;
import dev.rixsclient.common.setting.ModeSetting;

/**
 * Cosméticos locais e originais (capas, capa animada, chapéus e asas do Rixs Client). Só aparecem
 * na sua tela: os outros jogadores não veem, porque o projeto não tem servidor próprio.
 */
public final class CosmeticsModule extends Module {
    public static final String[] CAPES = {
        "none", "rixs", "carbono", "brasa", "brasil", "neon", "rixs-animada", "galaxia", "fogo"
    };
    public static final String[] HATS = {"none", "cartola", "coroa", "bone", "aureola", "chifres"};
    public static final String[] WINGS = {"none", "rixs", "anjo", "dragao"};
    public static final String[] AURAS = {
        "none", "estrelas", "coracoes", "fogo", "neve", "orbita", "espiral"
    };

    /** Capas animadas: quantos quadros a textura tem (empilhados na vertical). */
    public static int capeFrames(String cape) {
        return "rixs-animada".equals(cape) || "galaxia".equals(cape) || "fogo".equals(cape) ? 8 : 1;
    }

    private final ModeSetting cape = setting(new ModeSetting("cape", "rixs", CAPES));
    private final ModeSetting hat = setting(new ModeSetting("hat", "none", HATS));
    private final ModeSetting wings = setting(new ModeSetting("wings", "none", WINGS));
    private final ModeSetting aura = setting(new ModeSetting("aura", "none", AURAS));

    public CosmeticsModule(ModuleContext ctx) {
        super("cosmetics", Category.VISUAL, "shirt", true, false);
    }

    /** Capa escolhida, ou nulo para nenhuma. */
    public String cape() {
        return isEnabled() && !cape.is("none") ? cape.get() : null;
    }

    public void setCape(String id) {
        if (cape.modes().contains(id)) {
            cape.set(id);
        }
    }

    /** Chapéu escolhido, ou nulo. */
    public String hat() {
        return isEnabled() && !hat.is("none") ? hat.get() : null;
    }

    public void setHat(String id) {
        if (hat.modes().contains(id)) {
            hat.set(id);
        }
    }

    /** Asas escolhidas, ou nulo. */
    public String wings() {
        return isEnabled() && !wings.is("none") ? wings.get() : null;
    }

    /** Aura escolhida, ou nula. */
    public String aura() {
        return isEnabled() && !aura.is("none") ? aura.get() : null;
    }

    public void setAura(String id) {
        if (aura.modes().contains(id)) {
            aura.set(id);
        }
    }

    /** Valor atual de uma categoria (cape, hat, wings, aura), mesmo "none". */
    public String selected(String category) {
        switch (category) {
            case "cape":
                return cape.get();
            case "hat":
                return hat.get();
            case "wings":
                return wings.get();
            default:
                return aura.get();
        }
    }

    public void setWings(String id) {
        if (wings.modes().contains(id)) {
            wings.set(id);
        }
    }
}
