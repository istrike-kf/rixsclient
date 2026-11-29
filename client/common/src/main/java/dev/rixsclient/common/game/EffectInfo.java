package dev.rixsclient.common.game;

/** Efeito de poção ativo. */
public final class EffectInfo {
    /** Nome já traduzido pelo jogo. */
    public final String name;

    /** 0 = nível I. */
    public final int amplifier;

    /** Ticks restantes (20 por segundo). */
    public final int durationTicks;

    /** Índice do ícone na textura de efeitos do jogo, ou -1. */
    public final int iconIndex;

    public EffectInfo(String name, int amplifier, int durationTicks, int iconIndex) {
        this.name = name;
        this.amplifier = amplifier;
        this.durationTicks = durationTicks;
        this.iconIndex = iconIndex;
    }

    /** Tempo no formato m:ss. */
    public String formattedTime() {
        int seconds = durationTicks / 20;
        return String.format("%d:%02d", seconds / 60, seconds % 60);
    }
}
