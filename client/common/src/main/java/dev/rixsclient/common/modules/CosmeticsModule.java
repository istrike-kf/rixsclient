package dev.rixsclient.common.modules;

import dev.rixsclient.common.module.Category;
import dev.rixsclient.common.module.Module;
import dev.rixsclient.common.setting.ModeSetting;

/**
 * Cosméticos locais e originais (capas do Rixs Client). Só aparecem na sua tela: os outros
 * jogadores não veem, porque o projeto não tem servidor próprio.
 */
public final class CosmeticsModule extends Module {
    public static final String[] CAPES = {"none", "rixs", "carbono", "brasa", "brasil"};
    private final ModeSetting cape = setting(new ModeSetting("cape", "rixs", CAPES));

    public CosmeticsModule(ModuleContext ctx) {
        super("cosmetics", Category.VISUAL, "shirt", true, false);
    }

    /** Capa escolhida, ou nulo para nenhuma. */
    public String cape() {
        return isEnabled() && !cape.is("none") ? cape.get() : null;
    }

    public void setCape(String id) {
        cape.set(id);
    }
}
