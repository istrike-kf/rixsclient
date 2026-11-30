package dev.rixsclient.mc189;

import dev.rixsclient.common.game.EffectInfo;
import dev.rixsclient.common.game.Game;
import dev.rixsclient.common.game.ItemInfo;
import dev.rixsclient.common.game.MovementKey;
import dev.rixsclient.mc189.mixin.KeyBindingAccessor;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.client.option.GameOptions;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.resource.language.I18n;
import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.player.ClientPlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.text.LiteralText;
import net.minecraft.util.math.BlockPos;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

/** O jogo 1.8.9 visto pelo common. */
final class McGame implements Game {
    private static final Logger LOG = LogManager.getLogger("RixsClient");

    private static MinecraftClient mc() {
        return MinecraftClient.getInstance();
    }

    private static ClientPlayerEntity player() {
        return mc().player;
    }

    @Override
    public int fps() {
        return MinecraftClient.getCurrentFps();
    }

    @Override
    public int ping() {
        MinecraftClient mc = mc();
        if (mc.isInSingleplayer() || mc.getNetworkHandler() == null || player() == null) {
            return -1;
        }
        PlayerListEntry entry = mc.getNetworkHandler().getPlayerListEntry(player().getUuid());
        return entry == null ? -1 : entry.getLatency();
    }

    @Override
    public boolean inWorld() {
        return mc().world != null && player() != null;
    }

    @Override
    public boolean inGui() {
        return mc().currentScreen != null;
    }

    @Override
    public String serverAddress() {
        return mc().getCurrentServerEntry() == null ? null : mc().getCurrentServerEntry().address;
    }

    @Override
    public double x() {
        return player() == null ? 0 : player().x;
    }

    @Override
    public double y() {
        return player() == null ? 0 : player().y;
    }

    @Override
    public double z() {
        return player() == null ? 0 : player().z;
    }

    @Override
    public float yaw() {
        return player() == null ? 0 : player().yaw;
    }

    @Override
    public String biome() {
        if (!inWorld()) {
            return "";
        }
        return mc().world.getBiome(new BlockPos(player())).name;
    }

    private static KeyBinding key(MovementKey k) {
        GameOptions o = mc().options;
        switch (k) {
            case FORWARD:
                return o.forwardKey;
            case LEFT:
                return o.leftKey;
            case BACK:
                return o.backKey;
            case RIGHT:
                return o.rightKey;
            case JUMP:
                return o.jumpKey;
            case SNEAK:
                return o.sneakKey;
            default:
                return o.sprintKey;
        }
    }

    @Override
    public boolean isMovementKeyDown(MovementKey k) {
        return key(k).isPressed();
    }

    @Override
    public boolean isMouseDown(int button) {
        return Mouse.isCreated() && Mouse.isButtonDown(button);
    }

    @Override
    public String keyName(MovementKey k) {
        return keyLabel(key(k).getCode());
    }

    @Override
    public void setSprintKey(boolean down) {
        ((KeyBindingAccessor) mc().options.sprintKey).rixs$setPressed(down);
    }

    @Override
    public boolean isSprintKeyPhysicallyDown() {
        return isKeyDown(mc().options.sprintKey.getCode());
    }

    @Override
    public List<ItemInfo> armorAndHeld() {
        ClientPlayerEntity p = player();
        if (p == null) {
            return Collections.emptyList();
        }
        List<ItemInfo> out = new ArrayList<>();
        ItemStack[] armor = p.inventory.armor;
        for (int i = armor.length - 1; i >= 0; i--) {
            out.add(info(armor[i]));
        }
        out.add(info(p.getMainHandStack()));
        return out;
    }

    private static ItemInfo info(ItemStack s) {
        if (s == null) {
            return null;
        }
        return new ItemInfo(
                s,
                s.getCustomName(),
                s.count,
                s.isDamageable() ? s.getDamage() : 0,
                s.isDamageable() ? s.getMaxDamage() : 0);
    }

    @Override
    public List<EffectInfo> effects() {
        ClientPlayerEntity p = player();
        if (p == null) {
            return Collections.emptyList();
        }
        List<EffectInfo> out = new ArrayList<>();
        for (StatusEffectInstance e : p.getStatusEffectInstances()) {
            StatusEffect effect = StatusEffect.STATUS_EFFECTS[e.getEffectId()];
            int icon = effect != null && effect.hasIcon() ? effect.getIconLevel() : -1;
            out.add(
                    new EffectInfo(
                            I18n.translate(e.getTranslationKey()),
                            e.getAmplifier(),
                            e.getDuration(),
                            icon));
        }
        return out;
    }

    @Override
    public String language() {
        return mc().options == null ? "pt_BR" : mc().options.language;
    }

    @Override
    public boolean isKeyDown(int key) {
        if (key < 0) {
            return isMouseDown(key + 100);
        }
        return key > 0
                && key < Keyboard.KEYBOARD_SIZE
                && Keyboard.isCreated()
                && Keyboard.isKeyDown(key);
    }

    @Override
    public String keyLabel(int key) {
        if (key < 0) {
            return "M" + (key + 101);
        }
        String name = Keyboard.getKeyName(key);
        return name == null ? "?" : name;
    }

    @Override
    public String clipboard() {
        return Screen.getClipboard();
    }

    @Override
    public void setClipboard(String text) {
        Screen.setClipboard(text);
    }

    @Override
    public int onlinePlayers() {
        MinecraftClient mc = mc();
        if (mc.isInSingleplayer() || mc.getNetworkHandler() == null) {
            return 0;
        }
        return mc.getNetworkHandler().getPlayerList().size();
    }

    @Override
    public float saturation() {
        return player() == null ? 0 : player().getHungerManager().getSaturationLevel();
    }

    @Override
    public int hurtTime() {
        return player() == null ? 0 : player().hurtTime;
    }

    @Override
    public java.util.Map<String, Integer> itemCounts() {
        java.util.Map<String, Integer> out = new java.util.LinkedHashMap<>();
        out.put("arrows", 0);
        out.put("potions", 0);
        out.put("pearls", 0);
        out.put("gapples", 0);
        out.put("blocks", 0);
        if (player() == null) {
            return out;
        }
        for (ItemStack s : player().inventory.main) {
            if (s == null || s.getItem() == null) {
                continue;
            }
            int id = net.minecraft.item.Item.getRawId(s.getItem());
            String key =
                    id == 262
                            ? "arrows"
                            : id == 373
                                    ? "potions"
                                    : id == 368
                                            ? "pearls"
                                            : id == 322
                                                    ? "gapples"
                                                    : s.getItem()
                                                                    instanceof
                                                                    net.minecraft.item.BlockItem
                                                            ? "blocks"
                                                            : null;
            if (key != null) {
                out.put(key, out.get(key) + s.count);
            }
        }
        return out;
    }

    @Override
    public String resourcePack() {
        java.util.List<String> packs = mc().options.resourcePacks;
        return packs == null || packs.isEmpty() ? null : packs.get(packs.size() - 1);
    }

    @Override
    public float gamma() {
        return mc().options.gamma;
    }

    @Override
    public void setGamma(float gamma) {
        mc().options.gamma = gamma;
    }

    @Override
    public void setSneakKey(boolean down) {
        ((KeyBindingAccessor) mc().options.sneakKey).rixs$setPressed(down);
    }

    @Override
    public boolean isSneakKeyPhysicallyDown() {
        return isKeyDown(mc().options.sneakKey.getCode());
    }

    @Override
    public boolean windowFocused() {
        return org.lwjgl.opengl.Display.isActive();
    }

    @Override
    public int maxFps() {
        return mc().options.maxFramerate;
    }

    @Override
    public void setMaxFps(int fps) {
        mc().options.maxFramerate = fps;
    }

    @Override
    public boolean singleplayer() {
        return mc().isInSingleplayer();
    }

    @Override
    public void setYaw(float yaw) {
        if (player() != null) {
            player().yaw = yaw;
        }
    }

    @Override
    public void chat(String text) {
        if (mc().inGameHud != null) {
            mc().inGameHud.getChatHud().addMessage(new LiteralText(text));
        }
    }

    @Override
    public void log(String level, String message) {
        switch (level) {
            case "ERROR":
                LOG.error(message);
                break;
            case "WARN":
                LOG.warn(message);
                break;
            default:
                LOG.info(message);
        }
    }

    @Override
    public void notify(String text) {
        if (mc().inGameHud != null) {
            mc().inGameHud.getChatHud().addMessage(new LiteralText("§c[Rixs Client]§r " + text));
        }
    }

    @Override
    public String playerName() {
        return player() == null ? "" : player().getGameProfile().getName();
    }

    @Override
    public void sendChatMessage(String text) {
        if (player() != null) {
            player().sendChatMessage(text);
        }
    }

    @Override
    public int perspective() {
        return mc().options.perspective;
    }

    @Override
    public void setPerspective(int perspective) {
        mc().options.perspective = perspective;
    }

    @Override
    public float pitch() {
        return player() == null ? 0 : player().pitch;
    }

    @Override
    public String worldKey() {
        if (player() == null || mc().world == null) {
            return null;
        }
        if (mc().getCurrentServerEntry() != null) {
            return mc().getCurrentServerEntry().address;
        }
        return "sp:" + (mc().getServer() == null ? "?" : mc().getServer().getLevelName());
    }

    @Override
    public boolean dead() {
        return player() != null && player().getHealth() <= 0;
    }

    @Override
    public java.util.Map<String, Integer> videoSettings() {
        GameOptions o = mc().options;
        java.util.Map<String, Integer> m = new java.util.HashMap<>();
        m.put("viewDistance", o.viewDistance);
        m.put("particle", o.particle);
        m.put("cloudMode", o.cloudMode);
        m.put("fancyGraphics", o.fancyGraphics ? 1 : 0);
        m.put("ao", o.ao);
        m.put("vsync", o.vsync ? 1 : 0);
        m.put("maxFramerate", o.maxFramerate);
        m.put("entityShadows", o.entityShadows ? 1 : 0);
        m.put("mipmapLevels", o.mipmapLevels);
        return m;
    }

    @Override
    public void applyVideo(java.util.Map<String, Integer> v) {
        GameOptions o = mc().options;
        boolean reload = false;
        boolean textures = false;
        if (v.containsKey("viewDistance") && o.viewDistance != v.get("viewDistance")) {
            o.viewDistance = v.get("viewDistance");
            reload = true;
        }
        if (v.containsKey("particle")) {
            o.particle = v.get("particle");
        }
        if (v.containsKey("cloudMode")) {
            o.cloudMode = v.get("cloudMode");
        }
        if (v.containsKey("fancyGraphics") && o.fancyGraphics != (v.get("fancyGraphics") == 1)) {
            o.fancyGraphics = v.get("fancyGraphics") == 1;
            reload = true;
        }
        if (v.containsKey("ao") && o.ao != v.get("ao")) {
            o.ao = v.get("ao");
            reload = true;
        }
        if (v.containsKey("vsync")) {
            o.vsync = v.get("vsync") == 1;
            org.lwjgl.opengl.Display.setVSyncEnabled(o.vsync);
        }
        if (v.containsKey("maxFramerate")) {
            o.maxFramerate = v.get("maxFramerate");
        }
        if (v.containsKey("entityShadows")) {
            o.entityShadows = v.get("entityShadows") == 1;
        }
        if (v.containsKey("mipmapLevels") && o.mipmapLevels != v.get("mipmapLevels")) {
            o.mipmapLevels = v.get("mipmapLevels");
            textures = true;
        }
        o.save();
        if (textures && mc().getSpriteAtlasTexture() != null) {
            mc().getSpriteAtlasTexture().setMaxTextureSize(o.mipmapLevels);
            mc().reloadResourcesConcurrently();
        } else if (reload && mc().worldRenderer != null) {
            mc().worldRenderer.reload();
        }
    }
}
