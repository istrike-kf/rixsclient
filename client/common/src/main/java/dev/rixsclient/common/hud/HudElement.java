package dev.rixsclient.common.hud;

import dev.rixsclient.render.Renderer2D;

/** Algo que um módulo desenha no HUD e que o editor deixa mover e redimensionar. */
public interface HudElement {
    /** Id único (normalmente o id do módulo). */
    String id();

    HudPosition position();

    /** Posição de fábrica (para o botão "resetar posição"). */
    HudPosition defaultPosition();

    /** Largura e altura sem escala, para o conteúdo atual (ou de exemplo no editor). */
    double width(Renderer2D r);

    double height(Renderer2D r);

    /** Desenha a partir de (0, 0); a escala e a posição já foram aplicadas por quem chama. */
    void render(Renderer2D r, boolean editing);

    /**
     * Se o elemento deve aparecer agora (ex.: Potion Status sem efeitos fica escondido fora do
     * editor).
     */
    default boolean visible() {
        return true;
    }
}
