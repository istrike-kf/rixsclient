package dev.rixsclient.mc189;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.rixsclient.common.core.RixsCore;
import dev.rixsclient.common.modules.QolModules;
import dev.rixsclient.common.ui.Button;
import dev.rixsclient.common.ui.Fx;
import dev.rixsclient.common.ui.Rx;
import dev.rixsclient.common.ui.TextField;
import dev.rixsclient.common.ui.Widget;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import javax.imageio.ImageIO;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.AddServerScreen;
import net.minecraft.client.gui.screen.ConfirmScreen;
import net.minecraft.client.gui.screen.ConnectScreen;
import net.minecraft.client.gui.screen.DirectConnectScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.network.MultiplayerServerListPinger;
import net.minecraft.client.network.ServerInfo;
import net.minecraft.client.option.ServerList;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.util.Identifier;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

/**
 * Servidores da Rixs, em tela cheia e com duas abas: "Em destaque" (os servidores de PvP mais
 * jogados, ordenados pelos jogadores online agora, com ping ao vivo) e "Meus servidores" (a lista
 * salva do Minecraft, com busca).
 */
public final class RixsServersScreen extends Screen {
    /** Abrir a lista clássica do Minecraft sem trocar por esta. */
    public static boolean vanillaOnce;

    private static final int ADD = 1;
    private static final int EDIT = 2;
    private static final int DIRECT = 3;
    private static final int DELETE = 4;
    private static final float ROW = 36;
    private static final float CARD_H = 62;
    private static final float GAP = 6;

    /** Servidor em destaque (do featured-servers.json). */
    private static final class Featured {
        final ServerInfo info;
        final String[] modes;
        final String region;
        final float[] anim = new float[2];

        Featured(String name, String address, String[] modes, String region) {
            this.info = new ServerInfo(name, address, false);
            this.modes = modes;
            this.region = region;
        }
    }

    private final Screen parent;
    private final RixsCore core;
    private final MultiplayerServerListPinger pinger = new MultiplayerServerListPinger();
    private final ExecutorService pool = Executors.newFixedThreadPool(6);
    private final Map<String, Identifier> icons = new HashMap<>();
    private final Map<String, String> iconData = new HashMap<>();
    private final List<Widget> widgets = new ArrayList<>();
    private final List<Featured> featured = new ArrayList<>();
    private final List<Featured> order = new ArrayList<>();
    private final float[] tabHover = new float[2];
    private final float[] tabX = new float[2];
    private final float[] tabW = new float[2];
    private final float[] scroll = new float[2];
    private final float[] scrollTarget = new float[2];
    private ServerList list;
    private ServerInfo pending;
    private int selected = -1;
    private int tab;
    private float tabSlide = -1;
    private TextField search;
    private long opened;
    private long changed;
    private long lastClick;
    private long lastSort;
    private long last = System.currentTimeMillis();
    private int pendingAction;

    public RixsServersScreen(Screen parent, RixsCore core) {
        this.parent = parent;
        this.core = core;
    }

    private String t(String k) {
        return core.lang().t(k);
    }

    // ---------------------------------------------------------------- geometria

    private float pad() {
        return Math.max(12, width * 0.04f);
    }

    private float contentW() {
        return width - pad() * 2;
    }

    private float tabsY() {
        return pad() + 32;
    }

    private float listTop() {
        return tabsY() + 22;
    }

    private float listBottom() {
        return height - pad() - 24;
    }

    private int cols() {
        return Math.max(1, (int) ((contentW() + GAP) / (165 + GAP)));
    }

    private float cardW() {
        int c = cols();
        return (contentW() - (c - 1) * GAP) / c;
    }

    // ---------------------------------------------------------------- vida da tela

    @Override
    public void init() {
        Keyboard.enableRepeatEvents(true);
        if (list == null) {
            list = new ServerList(client);
            list.loadFile();
            opened = System.currentTimeMillis();
            loadFeatured();
            pingAll();
        }
        widgets.clear();
        String q = search == null ? "" : search.text();
        search = new TextField(t("servers.search"), 40, s -> scrollTarget[tab] = 0);
        search.setText(q);
        search.bounds(width - pad() - 140, pad() + 2, 140, 16);
        widgets.add(search);
        float y = height - pad() - 16;
        float x = pad();
        float h = 16;
        if (tab == 0) {
            float bw = 84;
            widgets.add(
                    new Button(() -> t("servers.direct"), false, this::direct).bounds(x, y, bw, h));
            widgets.add(
                    new Button(() -> t("servers.refresh"), false, this::refresh)
                            .bounds(x + bw + 4, y, bw, h));
            widgets.add(
                    new Button(() -> t("menu.back"), true, () -> client.setScreen(parent))
                            .bounds(width - pad() - bw, y, bw, h));
        } else {
            float bw = (contentW() - 6 * 4) / 7f;
            Object[][] b = {
                {"servers.join", (Runnable) this::join, true},
                {"servers.direct", (Runnable) this::direct, false},
                {"servers.add", (Runnable) this::add, false},
                {"servers.edit", (Runnable) this::edit, false},
                {"servers.delete", (Runnable) this::delete, false},
                {"servers.refresh", (Runnable) this::refresh, false},
                {"menu.back", (Runnable) () -> client.setScreen(parent), false},
            };
            for (int i = 0; i < b.length; i++) {
                final String key = (String) b[i][0];
                widgets.add(
                        new Button(() -> t(key), (Boolean) b[i][2], (Runnable) b[i][1])
                                .bounds(x + i * (bw + 4), y, bw, h));
            }
        }
    }

    private void loadFeatured() {
        try (InputStream in =
                RixsServersScreen.class.getResourceAsStream(
                        "/assets/rixsclient/featured-servers.json")) {
            if (in == null) {
                return;
            }
            JsonObject root =
                    new JsonParser()
                            .parse(new InputStreamReader(in, StandardCharsets.UTF_8))
                            .getAsJsonObject();
            for (JsonElement e : root.getAsJsonArray("servers")) {
                JsonObject o = e.getAsJsonObject();
                JsonArray m = o.getAsJsonArray("modes");
                String[] modes = new String[m.size()];
                for (int i = 0; i < modes.length; i++) {
                    modes[i] = m.get(i).getAsString();
                }
                featured.add(
                        new Featured(
                                o.get("name").getAsString(),
                                o.get("address").getAsString(),
                                modes,
                                o.get("region").getAsString()));
            }
        } catch (Exception ignored) {
            // Sem a lista: a aba fica vazia.
        }
        order.addAll(featured);
    }

    private void pingAll() {
        for (Featured f : featured) {
            ping(f.info);
        }
        for (int i = 0; i < list.size(); i++) {
            ping(list.get(i));
        }
    }

    private void ping(ServerInfo info) {
        info.ping = -2;
        info.label = "";
        info.playerCountLabel = "";
        info.online = false;
        pool.submit(
                () -> {
                    try {
                        pinger.add(info);
                    } catch (Exception e) {
                        info.ping = -1;
                        info.label = "§c" + t("servers.offline");
                    }
                });
    }

    /** Jogadores online lidos do texto do ping ("§71234§8/§7200000"), ou -1. */
    static int players(ServerInfo s) {
        if (s.playerCountLabel == null) {
            return -1;
        }
        String plain = s.playerCountLabel.replaceAll("§.", "").trim();
        int slash = plain.indexOf('/');
        String n = (slash >= 0 ? plain.substring(0, slash) : plain).replaceAll("[^0-9]", "");
        try {
            return n.isEmpty() ? -1 : Integer.parseInt(n);
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    /** Reordena os destaques pelos jogadores online (no máximo uma vez por segundo). */
    private void sortFeatured(long now) {
        if (now - lastSort < 1000) {
            return;
        }
        lastSort = now;
        order.clear();
        order.addAll(featured);
        order.sort((a, b) -> Integer.compare(players(b.info), players(a.info)));
    }

    // ---------------------------------------------------------------- dados

    private List<Integer> visibleMine() {
        List<Integer> out = new ArrayList<>();
        String q = query();
        for (int i = 0; i < list.size(); i++) {
            ServerInfo s = list.get(i);
            if (q.isEmpty()
                    || s.name.toLowerCase(Locale.ROOT).contains(q)
                    || s.address.toLowerCase(Locale.ROOT).contains(q)) {
                out.add(i);
            }
        }
        return out;
    }

    private List<Featured> visibleFeatured() {
        List<Featured> out = new ArrayList<>();
        String q = query();
        for (Featured f : order) {
            if (q.isEmpty()
                    || f.info.name.toLowerCase(Locale.ROOT).contains(q)
                    || String.join(" ", f.modes).toLowerCase(Locale.ROOT).contains(q)) {
                out.add(f);
            }
        }
        return out;
    }

    private String query() {
        return search == null ? "" : search.text().trim().toLowerCase(Locale.ROOT);
    }

    private boolean saved(String address) {
        for (int i = 0; i < list.size(); i++) {
            if (list.get(i).address.equalsIgnoreCase(address)) {
                return true;
            }
        }
        return false;
    }

    private Identifier icon(ServerInfo s) {
        String data = s.getIcon();
        if (data == null) {
            return null;
        }
        if (data.equals(iconData.get(s.address))) {
            return icons.get(s.address);
        }
        Identifier id = null;
        try {
            BufferedImage img =
                    ImageIO.read(new ByteArrayInputStream(Base64.getDecoder().decode(data)));
            id =
                    client.getTextureManager()
                            .registerDynamicTexture(
                                    "rixsclient_server_"
                                            + Integer.toHexString(s.address.hashCode()),
                                    new NativeImageBackedTexture(img));
        } catch (Exception ignored) {
            // ícone inválido
        }
        iconData.put(s.address, data);
        icons.put(s.address, id);
        return id;
    }

    // ---------------------------------------------------------------- ações

    private ServerInfo current() {
        return selected >= 0 && selected < list.size() ? list.get(selected) : null;
    }

    private void join() {
        ServerInfo s = current();
        if (s != null) {
            connect(s);
        }
    }

    /** Entra no servidor; se estiver num mundo (veio da pausa), sai dele antes. */
    private void connect(ServerInfo s) {
        Screen back = this;
        if (client.world != null) {
            client.world.disconnect();
            client.connect(null);
            back =
                    new net.minecraft.client.gui.screen.multiplayer.MultiplayerScreen(
                            new net.minecraft.client.gui.screen.TitleScreen());
        }
        client.setScreen(new ConnectScreen(back, client, s));
    }

    private void saveFeatured(Featured f) {
        if (saved(f.info.address)) {
            return;
        }
        ServerInfo copy = new ServerInfo(f.info.name, f.info.address, false);
        list.add(copy);
        list.saveFile();
        ping(copy);
        Fx.toast(t("servers.saved"));
    }

    private void direct() {
        pending = new ServerInfo(t("servers.directName"), "", false);
        client.setScreen(new DirectConnectScreen(this, pending));
        pendingAction = DIRECT;
    }

    private void add() {
        pending = new ServerInfo(t("servers.newName"), "", false);
        pendingAction = ADD;
        client.setScreen(new AddServerScreen(this, pending));
    }

    private void edit() {
        ServerInfo s = current();
        if (s == null) {
            return;
        }
        pending = new ServerInfo(s.name, s.address, false);
        pending.copyFrom(s);
        pendingAction = EDIT;
        client.setScreen(new AddServerScreen(this, pending));
    }

    private void delete() {
        ServerInfo s = current();
        if (s == null) {
            return;
        }
        pendingAction = DELETE;
        client.setScreen(
                new ConfirmScreen(
                        this,
                        t("servers.deleteQuestion"),
                        "'" + s.name + "' " + t("servers.deleteWarning"),
                        t("servers.delete"),
                        t("common.cancel"),
                        DELETE));
    }

    private void refresh() {
        list.loadFile();
        selected = -1;
        lastSort = 0;
        pingAll();
    }

    private void setTab(int i) {
        if (tab != i) {
            tab = i;
            changed = System.currentTimeMillis();
            init();
        }
    }

    @Override
    public void confirmResult(boolean ok, int id) {
        int action = pendingAction;
        pendingAction = 0;
        if (ok) {
            if (action == ADD) {
                list.add(pending);
                list.saveFile();
                selected = list.size() - 1;
                ping(pending);
            } else if (action == EDIT && current() != null) {
                ServerInfo s = current();
                s.name = pending.name;
                s.address = pending.address;
                s.setResourcePackState(pending.getResourcePack());
                list.saveFile();
                ping(s);
            } else if (action == DELETE && current() != null) {
                list.remove(selected);
                list.saveFile();
                selected = -1;
            } else if (action == DIRECT) {
                connect(pending);
                return;
            }
        }
        client.setScreen(this);
    }

    // ---------------------------------------------------------------- desenho

    @Override
    public void render(int mouseX, int mouseY, float delta) {
        long now = System.currentTimeMillis();
        float dt = now - last;
        last = now;
        for (int i = 0; i < 2; i++) {
            scroll[i] = Fx.approach(scroll[i], scrollTarget[i], dt, 16);
        }
        McRenderer r = McRenderer.INSTANCE;
        Hooks.styledBackground(client.world != null, width, height);
        float p = Fx.easeOutCubic(Fx.progress(opened, 0, 350));
        r.fillRect(0, 0, width, height, Fx.fade(0xD80B0C10, p));
        Rx.stripes(r, 0, 0, width, height, 9, 1, Fx.fade(0x04FFFFFF, p));
        r.fillGradient(0, 0, width, 50, Fx.fade(0x60000000, p), 0);

        Rx.header(r, pad() + (1 - p) * -12, pad(), t("servers.title"), t("servers.subtitle"), p);
        drawTabs(r, mouseX, mouseY, dt, p);

        r.scissor(0, listTop() - 2, width, listBottom() - listTop() + 4);
        if (tab == 0) {
            sortFeatured(now);
            drawFeatured(r, mouseX, mouseY, dt, now);
        } else {
            drawMine(r, mouseX, mouseY, now);
        }
        r.endScissor();
        drawScrollbar(r);
        for (Widget wd : widgets) {
            wd.render(r, mouseX, mouseY);
        }
        Fx.renderToast(r, width);
    }

    private void drawTabs(McRenderer r, int mx, int my, float dt, float p) {
        String[] labels = {t("servers.featured"), t("servers.mine") + "  " + list.size()};
        float x = pad();
        float y = tabsY();
        for (int i = 0; i < 2; i++) {
            String label = labels[i].toUpperCase(Locale.ROOT);
            float w = Fx.spacedWidth(r, label, 7.5f, 1.8f) + 9;
            tabX[i] = x;
            tabW[i] = w;
            boolean hov = mx >= x && mx < x + w && my >= y - 4 && my < y + 14;
            tabHover[i] = Fx.approach(tabHover[i], hov ? 1 : 0, dt, 14);
            boolean sel = i == tab;
            r.drawSmooth(
                    String.valueOf(i + 1), x, y + 1, Fx.fade(sel ? Rx.RED : Rx.DIM, p), 5.5f, true);
            Fx.drawSpaced(
                    r,
                    label,
                    x + 7,
                    y,
                    Fx.fade(sel ? Rx.WHITE : Fx.mix(Rx.MUTED, 0xFFD8D9E0, tabHover[i]), p),
                    7.5f,
                    1.8f);
            x += w + 14;
        }
        float lineY = y + 13;
        r.fillRect(pad(), lineY, contentW(), 1, Fx.fade(Rx.LINE, p));
        tabSlide = tabSlide < 0 ? tabX[tab] : Fx.approach(tabSlide, tabX[tab], dt, 16);
        Rx.slanted(r, tabSlide, lineY - 1, tabW[tab], 3, Fx.fade(Rx.RED, p));
    }

    private void drawFeatured(McRenderer r, int mx, int my, float dt, long now) {
        List<Featured> vis = visibleFeatured();
        int c = cols();
        float cw = cardW();
        long start = Math.max(opened + 100, changed);
        boolean anyPlayers = false;
        for (Featured f : vis) {
            anyPlayers |= players(f.info) >= 0;
        }
        for (int i = 0; i < vis.size(); i++) {
            Featured f = vis.get(i);
            float x = pad() + (i % c) * (cw + GAP);
            float y = listTop() + (i / c) * (CARD_H + GAP) - scroll[0];
            if (y + CARD_H < listTop() - 4 || y > listBottom() + 4) {
                continue;
            }
            float appear = Fx.easeOutCubic(Fx.progress(start, (i % c + i / c) * 35L, 340));
            if (appear <= 0.001f) {
                continue;
            }
            boolean hov = inList(my) && mx >= x && mx < x + cw && my >= y && my < y + CARD_H;
            f.anim[0] = Fx.approach(f.anim[0], hov ? 1 : 0, dt, 16);
            float h = Fx.easeOutCubic(f.anim[0]);
            r.push();
            r.translate(0, (1 - appear) * 10);
            int rank = anyPlayers && players(f.info) >= 0 ? i + 1 : 0;
            drawFeaturedCard(r, f, x, y, cw, h, appear, rank, mx, my);
            r.pop();
        }
        if (vis.isEmpty()) {
            r.drawSmoothCentered(
                    t("servers.noMatch"), width / 2, listTop() + 40, Rx.MUTED, 7.5f, false);
        }
    }

    private void drawFeaturedCard(
            McRenderer r,
            Featured f,
            float x,
            float y,
            float w,
            float h,
            float a,
            int rank,
            int mx,
            int my) {
        ServerInfo s = f.info;
        float ch = 9;
        int corners = Rx.TL | Rx.BR;
        boolean top = rank == 1;
        Rx.chamfer(
                r,
                x,
                y,
                w,
                CARD_H,
                ch,
                corners,
                Fx.fade(Fx.mix(top ? 0xFF1A1016 : Rx.CELL, Rx.CELL_HOVER, h), a));
        if (top) {
            r.fillGradientH(x + 1, y + 1, w * 0.6f, CARD_H - 2, Fx.fade(0x22FF2E4D, a), 0);
        }
        Rx.chamferStroke(
                r,
                x,
                y,
                w,
                CARD_H,
                ch,
                corners,
                Fx.fade(Fx.mix(top ? 0xFF5A1A28 : Rx.LINE, Rx.RED, h), a));
        if (h > 0.01f || top) {
            r.fillPoly(
                    new float[] {x, y + ch, x + ch, y, x + ch + 3, y, x, y + ch + 3},
                    Fx.fade(Rx.RED, a * Math.max(h, top ? 1 : 0)));
        }
        // Ícone do servidor (vem do ping) ou monograma.
        float is = 30;
        float ix = x + 9;
        float iy = y + 9;
        Identifier ic = icon(s);
        if (ic != null) {
            client.getTextureManager().bindTexture(ic);
            r.drawImageBound(ix, iy, is, is);
        } else {
            Rx.chamfer(r, ix, iy, is, is, 7, corners, Fx.fade(0xFF22232B, a));
            String mono = s.name.substring(0, 1).toUpperCase(Locale.ROOT);
            r.drawSmoothCentered(mono, ix + is / 2, iy + 9, Fx.fade(Rx.WHITE, a), 12, true);
        }
        // Posição no ranking.
        if (rank > 0) {
            String rk = String.format(Locale.ROOT, "#%d", rank);
            float rw = r.smoothWidth(rk, 6, true) + 10;
            Rx.slanted(r, x + w - rw - 6, y + 7, rw, 10, Fx.fade(top ? Rx.RED : 0xFF2A2B33, a));
            r.drawSmooth(rk, x + w - rw - 1, y + 9, Fx.fade(Rx.WHITE, a), 6, true);
        }
        float tx = ix + is + 8;
        float maxW = w - (tx - x) - 40;
        r.drawSmooth(fitText(r, s.name, maxW, 9, true), tx, y + 9, Fx.fade(Rx.WHITE, a), 9, true);
        r.drawSmooth(
                fitText(r, s.address, maxW, 5.5f, false),
                tx,
                y + 21,
                Fx.fade(Rx.DIM, a),
                5.5f,
                false);
        // Modos e região.
        float cx = tx;
        for (int i = 0; i <= f.modes.length; i++) {
            boolean region = i == f.modes.length;
            String m = (region ? f.region : f.modes[i]).toUpperCase(Locale.ROOT);
            float mw = r.smoothWidth(m, 5f, true) + 9;
            if (cx + mw > x + w - 8) {
                break;
            }
            Rx.slanted(r, cx, y + 31, mw, 9, Fx.fade(region ? 0xFF3A1820 : 0xFF23242C, a));
            r.drawSmooth(
                    m, cx + 4.5f, y + 33, Fx.fade(region ? 0xFFFF8A9C : 0xFFB4B5BE, a), 5f, true);
            cx += mw + 2;
        }
        // Rodapé: jogadores e ping (no hover, o botão Jogar).
        float by = y + CARD_H - 15;
        int n = players(s);
        String pl =
                s.ping == -2
                        ? t("servers.pinging")
                        : n >= 0
                                ? t("servers.playing").replace("{n}", group(n))
                                : t("servers.offline");
        int dot = s.ping == -2 ? 0xFF8A8B96 : n >= 0 ? 0xFF3DDC84 : 0xFFFF6B6E;
        r.fillRect(x + 10, by + 4, 3, 3, Fx.fade(dot, a));
        r.drawSmooth(pl, x + 17, by + 2, Fx.fade(0xFFD8D9E0, a), 6, true);
        if (h > 0.02f) {
            String play = t("servers.play").toUpperCase(Locale.ROOT);
            float pw = Fx.spacedWidth(r, play, 6, 1.2f) + 20;
            float px = x + w - pw - 8 + (1 - h) * 8;
            Rx.slantedH(r, px, by - 1, pw, 12, Fx.fade(Rx.RED_DEEP, a * h), Fx.fade(Rx.RED, a * h));
            Fx.drawSpaced(r, play, px + 10, by + 2, Fx.fade(Rx.WHITE, a * h), 6, 1.2f);
            // Salvar nos meus servidores.
            if (!saved(s.address)) {
                float sx = x + w - 20;
                float sy = y + 22;
                boolean sh = mx >= sx && mx < sx + 12 && my >= sy && my < sy + 12;
                Rx.chamfer(r, sx, sy, 12, 12, 3, corners, Fx.fade(sh ? Rx.RED : 0xFF2A2B33, a * h));
                r.drawImage("ui/plus", sx + 2.5f, sy + 2.5f, 7, 7, Fx.fade(0xFFFFFFFF, a * h));
            }
        }
        if (h < 0.98f) {
            drawPing(r, s, x + w - 10, by, a * (1 - h));
        }
    }

    /** Barrinhas de sinal + ms, alinhadas pela direita em {@code right}. */
    private void drawPing(McRenderer r, ServerInfo s, float right, float y, float a) {
        if (s.ping < 0) {
            return;
        }
        int ms = (int) s.ping;
        int col = QolModules.PingTab.color(ms);
        int bars = ms < 80 ? 4 : ms < 150 ? 3 : ms < 250 ? 2 : 1;
        float bx = right - 13;
        for (int i = 0; i < 4; i++) {
            float bh = 3 + i * 2;
            r.fillRect(bx + i * 3.5f, y + 10 - bh, 2, bh, Fx.fade(i < bars ? col : 0xFF3A3B44, a));
        }
        String t = ms + " ms";
        float tw = r.smoothWidth(t, 6, true);
        r.drawSmooth(t, bx - tw - 4, y + 2, Fx.fade(col, a), 6, true);
    }

    private void drawMine(McRenderer r, int mx, int my, long now) {
        List<Integer> vis = visibleMine();
        float x = pad();
        float w = contentW();
        int corners = Rx.TL | Rx.BR;
        for (int k = 0; k < vis.size(); k++) {
            int i = vis.get(k);
            ServerInfo s = list.get(i);
            float ry = listTop() + k * ROW - scroll[1];
            if (ry + ROW < listTop() || ry > listBottom()) {
                continue;
            }
            boolean hov = inList(my) && mx >= x && mx < x + w && my >= ry && my < ry + ROW - 4;
            boolean sel = i == selected;
            float rh = ROW - 4;
            Rx.chamfer(
                    r, x, ry, w, rh, 7, corners, sel ? 0xFF1D1015 : hov ? Rx.CELL_HOVER : Rx.CELL);
            Rx.chamferStroke(
                    r, x, ry, w, rh, 7, corners, sel ? Rx.RED : hov ? 0xFF3A3B44 : 0xFF202128);
            if (sel) {
                Rx.slanted(r, x + 1, ry + 4, 2.5f, rh - 8, Rx.RED);
            }
            Identifier ic = icon(s);
            if (ic != null) {
                client.getTextureManager().bindTexture(ic);
                r.drawImageBound(x + 6, ry + 3, 26, 26);
            } else {
                Rx.chamfer(r, x + 6, ry + 3, 26, 26, 6, corners, 0xFF22232B);
                r.drawImage("ui/globe", x + 12, ry + 9, 14, 14, 0xFF6E6E78);
            }
            r.drawSmooth(s.name, x + 38, ry + 5, Rx.WHITE, 8, true);
            String motd =
                    s.ping == -2 ? "§7" + t("servers.pinging") : s.label == null ? "" : s.label;
            String[] lines = motd.split("\n");
            r.drawSmooth(
                    fitText(r, lines[0], w - 130, 6.5f, false),
                    x + 38,
                    ry + 16,
                    0xFFBFBFC8,
                    6.5f,
                    false);
            String players = s.playerCountLabel == null ? "" : s.playerCountLabel;
            float plw = r.smoothWidth(players, 6.5f, false);
            r.drawSmooth(players, x + w - 10 - plw, ry + 18, 0xFF8A8A95, 6.5f, false);
            drawPing(r, s, x + w - 8, ry + 3, 1);
        }
        if (vis.isEmpty()) {
            r.drawSmoothCentered(
                    list.size() == 0 ? t("servers.empty") : t("servers.noMatch"),
                    width / 2,
                    listTop() + 40,
                    Rx.MUTED,
                    7.5f,
                    false);
        }
    }

    private float maxScroll() {
        float content;
        if (tab == 0) {
            int rows = (visibleFeatured().size() + cols() - 1) / cols();
            content = rows * (CARD_H + GAP) - GAP;
        } else {
            content = visibleMine().size() * ROW;
        }
        return Math.max(0, content - (listBottom() - listTop()));
    }

    private void drawScrollbar(McRenderer r) {
        float max = maxScroll();
        scrollTarget[tab] = Math.max(0, Math.min(max, scrollTarget[tab]));
        if (max <= 0) {
            return;
        }
        float track = listBottom() - listTop();
        float bar = Math.max(20, track * track / (track + max));
        float by = listTop() + (track - bar) * (scroll[tab] / max);
        float sx = width - pad() / 2;
        r.fillRect(sx, listTop(), 1, track, 0x14FFFFFF);
        r.fillRect(sx - 0.5f, by, 2, bar, Rx.RED);
    }

    private boolean inList(int my) {
        return my >= listTop() && my <= listBottom();
    }

    private static String group(int n) {
        return String.format(Locale.ROOT, "%,d", n).replace(',', '.');
    }

    private static String fitText(McRenderer r, String s, float max, float size, boolean bold) {
        if (r.smoothWidth(s, size, bold) <= max) {
            return s;
        }
        String out = s;
        while (out.length() > 1 && r.smoothWidth(out + "…", size, bold) > max) {
            out = out.substring(0, out.length() - 1);
        }
        return out + "…";
    }

    // ---------------------------------------------------------------- entrada

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int button) {
        for (Widget wd : new ArrayList<>(widgets)) {
            if (wd.mouseClicked(mouseX, mouseY, button)) {
                return;
            }
        }
        search.focus(false);
        for (int i = 0; i < 2; i++) {
            if (mouseX >= tabX[i]
                    && mouseX < tabX[i] + tabW[i]
                    && mouseY >= tabsY() - 4
                    && mouseY < tabsY() + 14) {
                setTab(i);
                return;
            }
        }
        if (!inList(mouseY) || button != 0) {
            return;
        }
        if (tab == 0) {
            List<Featured> vis = visibleFeatured();
            int c = cols();
            float cw = cardW();
            for (int i = 0; i < vis.size(); i++) {
                float x = pad() + (i % c) * (cw + GAP);
                float y = listTop() + (i / c) * (CARD_H + GAP) - scroll[0];
                if (mouseX < x || mouseX >= x + cw || mouseY < y || mouseY >= y + CARD_H) {
                    continue;
                }
                Featured f = vis.get(i);
                float sx = x + cw - 20;
                float sy = y + 22;
                if (!saved(f.info.address)
                        && mouseX >= sx
                        && mouseX < sx + 12
                        && mouseY >= sy
                        && mouseY < sy + 12) {
                    saveFeatured(f);
                } else {
                    connect(f.info);
                }
                return;
            }
            return;
        }
        if (mouseX < pad() || mouseX > pad() + contentW()) {
            return;
        }
        List<Integer> vis = visibleMine();
        int k = (int) ((mouseY - listTop() + scroll[1]) / ROW);
        if (k >= 0 && k < vis.size()) {
            int i = vis.get(k);
            long now = System.currentTimeMillis();
            if (i == selected && now - lastClick < 350) {
                join();
            }
            selected = i;
            lastClick = now;
        }
    }

    @Override
    protected void keyPressed(char c, int key) {
        if (key == Keyboard.KEY_ESCAPE) {
            client.setScreen(parent);
            return;
        }
        if (key == Keyboard.KEY_TAB) {
            setTab(1 - tab);
            return;
        }
        if (key == Keyboard.KEY_RETURN && !search.focused() && tab == 1) {
            join();
            return;
        }
        if (!search.focused() && c >= ' ') {
            search.focus(true);
        }
        search.keyTyped(c, key);
    }

    @Override
    public void handleMouse() {
        super.handleMouse();
        int wheel = Mouse.getEventDWheel();
        if (wheel != 0) {
            scrollTarget[tab] -= Math.signum(wheel) * (tab == 0 ? CARD_H + GAP : ROW);
        }
    }

    @Override
    public void tick() {
        pinger.tick();
    }

    @Override
    public void removed() {
        Keyboard.enableRepeatEvents(false);
    }

    /** Ao sair de vez desta tela, para os pings. */
    public void close() {
        pinger.cancel();
        pool.shutdownNow();
    }

    @Override
    public boolean shouldPauseGame() {
        return false;
    }

    static MinecraftClient mc() {
        return MinecraftClient.getInstance();
    }
}
