package dev.rixsclient.mc189;

import dev.rixsclient.common.core.RixsCore;
import dev.rixsclient.common.ui.Button;
import dev.rixsclient.common.ui.Fx;
import dev.rixsclient.common.ui.TextField;
import dev.rixsclient.common.ui.Widget;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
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

/** Lista de servidores do Rixs: busca, cards com ícone, MOTD, ping e jogadores. */
public final class RixsServersScreen extends Screen {
    /** Abrir a lista clássica do Minecraft sem trocar por esta. */
    public static boolean vanillaOnce;

    private static final int ADD = 1;
    private static final int EDIT = 2;
    private static final int DIRECT = 3;
    private static final int DELETE = 4;
    private static final float ROW = 38;

    private final Screen parent;
    private final RixsCore core;
    private final MultiplayerServerListPinger pinger = new MultiplayerServerListPinger();
    private final ExecutorService pool = Executors.newFixedThreadPool(4);
    private final Map<String, Identifier> icons = new HashMap<>();
    private final Map<String, String> iconData = new HashMap<>();
    private final List<Widget> widgets = new ArrayList<>();
    private ServerList list;
    private ServerInfo pending;
    private int selected = -1;
    private TextField search;
    private float scroll;
    private float scrollTarget;
    private long opened;
    private long lastClick;
    private long last = System.currentTimeMillis();

    public RixsServersScreen(Screen parent, RixsCore core) {
        this.parent = parent;
        this.core = core;
    }

    private String t(String k) {
        return core.lang().t(k);
    }

    // ---------------------------------------------------------------- geometria

    private float pw() {
        return Math.min(width - 16, 380);
    }

    private float px() {
        return (width - pw()) / 2;
    }

    private float py() {
        return 10;
    }

    private float ph() {
        return height - 20;
    }

    private float listTop() {
        return py() + 44;
    }

    private float listBottom() {
        return py() + ph() - 54;
    }

    @Override
    public void init() {
        Keyboard.enableRepeatEvents(true);
        if (list == null) {
            list = new ServerList(client);
            list.loadFile();
            opened = System.currentTimeMillis();
            pingAll();
        }
        widgets.clear();
        String q = search == null ? "" : search.text();
        search = new TextField(t("servers.search"), 40, s -> scrollTarget = 0);
        search.setText(q);
        search.bounds(px() + pw() - 150, py() + 12, 140, 18);
        widgets.add(search);
        float bw = (pw() - 20 - 8) / 3f;
        float y1 = listBottom() + 8;
        float y2 = y1 + 22;
        float x = px() + 10;
        widgets.add(new Button(() -> t("servers.join"), true, this::join).bounds(x, y1, bw, 18));
        widgets.add(
                new Button(() -> t("servers.direct"), false, this::direct)
                        .bounds(x + bw + 4, y1, bw, 18));
        widgets.add(
                new Button(() -> t("servers.add"), false, this::add)
                        .bounds(x + (bw + 4) * 2, y1, bw, 18));
        float sw = (pw() - 20 - 12) / 4f;
        widgets.add(new Button(() -> t("servers.edit"), false, this::edit).bounds(x, y2, sw, 18));
        widgets.add(
                new Button(() -> t("servers.delete"), false, this::delete)
                        .bounds(x + sw + 4, y2, sw, 18));
        widgets.add(
                new Button(() -> t("servers.refresh"), false, this::refresh)
                        .bounds(x + (sw + 4) * 2, y2, sw, 18));
        widgets.add(
                new Button(() -> t("menu.back"), false, () -> client.setScreen(parent))
                        .bounds(x + (sw + 4) * 3, y2, sw, 18));
    }

    private void pingAll() {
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

    // ---------------------------------------------------------------- dados

    private List<Integer> visible() {
        List<Integer> out = new ArrayList<>();
        String q = search == null ? "" : search.text().trim().toLowerCase(Locale.ROOT);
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
        pingAll();
    }

    private int pendingAction;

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
        scroll = Fx.approach(scroll, scrollTarget, dt, 16);
        McRenderer r = McRenderer.INSTANCE;
        Hooks.styledBackground(client.world != null, width, height);
        float p = Fx.easeOutCubic(Fx.progress(opened, 0, 350));
        float x = px();
        float y = py();
        float w = pw();
        r.push();
        r.translate(0, (1 - p) * 10);
        dev.rixsclient.common.ui.Rx.panel(r, x, y, w, ph(), p);
        dev.rixsclient.common.ui.Rx.header(
                r, x + 14, y + 12, t("servers.title"), null, Fx.clamp01(p));
        r.fillRect(x + 12, y + 34, w - 24, 1, dev.rixsclient.common.ui.Rx.LINE);
        dev.rixsclient.common.ui.Rx.slanted(
                r, x + 12, y + 33.5f, 40, 2, dev.rixsclient.common.ui.Rx.RED);

        List<Integer> vis = visible();
        float top = listTop();
        float bottom = listBottom();
        float maxScroll = Math.max(0, vis.size() * ROW - (bottom - top));
        scrollTarget = Math.max(0, Math.min(maxScroll, scrollTarget));
        r.scissor(x + 6, top - 2, w - 12, bottom - top + 4);
        for (int k = 0; k < vis.size(); k++) {
            int i = vis.get(k);
            ServerInfo s = list.get(i);
            float ry = top + k * ROW - scroll;
            if (ry + ROW < top || ry > bottom) {
                continue;
            }
            boolean hov =
                    mouseX >= x + 10
                            && mouseX < x + w - 10
                            && mouseY >= ry
                            && mouseY < ry + ROW - 4
                            && mouseY >= top
                            && mouseY <= bottom;
            boolean sel = i == selected;
            float rw = w - 20;
            float rh = ROW - 4;
            int corners = dev.rixsclient.common.ui.Rx.TL | dev.rixsclient.common.ui.Rx.BR;
            dev.rixsclient.common.ui.Rx.chamfer(
                    r,
                    x + 10,
                    ry,
                    rw,
                    rh,
                    7,
                    corners,
                    sel ? 0xFF1D1015 : hov ? 0xFF1E1F27 : 0xFF16171D);
            dev.rixsclient.common.ui.Rx.chamferStroke(
                    r,
                    x + 10,
                    ry,
                    rw,
                    rh,
                    7,
                    corners,
                    sel ? 0xFFFF2E4D : hov ? 0xFF3A3B44 : 0xFF202128);
            if (sel) {
                dev.rixsclient.common.ui.Rx.slanted(r, x + 11, ry + 4, 2.5f, rh - 8, 0xFFFF2E4D);
            }
            Identifier ic = icon(s);
            if (ic != null) {
                client.getTextureManager().bindTexture(ic);
                r.drawImageBound(x + 16, ry + 3, 28, 28);
            } else {
                dev.rixsclient.common.ui.Rx.chamfer(
                        r, x + 16, ry + 3, 28, 28, 6, corners, 0xFF22232B);
                r.drawImage("ui/globe", x + 23, ry + 10, 14, 14, 0xFF6E6E78);
            }
            r.drawSmooth(s.name, x + 50, ry + 5, 0xFFFFFFFF, 8, true);
            String motd =
                    s.ping == -2 ? "§7" + t("servers.pinging") : s.label == null ? "" : s.label;
            String[] lines = motd.split("\n");
            r.drawSmooth(fit(r, lines[0], w - 140), x + 50, ry + 16, 0xFFBFBFC8, 6.5f, false);
            if (lines.length > 1) {
                r.drawSmooth(fit(r, lines[1], w - 140), x + 50, ry + 24, 0xFFBFBFC8, 6.5f, false);
            }
            // Ping e jogadores à direita.
            String ping = s.ping == -2 ? "…" : s.ping < 0 ? "✕" : s.ping + " ms";
            int pc =
                    s.ping < 0
                            ? 0xFFFF6B6E
                            : dev.rixsclient.common.modules.QolModules.PingTab.color((int) s.ping);
            float pw2 = r.smoothWidth(ping, 7, true);
            r.drawSmooth(ping, x + w - 18 - pw2, ry + 6, pc, 7, true);
            String players = s.playerCountLabel == null ? "" : s.playerCountLabel;
            float plw = r.smoothWidth(players, 6.5f, false);
            r.drawSmooth(players, x + w - 18 - plw, ry + 17, 0xFF8A8A95, 6.5f, false);
        }
        r.endScissor();
        if (vis.isEmpty()) {
            r.drawSmoothCentered(
                    list.size() == 0 ? t("servers.empty") : t("servers.noMatch"),
                    x + w / 2,
                    top + 40,
                    0xFF8A8A95,
                    7.5f,
                    false);
        }
        if (maxScroll > 0) {
            float track = bottom - top;
            float bar = Math.max(20, track * track / (track + maxScroll));
            float by = top + (track - bar) * (scroll / maxScroll);
            r.fillRect(x + w - 6.5f, by, 2, bar, 0xFFFF2E4D);
        }
        for (Widget wd : widgets) {
            wd.render(r, mouseX, mouseY);
        }
        // Lista clássica (canto).
        String classic = t("servers.classic");
        float cw = r.smoothWidth(classic, 6.5f, false);
        boolean ch =
                mouseX >= x + w - cw - 12
                        && mouseX < x + w - 10
                        && mouseY >= y + ph() + 2
                        && mouseY < y + ph() + 10;
        r.drawSmooth(
                classic, x + w - cw - 10, y + ph() + 2, ch ? 0xFFFFFFFF : 0xFF8A8A95, 6.5f, false);
        r.pop();
    }

    private static String fit(McRenderer r, String s, float max) {
        if (r.smoothWidth(s, 6.5f, false) <= max) {
            return s;
        }
        String out = s;
        while (out.length() > 1 && r.smoothWidth(out + "…", 6.5f, false) > max) {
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
        float x = px();
        float w = pw();
        String classic = t("servers.classic");
        float cw = McRenderer.INSTANCE.smoothWidth(classic, 6.5f, false);
        if (mouseX >= x + w - cw - 12
                && mouseX < x + w - 10
                && mouseY >= py() + ph()
                && mouseY < py() + ph() + 12) {
            vanillaOnce = true;
            client.setScreen(
                    new net.minecraft.client.gui.screen.multiplayer.MultiplayerScreen(parent));
            return;
        }
        if (mouseY < listTop() || mouseY > listBottom() || mouseX < x + 10 || mouseX > x + w - 10) {
            return;
        }
        List<Integer> vis = visible();
        int k = (int) ((mouseY - listTop() + scroll) / ROW);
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
        if (key == Keyboard.KEY_RETURN && !search.focused()) {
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
            scrollTarget -= Math.signum(wheel) * ROW;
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
