package dev.rixsclient.common.core;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/** Contas offline salvas para trocar dentro do jogo (arquivo {@code offline-accounts.json}). */
public final class OfflineAccounts {
    /** Nick válido no Minecraft: 3 a 16 letras, números ou _. */
    public static final Pattern NICK = Pattern.compile("[A-Za-z0-9_]{3,16}");

    private static final int MAX = 20;
    private final Path file;
    private final List<String> nicks = new ArrayList<>();

    public OfflineAccounts(Path configDir) {
        this.file = configDir.resolve("offline-accounts.json");
        try {
            if (Files.isRegularFile(file)) {
                JsonArray a =
                        new JsonParser()
                                .parse(new String(Files.readAllBytes(file), StandardCharsets.UTF_8))
                                .getAsJsonArray();
                for (JsonElement e : a) {
                    String n = e.getAsString();
                    if (NICK.matcher(n).matches() && !nicks.contains(n)) {
                        nicks.add(n);
                    }
                }
            }
        } catch (Exception ignored) {
            // arquivo estranho: começa vazio
        }
    }

    public List<String> all() {
        return new ArrayList<>(nicks);
    }

    /** Adiciona (no topo). Devolve false se o nick for inválido. */
    public boolean add(String nick) {
        if (nick == null || !NICK.matcher(nick).matches()) {
            return false;
        }
        nicks.remove(nick);
        nicks.add(0, nick);
        while (nicks.size() > MAX) {
            nicks.remove(nicks.size() - 1);
        }
        save();
        return true;
    }

    public void remove(String nick) {
        if (nicks.remove(nick)) {
            save();
        }
    }

    private void save() {
        try {
            JsonArray a = new JsonArray();
            for (String n : nicks) {
                a.add(new com.google.gson.JsonPrimitive(n));
            }
            Files.createDirectories(file.getParent());
            Files.write(file, a.toString().getBytes(StandardCharsets.UTF_8));
        } catch (Exception ignored) {
            // sem disco: a lista vale só nesta sessão
        }
    }
}
