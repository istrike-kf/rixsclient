package dev.rixsclient.common.hud;

/** Estilo global dos textos do HUD (cor, fundo, sombra, cantos). */
public interface HudStyle {
    int textColor(long timeMillis, float x);

    boolean background();

    int backgroundColor();

    boolean shadow();

    boolean rounded();

    HudStyle DEFAULT =
            new HudStyle() {
                @Override
                public int textColor(long timeMillis, float x) {
                    return 0xFFFFFFFF;
                }

                @Override
                public boolean background() {
                    return true;
                }

                @Override
                public int backgroundColor() {
                    return 0x80000000;
                }

                @Override
                public boolean shadow() {
                    return true;
                }

                @Override
                public boolean rounded() {
                    return true;
                }
            };
}
