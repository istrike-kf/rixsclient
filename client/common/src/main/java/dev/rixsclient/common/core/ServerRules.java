package dev.rixsclient.common.core;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Regras por servidor (regra 2 do projeto): módulos que um servidor proíbe ficam desligados
 * enquanto o jogador estiver nele. A lista vem de {@code shared/server-rules/server-rules.json}.
 */
public final class ServerRules {
    /** Uma regra: hosts e módulos desligados. */
    public static final class Rule {
        public final String name;
        public final List<String> hosts;
        public final List<String> disabledModules;

        Rule(String name, List<String> hosts, List<String> disabledModules) {
            this.name = name;
            this.hosts = hosts;
            this.disabledModules = disabledModules;
        }
    }

    private final List<Rule> rules;

    public ServerRules(List<Rule> rules) {
        this.rules = rules;
    }

    /** Lê o JSON das regras. Regras com erro são ignoradas. */
    public static ServerRules parse(String json) {
        List<Rule> out = new ArrayList<>();
        JsonObject root = new JsonParser().parse(json).getAsJsonObject();
        for (JsonElement e : root.getAsJsonArray("servers")) {
            try {
                JsonObject o = e.getAsJsonObject();
                List<String> hosts = new ArrayList<>();
                for (JsonElement h : o.getAsJsonArray("hosts")) {
                    hosts.add(h.getAsString().toLowerCase(Locale.ROOT));
                }
                List<String> mods = new ArrayList<>();
                for (JsonElement m : o.getAsJsonArray("disabledModules")) {
                    mods.add(m.getAsString());
                }
                out.add(new Rule(o.get("name").getAsString(), hosts, mods));
            } catch (RuntimeException ignored) {
                // regra malformada: pula
            }
        }
        return new ServerRules(out);
    }

    /** Lê as regras empacotadas no mod. */
    public static ServerRules bundled() {
        try (InputStream in =
                ServerRules.class.getResourceAsStream("/assets/rixsclient/server-rules.json")) {
            if (in == null) {
                return new ServerRules(Collections.<Rule>emptyList());
            }
            java.io.ByteArrayOutputStream buf = new java.io.ByteArrayOutputStream();
            byte[] b = new byte[4096];
            int n;
            while ((n = in.read(b)) > 0) {
                buf.write(b, 0, n);
            }
            return parse(new String(buf.toByteArray(), StandardCharsets.UTF_8));
        } catch (Exception e) {
            return new ServerRules(Collections.<Rule>emptyList());
        }
    }

    /** Endereço sem porta, em minúsculas. */
    static String host(String address) {
        String a = address.trim().toLowerCase(Locale.ROOT);
        int colon = a.lastIndexOf(':');
        if (colon > 0 && a.indexOf(':') == colon) {
            a = a.substring(0, colon);
        }
        return a.endsWith(".") ? a.substring(0, a.length() - 1) : a;
    }

    /**
     * Regra para um endereço (curinga {@code *.exemplo.com} vale para subdomínios e o próprio
     * domínio).
     */
    public Rule match(String address) {
        if (address == null) {
            return null;
        }
        String h = host(address);
        for (Rule r : rules) {
            for (String pattern : r.hosts) {
                if (pattern.startsWith("*.")) {
                    String base = pattern.substring(2);
                    if (h.equals(base) || h.endsWith("." + base)) {
                        return r;
                    }
                } else if (h.equals(pattern)) {
                    return r;
                }
            }
        }
        return null;
    }
}
