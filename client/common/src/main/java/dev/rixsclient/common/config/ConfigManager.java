package dev.rixsclient.common.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.rixsclient.common.hud.HudElement;
import dev.rixsclient.common.hud.HudPosition;
import dev.rixsclient.common.module.Module;
import dev.rixsclient.common.module.ModuleManager;
import dev.rixsclient.common.setting.Setting;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Collections;
import java.util.List;
import java.util.zip.DataFormatException;
import java.util.zip.Deflater;
import java.util.zip.Inflater;

/**
 * Configurações em {@code config/rixsclient/}:
 *
 * <ul>
 *   <li>{@code config.json}: perfil ativo;
 *   <li>{@code profiles/<nome>.json}: módulos ligados, configurações e posições do HUD;
 *   <li>{@code backups/}: as 5 últimas versões de cada perfil.
 * </ul>
 *
 * Toda gravação é atômica. Perfis podem ser exportados como código de texto para colar no Discord.
 */
public final class ConfigManager {
    public static final int SCHEMA_VERSION = 1;
    public static final String CODE_PREFIX = "RIXS1:";
    public static final String DEFAULT_PROFILE = "PvP";
    private static final int MAX_BACKUPS = 5;
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private final Path dir;
    private final ModuleManager modules;
    private String activeProfile = DEFAULT_PROFILE;
    private long backupCounter;

    public ConfigManager(Path dir, ModuleManager modules) {
        this.dir = dir;
        this.modules = modules;
    }

    public String activeProfile() {
        return activeProfile;
    }

    private Path profileFile(String name) {
        return dir.resolve("profiles").resolve(safeName(name) + ".json");
    }

    /**
     * Nome de perfil seguro para arquivo em qualquer sistema: sem acentos (em alguns PCs o nome de
     * arquivo não aceita UTF-8) e só letras, números, espaço, _ e -.
     */
    public static String safeName(String name) {
        String plain =
                name == null
                        ? ""
                        : java.text.Normalizer.normalize(name.trim(), java.text.Normalizer.Form.NFD)
                                .replaceAll("\\p{M}", "");
        String s = plain.replaceAll("[^A-Za-z0-9 _-]", "").trim();
        if (s.isEmpty()) {
            return DEFAULT_PROFILE;
        }
        return s.length() > 32 ? s.substring(0, 32) : s;
    }

    /** Estado atual de todos os módulos como JSON. */
    public JsonObject snapshot() {
        JsonObject root = new JsonObject();
        root.addProperty("schemaVersion", SCHEMA_VERSION);
        JsonObject mods = new JsonObject();
        for (Module m : modules.all()) {
            JsonObject o = new JsonObject();
            o.addProperty("enabled", m.isEnabled());
            o.add("toggleKey", m.toggleKey().toJson());
            JsonObject settings = new JsonObject();
            for (Setting<?> s : m.settings()) {
                settings.add(s.id(), s.toJson());
            }
            o.add("settings", settings);
            JsonObject hud = new JsonObject();
            for (HudElement h : m.hudElements()) {
                hud.add(h.id(), h.position().toJson());
            }
            o.add("hud", hud);
            mods.add(m.id(), o);
        }
        root.add("modules", mods);
        return root;
    }

    /** Aplica um JSON de perfil. Módulos e campos ausentes voltam ao padrão. */
    public void apply(JsonObject root) {
        JsonObject migrated = migrate(root);
        JsonObject mods =
                migrated.has("modules") && migrated.get("modules").isJsonObject()
                        ? migrated.getAsJsonObject("modules")
                        : new JsonObject();
        for (Module m : modules.all()) {
            JsonElement e = mods.get(m.id());
            JsonObject o = e != null && e.isJsonObject() ? e.getAsJsonObject() : null;
            m.toggleKey().fromJson(o == null ? null : o.get("toggleKey"));
            JsonObject settings =
                    o != null && o.has("settings") && o.get("settings").isJsonObject()
                            ? o.getAsJsonObject("settings")
                            : new JsonObject();
            for (Setting<?> s : m.settings()) {
                s.fromJson(settings.get(s.id()));
            }
            JsonObject hud =
                    o != null && o.has("hud") && o.get("hud").isJsonObject()
                            ? o.getAsJsonObject("hud")
                            : new JsonObject();
            for (HudElement h : m.hudElements()) {
                JsonElement p = hud.get(h.id());
                HudPosition pos =
                        p != null && p.isJsonObject()
                                ? HudPosition.fromJson(p.getAsJsonObject(), h.defaultPosition())
                                : h.defaultPosition().copy();
                HudPosition target = h.position();
                target.anchor = pos.anchor;
                target.offsetX = pos.offsetX;
                target.offsetY = pos.offsetY;
                target.scale = pos.scale;
            }
            boolean enabled =
                    o != null && o.has("enabled")
                            ? o.get("enabled").getAsBoolean()
                            : m.enabledByDefault();
            m.setEnabled(enabled);
        }
    }

    /** Migrações de formato (v0 → v1 ...). Hoje só existe a v1. */
    static JsonObject migrate(JsonObject root) {
        int version = root.has("schemaVersion") ? root.get("schemaVersion").getAsInt() : 0;
        if (version > SCHEMA_VERSION) {
            throw new IllegalArgumentException("config de uma versão mais nova do Rixs Client");
        }
        if (version < 1) {
            root.addProperty("schemaVersion", 1);
        }
        return root;
    }

    /** Carrega o perfil ativo (ou cria o padrão). */
    public void load() throws IOException {
        Path cfg = dir.resolve("config.json");
        if (Files.isRegularFile(cfg)) {
            JsonObject c = parse(new String(Files.readAllBytes(cfg), StandardCharsets.UTF_8));
            if (c.has("activeProfile")) {
                activeProfile = safeName(c.get("activeProfile").getAsString());
            }
        }
        loadProfile();
    }

    /** Carrega o arquivo do perfil ativo, com o backup como reserva. */
    private void loadProfile() throws IOException {
        Path file = profileFile(activeProfile);
        if (Files.isRegularFile(file)) {
            try {
                apply(parse(new String(Files.readAllBytes(file), StandardCharsets.UTF_8)));
                return;
            } catch (RuntimeException e) {
                // Arquivo corrompido: tenta o backup mais recente.
                for (Path backup : backups(activeProfile)) {
                    try {
                        apply(
                                parse(
                                        new String(
                                                Files.readAllBytes(backup),
                                                StandardCharsets.UTF_8)));
                        return;
                    } catch (RuntimeException ignored) {
                        // tenta o próximo
                    }
                }
            }
        }
        apply(new JsonObject());
    }

    /** Grava o perfil ativo, guardando um backup do anterior. */
    public void save() throws IOException {
        Path file = profileFile(activeProfile);
        if (Files.isRegularFile(file)) {
            Path backups = dir.resolve("backups");
            Files.createDirectories(backups);
            String stamp =
                    String.format(
                            "%013d-%04d", System.currentTimeMillis(), backupCounter++ % 10000);
            Files.copy(
                    file,
                    backups.resolve(safeName(activeProfile) + "-" + stamp + ".json"),
                    StandardCopyOption.REPLACE_EXISTING);
            List<Path> list = backups(activeProfile);
            for (int i = MAX_BACKUPS; i < list.size(); i++) {
                Files.deleteIfExists(list.get(i));
            }
        }
        writeAtomic(file, GSON.toJson(snapshot()));
        JsonObject c = new JsonObject();
        c.addProperty("schemaVersion", SCHEMA_VERSION);
        c.addProperty("activeProfile", activeProfile);
        writeAtomic(dir.resolve("config.json"), GSON.toJson(c));
    }

    /** Backups de um perfil, do mais novo para o mais velho. */
    public List<Path> backups(String profile) throws IOException {
        Path backups = dir.resolve("backups");
        List<Path> out = new ArrayList<>();
        if (!Files.isDirectory(backups)) {
            return out;
        }
        try (DirectoryStream<Path> s =
                Files.newDirectoryStream(backups, safeName(profile) + "-*.json")) {
            for (Path p : s) {
                out.add(p);
            }
        }
        Collections.sort(out, Collections.reverseOrder());
        return out;
    }

    public List<String> profiles() throws IOException {
        List<String> out = new ArrayList<>();
        Path p = dir.resolve("profiles");
        if (Files.isDirectory(p)) {
            try (DirectoryStream<Path> s = Files.newDirectoryStream(p, "*.json")) {
                for (Path f : s) {
                    String n = f.getFileName().toString();
                    out.add(n.substring(0, n.length() - 5));
                }
            }
        }
        if (!out.contains(activeProfile)) {
            out.add(activeProfile);
        }
        Collections.sort(out);
        return out;
    }

    /** Salva o perfil atual e troca para outro (criado a partir do atual se não existir). */
    public void switchProfile(String name) throws IOException {
        save();
        activeProfile = safeName(name);
        if (Files.isRegularFile(profileFile(activeProfile))) {
            loadProfile();
        }
        save();
    }

    /** Código de texto do perfil atual ({@code RIXS1:} + JSON comprimido em Base64). */
    public String exportCode() {
        byte[] json = GSON.toJson(snapshot()).getBytes(StandardCharsets.UTF_8);
        Deflater d = new Deflater(Deflater.BEST_COMPRESSION);
        d.setInput(json);
        d.finish();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[1024];
        while (!d.finished()) {
            out.write(buf, 0, d.deflate(buf));
        }
        d.end();
        return CODE_PREFIX
                + Base64.getUrlEncoder().withoutPadding().encodeToString(out.toByteArray());
    }

    /**
     * Aplica um código exportado. Lança {@link IllegalArgumentException} se o código for inválido.
     */
    public void importCode(String code) {
        String c = code == null ? "" : code.trim();
        if (!c.startsWith(CODE_PREFIX)) {
            throw new IllegalArgumentException("código inválido");
        }
        try {
            byte[] data = Base64.getUrlDecoder().decode(c.substring(CODE_PREFIX.length()));
            Inflater inf = new Inflater();
            inf.setInput(data);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[1024];
            while (!inf.finished()) {
                int n = inf.inflate(buf);
                if (n == 0 && (inf.needsInput() || inf.needsDictionary())) {
                    break;
                }
                out.write(buf, 0, n);
                if (out.size() > 1_000_000) {
                    throw new IllegalArgumentException("código grande demais");
                }
            }
            inf.end();
            apply(parse(new String(out.toByteArray(), StandardCharsets.UTF_8)));
        } catch (DataFormatException | RuntimeException e) {
            throw new IllegalArgumentException("código inválido", e);
        }
    }

    private static JsonObject parse(String text) {
        JsonElement e = new JsonParser().parse(text);
        if (!e.isJsonObject()) {
            throw new IllegalArgumentException("JSON não é um objeto");
        }
        return e.getAsJsonObject();
    }

    private static void writeAtomic(Path file, String text) throws IOException {
        Files.createDirectories(file.getParent());
        Path tmp = file.resolveSibling(file.getFileName() + ".tmp");
        Files.write(tmp, text.getBytes(StandardCharsets.UTF_8));
        try {
            Files.move(
                    tmp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException e) {
            Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING);
        }
    }
}
