package dev.rixsclient.common.core;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.LinkedBlockingQueue;

/**
 * Conversa com o launcher pelo IPC local (seção 4 do prompt): conecta em 127.0.0.1 na porta que o
 * launcher passou em {@code RIXSCLIENT_IPC_PATH}, envia o segredo de uso único e depois avisa o
 * estado do jogo (menu, singleplayer, servidor). Sem launcher, não faz nada.
 */
public final class IpcClient {
    public static final int PROTOCOL_VERSION = 1;
    private final LinkedBlockingQueue<String> outbox = new LinkedBlockingQueue<>(64);
    private volatile boolean connected;
    private volatile String locale;

    /** Endereço vindo da variável de ambiente: {@code tcp://127.0.0.1:<porta>}. */
    static int parsePort(String path) {
        if (path == null || !path.startsWith("tcp://127.0.0.1:")) {
            return -1;
        }
        try {
            int p = Integer.parseInt(path.substring("tcp://127.0.0.1:".length()));
            return p > 0 && p < 65536 ? p : -1;
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    static String hello(String secret, String clientVersion, String mcVersion) {
        JsonObject o = new JsonObject();
        o.addProperty("v", PROTOCOL_VERSION);
        o.addProperty("type", "hello");
        o.addProperty("secret", secret);
        o.addProperty("clientVersion", clientVersion);
        o.addProperty("minecraftVersion", mcVersion);
        return o.toString();
    }

    static String status(String state, String server) {
        JsonObject o = new JsonObject();
        o.addProperty("v", PROTOCOL_VERSION);
        o.addProperty("type", "status");
        o.addProperty("state", state);
        if (server != null) {
            o.addProperty("server", server);
        }
        return o.toString();
    }

    public boolean connected() {
        return connected;
    }

    /** Idioma que o launcher informou (ou nulo). */
    public String locale() {
        return locale;
    }

    /** Começa em segundo plano; nunca trava o jogo. */
    public void start(String path, String secret, String clientVersion, String mcVersion) {
        int port = parsePort(path);
        if (port < 0 || secret == null || secret.isEmpty()) {
            return;
        }
        Thread t = new Thread(() -> run(port, secret, clientVersion, mcVersion), "RixsClient-IPC");
        t.setDaemon(true);
        t.start();
    }

    private void run(int port, String secret, String clientVersion, String mcVersion) {
        try (Socket s = new Socket()) {
            s.connect(new InetSocketAddress("127.0.0.1", port), 3000);
            OutputStream out = s.getOutputStream();
            out.write(
                    (hello(secret, clientVersion, mcVersion) + "\n")
                            .getBytes(StandardCharsets.UTF_8));
            out.flush();
            BufferedReader in =
                    new BufferedReader(
                            new InputStreamReader(s.getInputStream(), StandardCharsets.UTF_8));
            JsonObject welcome = new JsonParser().parse(in.readLine()).getAsJsonObject();
            if (!"welcome".equals(welcome.get("type").getAsString())) {
                return;
            }
            locale = welcome.has("locale") ? welcome.get("locale").getAsString() : null;
            connected = true;
            while (!Thread.currentThread().isInterrupted()) {
                String msg = outbox.take();
                out.write((msg + "\n").getBytes(StandardCharsets.UTF_8));
                out.flush();
            }
        } catch (Exception e) { // NOPMD: sem launcher ou launcher fechado: segue sem IPC
            connected = false;
        }
    }

    /** Envia o estado atual (descarta se a fila estiver cheia). */
    public void sendStatus(String state, String server) {
        if (connected) {
            outbox.offer(status(state, server));
        }
    }
}
