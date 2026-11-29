package dev.rixsclient.common.i18n;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Traduções do client. São os mesmos arquivos de {@code shared/i18n} do launcher, empacotados em
 * {@code assets/rixsclient/lang/}. Segue o idioma do jogo; pt-BR é o padrão.
 */
public final class Lang {
    private static final String[] LOCALES = {"pt-BR", "en-US", "es-ES"};
    private final Map<String, String> current;
    private final Map<String, String> fallback;
    private final String locale;

    private Lang(String locale, Map<String, String> current, Map<String, String> fallback) {
        this.locale = locale;
        this.current = current;
        this.fallback = fallback;
    }

    /**
     * Converte o idioma do Minecraft ({@code pt_BR}, {@code en_US}, {@code es_MX}) para os nossos.
     */
    public static String fromGameLanguage(String gameLanguage) {
        String l = gameLanguage == null ? "" : gameLanguage.toLowerCase(Locale.ROOT);
        if (l.startsWith("en")) {
            return "en-US";
        }
        if (l.startsWith("es")) {
            return "es-ES";
        }
        return "pt-BR";
    }

    public static Lang load(String locale) {
        String chosen = "pt-BR";
        for (String l : LOCALES) {
            if (l.equals(locale)) {
                chosen = l;
            }
        }
        return new Lang(chosen, read(chosen), read("pt-BR"));
    }

    /** Para testes e para a UI sem arquivos. */
    public static Lang of(Map<String, String> entries) {
        return new Lang("pt-BR", new HashMap<>(entries), new HashMap<>(entries));
    }

    private static Map<String, String> read(String locale) {
        Map<String, String> out = new HashMap<>();
        try (InputStream in =
                Lang.class.getResourceAsStream("/assets/rixsclient/lang/" + locale + ".json")) {
            if (in == null) {
                return out;
            }
            JsonObject o =
                    new JsonParser()
                            .parse(new InputStreamReader(in, StandardCharsets.UTF_8))
                            .getAsJsonObject();
            for (Map.Entry<String, JsonElement> e : o.entrySet()) {
                out.put(e.getKey(), e.getValue().getAsString());
            }
        } catch (Exception e) { // NOPMD: sem tradução, mostramos as chaves
            return out;
        }
        return out;
    }

    public String locale() {
        return locale;
    }

    /** Traduz trocando {@code {nome}} pelos pares em {@code args} (nome, valor, nome, valor...). */
    public String t(String key, Object... args) {
        String text = current.get(key);
        if (text == null) {
            text = fallback.get(key);
        }
        if (text == null) {
            text = key;
        }
        for (int i = 0; i + 1 < args.length; i += 2) {
            text = text.replace("{" + args[i] + "}", String.valueOf(args[i + 1]));
        }
        return text;
    }

    /** Existe tradução para a chave? */
    public boolean has(String key) {
        return current.containsKey(key) || fallback.containsKey(key);
    }
}
