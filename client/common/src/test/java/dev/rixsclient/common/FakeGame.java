package dev.rixsclient.common;

import dev.rixsclient.common.game.EffectInfo;
import dev.rixsclient.common.game.Game;
import dev.rixsclient.common.game.ItemInfo;
import dev.rixsclient.common.game.MovementKey;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Jogo de mentira para testar módulos sem o Minecraft. */
public final class FakeGame implements Game {
    public final List<String> logs = new ArrayList<>();
    public final List<String> notifications = new ArrayList<>();
    public final Set<MovementKey> movement = EnumSet.noneOf(MovementKey.class);
    public final Set<Integer> keys = new HashSet<>();
    public boolean inWorld = true;
    public boolean inGui;
    public boolean sprintPhysical;
    public boolean sprintKey;
    public float yaw;
    public String clipboard = "";

    @Override
    public int fps() {
        return 120;
    }

    @Override
    public int ping() {
        return 35;
    }

    @Override
    public boolean inWorld() {
        return inWorld;
    }

    @Override
    public boolean inGui() {
        return inGui;
    }

    @Override
    public String serverAddress() {
        return server;
    }

    public String server;

    @Override
    public double x() {
        return 10.5;
    }

    @Override
    public double y() {
        return 64;
    }

    @Override
    public double z() {
        return -3.25;
    }

    @Override
    public float yaw() {
        return yaw;
    }

    @Override
    public String biome() {
        return "Plains";
    }

    @Override
    public boolean isMovementKeyDown(MovementKey key) {
        return movement.contains(key);
    }

    @Override
    public boolean isMouseDown(int button) {
        return false;
    }

    @Override
    public String keyName(MovementKey key) {
        return key.name().substring(0, 1);
    }

    @Override
    public void setSprintKey(boolean down) {
        sprintKey = down;
    }

    @Override
    public boolean isSprintKeyPhysicallyDown() {
        return sprintPhysical;
    }

    @Override
    public List<ItemInfo> armorAndHeld() {
        return new ArrayList<>();
    }

    @Override
    public List<EffectInfo> effects() {
        return new ArrayList<>();
    }

    @Override
    public String language() {
        return "pt_BR";
    }

    @Override
    public boolean isKeyDown(int key) {
        return keys.contains(key);
    }

    @Override
    public String keyLabel(int key) {
        return "K" + key;
    }

    @Override
    public String clipboard() {
        return clipboard;
    }

    @Override
    public void setClipboard(String text) {
        clipboard = text;
    }

    @Override
    public void log(String level, String message) {
        logs.add(level + " " + message);
    }

    @Override
    public void notify(String text) {
        notifications.add(text);
    }

    public int hurt;
    public float gammaValue = 0.5f;
    public boolean sneakKey;
    public boolean sneakPhysical;
    public int players;

    @Override
    public int onlinePlayers() {
        return players;
    }

    @Override
    public float saturation() {
        return 5f;
    }

    @Override
    public int hurtTime() {
        return hurt;
    }

    @Override
    public java.util.Map<String, Integer> itemCounts() {
        java.util.Map<String, Integer> m = new java.util.LinkedHashMap<>();
        m.put("arrows", 32);
        m.put("pearls", 2);
        return m;
    }

    @Override
    public String resourcePack() {
        return "Pack PvP";
    }

    @Override
    public float gamma() {
        return gammaValue;
    }

    @Override
    public void setGamma(float gamma) {
        gammaValue = gamma;
    }

    @Override
    public void setSneakKey(boolean down) {
        sneakKey = down;
    }

    @Override
    public boolean isSneakKeyPhysicallyDown() {
        return sneakPhysical;
    }

    public boolean focused = true;
    public int maxFpsValue = 120;
    public boolean single = true;
    public final java.util.List<String> chatLines = new java.util.ArrayList<>();

    @Override
    public boolean windowFocused() {
        return focused;
    }

    @Override
    public int maxFps() {
        return maxFpsValue;
    }

    @Override
    public void setMaxFps(int fps) {
        maxFpsValue = fps;
    }

    @Override
    public boolean singleplayer() {
        return single;
    }

    @Override
    public void setYaw(float yaw) {
        this.yaw = yaw;
    }

    @Override
    public void chat(String text) {
        chatLines.add(text);
    }

    public String name = "Kevinho";
    public final java.util.List<String> sent = new java.util.ArrayList<>();
    public int perspectiveValue;
    public double posX;

    @Override
    public String playerName() {
        return name;
    }

    @Override
    public void sendChatMessage(String text) {
        sent.add(text);
    }

    @Override
    public int perspective() {
        return perspectiveValue;
    }

    @Override
    public void setPerspective(int perspective) {
        perspectiveValue = perspective;
    }

    public float pitchValue;
    public boolean deadValue;

    @Override
    public float pitch() {
        return pitchValue;
    }

    @Override
    public String worldKey() {
        return inWorld ? (server != null ? server : "sp:Mundo") : null;
    }

    @Override
    public boolean dead() {
        return deadValue;
    }

    public final java.util.Map<String, Integer> video = new java.util.HashMap<>();

    @Override
    public java.util.Map<String, Integer> videoSettings() {
        return new java.util.HashMap<>(video);
    }

    @Override
    public void applyVideo(java.util.Map<String, Integer> values) {
        video.putAll(values);
    }
}
