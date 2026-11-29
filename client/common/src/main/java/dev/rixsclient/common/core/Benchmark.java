package dev.rixsclient.common.core;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import dev.rixsclient.common.event.Events;
import dev.rixsclient.common.game.Game;
import dev.rixsclient.common.i18n.Lang;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.function.LongSupplier;

/**
 * {@code /rixsbench} (só singleplayer): gira a câmera devagar por 60 segundos, mede o tempo de cada
 * quadro e mostra FPS médio, 1% low e 0,1% low. Salva em {@code config/rixsclient/bench/} para
 * comparar "antes e depois".
 */
public final class Benchmark {
    public static final String COMMAND = "/rixsbench";
    public static final long DURATION_MS = 60_000;
    private final Game game;
    private final Path dir;
    private final LongSupplier nanoClock;
    private final java.util.function.Supplier<Lang> lang;
    private final List<Long> frames = new ArrayList<>();
    private long startNanos = -1;
    private long lastFrame;
    private float startYaw;

    /** Resultado de uma rodada. */
    public static final class Result {
        public final double avgFps;
        public final double low1;
        public final double low01;
        public final double avgFrameMs;
        public final int frames;

        Result(double avgFps, double low1, double low01, double avgFrameMs, int frames) {
            this.avgFps = avgFps;
            this.low1 = low1;
            this.low01 = low01;
            this.avgFrameMs = avgFrameMs;
            this.frames = frames;
        }
    }

    public Benchmark(
            Game game, Path dir, LongSupplier nanoClock, java.util.function.Supplier<Lang> lang) {
        this.game = game;
        this.dir = dir;
        this.nanoClock = nanoClock;
        this.lang = lang;
    }

    public boolean running() {
        return startNanos >= 0;
    }

    /** Calcula as estatísticas a partir dos tempos de quadro (em nanossegundos). */
    public static Result compute(List<Long> frameNanos) {
        if (frameNanos.isEmpty()) {
            return new Result(0, 0, 0, 0, 0);
        }
        long[] sorted = new long[frameNanos.size()];
        long total = 0;
        for (int i = 0; i < sorted.length; i++) {
            sorted[i] = frameNanos.get(i);
            total += sorted[i];
        }
        Arrays.sort(sorted);
        double avgMs = total / 1e6 / sorted.length;
        return new Result(
                1000 / avgMs, lowFps(sorted, 0.01), lowFps(sorted, 0.001), avgMs, sorted.length);
    }

    /** FPS médio dos piores {@code fraction} quadros (os mais lentos). */
    private static double lowFps(long[] sortedAsc, double fraction) {
        int n = Math.max(1, (int) Math.ceil(sortedAsc.length * fraction));
        long sum = 0;
        for (int i = sortedAsc.length - n; i < sortedAsc.length; i++) {
            sum += sortedAsc[i];
        }
        return 1e9 / (sum / (double) n);
    }

    /** Trata o comando; devolve true se era o /rixsbench. */
    public boolean onChat(Events.ChatSend e) {
        if (!e.message.trim().equalsIgnoreCase(COMMAND)) {
            return false;
        }
        e.cancel();
        if (!game.singleplayer()) {
            game.chat(lang.get().t("bench.onlySingleplayer"));
        } else if (!running()) {
            frames.clear();
            startNanos = nanoClock.getAsLong();
            lastFrame = startNanos;
            startYaw = game.yaw();
            game.chat(lang.get().t("bench.started"));
        }
        return true;
    }

    /** Chamado a cada quadro desenhado. */
    public void onFrame() {
        if (!running()) {
            return;
        }
        long now = nanoClock.getAsLong();
        frames.add(now - lastFrame);
        lastFrame = now;
        long elapsedMs = (now - startNanos) / 1_000_000;
        game.setYaw(startYaw + elapsedMs * 360f / DURATION_MS);
        if (elapsedMs >= DURATION_MS) {
            finish();
        }
    }

    private void finish() {
        startNanos = -1;
        Result r = compute(frames.subList(Math.min(frames.size(), 20), frames.size()));
        String text =
                lang.get()
                        .t(
                                "bench.result",
                                "avg",
                                String.format(Locale.ROOT, "%.0f", r.avgFps),
                                "low1",
                                String.format(Locale.ROOT, "%.0f", r.low1),
                                "low01",
                                String.format(Locale.ROOT, "%.0f", r.low01),
                                "ms",
                                String.format(Locale.ROOT, "%.2f", r.avgFrameMs));
        game.chat(text);
        try {
            JsonObject o = new JsonObject();
            o.addProperty("avgFps", r.avgFps);
            o.addProperty("low1Fps", r.low1);
            o.addProperty("low01Fps", r.low01);
            o.addProperty("avgFrameMs", r.avgFrameMs);
            o.addProperty("frames", r.frames);
            Files.createDirectories(dir);
            String name =
                    new SimpleDateFormat("yyyy-MM-dd_HH-mm-ss", Locale.ROOT).format(new Date())
                            + ".json";
            Files.write(
                    dir.resolve(name),
                    new GsonBuilder()
                            .setPrettyPrinting()
                            .create()
                            .toJson(o)
                            .getBytes(StandardCharsets.UTF_8));
        } catch (Exception e) { // NOPMD: falha ao salvar não atrapalha o jogador
            game.log("WARN", "Não foi possível salvar o benchmark: " + e);
        }
    }
}
