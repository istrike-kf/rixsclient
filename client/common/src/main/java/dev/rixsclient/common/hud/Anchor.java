package dev.rixsclient.common.hud;

/**
 * Canto (ou centro) da tela a que um elemento fica preso. Ao mudar a resolução, ele não sai do
 * lugar.
 */
public enum Anchor {
    TOP_LEFT(0, 0),
    TOP_CENTER(1, 0),
    TOP_RIGHT(2, 0),
    MIDDLE_LEFT(0, 1),
    CENTER(1, 1),
    MIDDLE_RIGHT(2, 1),
    BOTTOM_LEFT(0, 2),
    BOTTOM_CENTER(1, 2),
    BOTTOM_RIGHT(2, 2);

    /** 0 = esquerda/topo, 1 = centro, 2 = direita/baixo. */
    public final int col;

    public final int row;

    Anchor(int col, int row) {
        this.col = col;
        this.row = row;
    }

    /** Âncora mais próxima do centro de um elemento (para o editor escolher sozinho). */
    public static Anchor nearest(double centerX, double centerY, double width, double height) {
        int col = centerX < width / 3 ? 0 : centerX > width * 2 / 3 ? 2 : 1;
        int row = centerY < height / 3 ? 0 : centerY > height * 2 / 3 ? 2 : 1;
        for (Anchor a : values()) {
            if (a.col == col && a.row == row) {
                return a;
            }
        }
        return TOP_LEFT;
    }
}
