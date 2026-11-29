package dev.rixsclient.render;

/**
 * Desenho 2D usado pela RixsUI. Cada versão do Minecraft fornece a sua implementação; o código
 * comum só conhece esta interface.
 *
 * <p>Cores são inteiros ARGB ({@code 0xAARRGGBB}) e coordenadas são pixels escalados da GUI.
 */
public interface Renderer2D {
    /** Preenche um retângulo. */
    void fillRect(float x, float y, float width, float height, int argb);

    /** Preenche um retângulo com cantos arredondados. */
    void fillRoundedRect(float x, float y, float width, float height, float radius, int argb);

    /** Desenha texto e devolve a largura desenhada. */
    float drawText(String text, float x, float y, int argb, boolean shadow);

    /** Largura que o texto ocuparia, sem desenhar. */
    float textWidth(String text);
}
