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
        return null;
    }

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
}
