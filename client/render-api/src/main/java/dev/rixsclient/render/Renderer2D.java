package dev.rixsclient.render;

/**
 * Desenho 2D usado pela RixsUI e pelo HUD. Cada versão do Minecraft fornece a sua implementação; o
 * código comum só conhece esta interface.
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

    /** Altura de uma linha de texto. */
    float fontHeight();

    /** Guarda a transformação atual (posição e escala). */
    void push();

    /** Volta para a transformação guardada pelo último {@link #push()}. */
    void pop();

    void translate(float x, float y);

    void scale(float factor);

    /** Desenha o ícone de um item do jogo (16×16) a partir do objeto do jogo. */
    void drawItem(Object itemHandle, float x, float y);

    /** Desenha o ícone de um efeito de poção (18×18) pelo índice na textura do jogo. */
    void drawEffectIcon(int iconIndex, float x, float y);

    /** Desenha uma imagem do próprio client ({@code assets/rixsclient/textures/<id>.png}). */
    void drawImage(String id, float x, float y, float width, float height);

    /** Contorno de 1 pixel. */
    default void outlineRect(float x, float y, float width, float height, int argb) {
        fillRect(x, y, width, 1, argb);
        fillRect(x, y + height - 1, width, 1, argb);
        fillRect(x, y + 1, 1, height - 2, argb);
        fillRect(x + width - 1, y + 1, 1, height - 2, argb);
    }

    /** Texto centralizado em {@code centerX}. */
    default float drawCenteredText(String text, float centerX, float y, int argb, boolean shadow) {
        return drawText(text, centerX - textWidth(text) / 2f, y, argb, shadow);
    }

    /** Degradê vertical (cor de cima para a de baixo). */
    default void fillGradient(float x, float y, float width, float height, int top, int bottom) {
        fillRect(x, y, width, height, top);
    }

    /** Degradê horizontal (da esquerda para a direita). */
    default void fillGradientH(float x, float y, float width, float height, int left, int right) {
        fillRect(x, y, width, height, left);
    }

    /** Brilho suave e aditivo (luz), centrado em (cx, cy). */
    default void drawGlow(float cx, float cy, float radius, int argb) {}

    /** Imagem com cor e opacidade (ARGB multiplica a imagem). */
    default void drawImage(String id, float x, float y, float width, float height, int argb) {
        drawImage(id, x, y, width, height);
    }

    /** Só desenha dentro deste retângulo até {@link #endScissor()}. */
    default void scissor(float x, float y, float width, float height) {}

    default void endScissor() {}

    /**
     * Texto com a fonte suave da RixsUI (TTF). {@code size} é a altura das letras em px da GUI (a
     * fonte do Minecraft tem ~7). Sem fonte suave, usa a do jogo em escala.
     */
    default float drawSmooth(String text, float x, float y, int argb, float size, boolean bold) {
        push();
        translate(x, y);
        scale(size / 7f);
        float w = drawText(text, 0, 0, argb, false);
        pop();
        return w * size / 7f;
    }

    default float smoothWidth(String text, float size, boolean bold) {
        return textWidth(text) * size / 7f;
    }

    default float drawSmoothCentered(
            String text, float centerX, float y, int argb, float size, boolean bold) {
        return drawSmooth(text, centerX - smoothWidth(text, size, bold) / 2f, y, argb, size, bold);
    }

    /**
     * Sprite em 9 partes: os cantos ({@code srcCorner} px da textura) ficam com {@code corner} px
     * da GUI e o meio estica. Bom para cards, painéis e botões de qualquer tamanho.
     */
    default void drawNineSlice(
            String id,
            float x,
            float y,
            float width,
            float height,
            float srcCorner,
            float corner,
            int argb) {
        fillRoundedRect(x, y, width, height, corner, argb);
    }

    /** Só um pedaço da imagem (u/v de 0 a 1). */
    default void drawImageRegion(
            String id,
            float x,
            float y,
            float width,
            float height,
            float u0,
            float v0,
            float u1,
            float v1) {
        drawImage(id, x, y, width, height);
    }

    /**
     * Polígono convexo preenchido ({@code xy} = x0, y0, x1, y1...), com uma cor por vértice. Sem
     * suporte: preenche a caixa do polígono com a primeira cor.
     */
    default void fillPoly(float[] xy, int[] colors) {
        float x0 = Float.MAX_VALUE,
                y0 = Float.MAX_VALUE,
                x1 = -Float.MAX_VALUE,
                y1 = -Float.MAX_VALUE;
        for (int i = 0; i + 1 < xy.length; i += 2) {
            x0 = Math.min(x0, xy[i]);
            x1 = Math.max(x1, xy[i]);
            y0 = Math.min(y0, xy[i + 1]);
            y1 = Math.max(y1, xy[i + 1]);
        }
        if (x1 > x0 && y1 > y0) {
            fillRect(x0, y0, x1 - x0, y1 - y0, colors[0]);
        }
    }

    /** Polígono convexo de uma cor só. */
    default void fillPoly(float[] xy, int argb) {
        int[] c = new int[xy.length / 2];
        java.util.Arrays.fill(c, argb);
        fillPoly(xy, c);
    }
}
