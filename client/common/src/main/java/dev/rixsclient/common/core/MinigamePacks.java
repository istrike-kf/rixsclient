package dev.rixsclient.common.core;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

/**
 * Pacotes de padrões de chat por servidor ({@code shared/minigame-packs}). Servem para contar
 * kills, finais e camas e para saber quando a partida acabou (Auto GG). Só leem o chat.
 */
public final class MinigamePacks {
    /** O que uma mensagem significa para você. */
    public enum Kind {
        KILL,
        FINAL_KILL,
        BED,
        DEATH,
        GAME_END,
        NONE
    }

    /** Um pacote: hosts e padrões (com {nick}). */
    public static final class Pack {
        public final String id;
        final List<String> hosts;
        final String gameEnd;
        final String kill;
        final String finalKill;
        final String bed;
        final String death;

        Pack(JsonObject o) {
            id = o.get("id").getAsString();
            hosts = new ArrayList<>();
            for (JsonElement h : o.getAsJsonArray("hosts")) {
                hosts.add(h.getAsString().toLowerCase(Locale.ROOT));
            }
            gameEnd = str(o, "gameEnd");
            kill = str(o, "kill");
            finalKill = str(o, "finalKill");
            bed = str(o, "bedDestroyed");
            death = str(o, "death");
        }

        private static String str(JsonObject o, String k) {
            return o.has(k) ? o.get(k).getAsString() : null;
        }

        private static boolean find(String regex, String nick, String text) {
            if (regex == null) {
                return false;
            }
            try {
                String r = regex.replace("{nick}", Pattern.quote(nick));
                Matcher m = Pattern.compile(r).matcher(text);
                return m.find();
            } catch (PatternSyntaxException e) {
                return false;
            }
        }

        /** Classifica uma mensagem do chat. */
        public Kind classify(String text, String nick) {
            if (text == null || nick == null || nick.isEmpty()) {
                return Kind.NONE;
            }
            if (find(kill, nick, text)) {
                return find(finalKill, nick, text) ? Kind.FINAL_KILL : Kind.KILL;
            }
            if (find(bed, nick, text)) {
                return Kind.BED;
            }
            if (find(death, nick, text)) {
                return Kind.DEATH;
            }
            if (find(gameEnd, nick, text)) {
                return Kind.GAME_END;
            }
            return Kind.NONE;
        }
    }

    private final List<Pack> packs;

    MinigamePacks(List<Pack> packs) {
        this.packs = packs;
    }

    public static MinigamePacks parse(String json) {
        List<Pack> out = new ArrayList<>();
        JsonObject root = new JsonParser().parse(json).getAsJsonObject();
        for (JsonElement e : root.getAsJsonArray("packs")) {
            try {
                out.add(new Pack(e.getAsJsonObject()));
            } catch (RuntimeException ignored) {
                // pacote malformado: pula
            }
        }
        return new MinigamePacks(out);
    }

    public static MinigamePacks bundled() {
        try (InputStream in =
                MinigamePacks.class.getResourceAsStream("/assets/rixsclient/minigame-packs.json")) {
            if (in == null) {
                return new MinigamePacks(new ArrayList<Pack>());
            }
            ByteArrayOutputStream buf = new ByteArrayOutputStream();
            byte[] b = new byte[4096];
            int n;
            while ((n = in.read(b)) > 0) {
                buf.write(b, 0, n);
            }
            return parse(new String(buf.toByteArray(), StandardCharsets.UTF_8));
        } catch (Exception e) {
            return new MinigamePacks(new ArrayList<Pack>());
        }
    }

    /** Pacote do servidor (ou o genérico). Nulo se não houver nenhum. */
    public Pack forServer(String address) {
        Pack generic = null;
        String h = address == null ? null : ServerRules.host(address);
        for (Pack p : packs) {
            if ("generic".equals(p.id)) {
                generic = p;
            }
            if (h == null) {
                continue;
            }
            for (String pattern : p.hosts) {
                boolean match =
                        pattern.startsWith("*.")
                                ? h.equals(pattern.substring(2))
                                        || h.endsWith("." + pattern.substring(2))
                                : h.equals(pattern);
                if (match) {
                    return p;
                }
            }
        }
        return generic;
    }
}
