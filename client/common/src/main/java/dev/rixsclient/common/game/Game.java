package dev.rixsclient.common.game;

import java.util.List;

/**
 * Tudo que os módulos precisam saber do jogo. Cada versão do Minecraft implementa esta interface; o
 * common nunca fala com o Minecraft diretamente.
 */
public interface Game {
    /** Quadros por segundo atuais. */
    int fps();

    /** Ping do servidor atual em ms, ou -1 no singleplayer ou se desconhecido. */
    int ping();

    /** Está num mundo (singleplayer ou servidor)? */
    boolean inWorld();

    /** Alguma tela aberta (menu, inventário, chat)? */
    boolean inGui();

    /** Endereço do servidor atual, ou nulo no singleplayer. */
    String serverAddress();

    double x();

    double y();

    double z();

    /** Rotação horizontal do jogador em graus (0 = sul). */
    float yaw();

    /** Nome do bioma atual (já traduzido pelo jogo). */
    String biome();

    /** Teclas de movimento: forward, left, back, right, jump, sneak, sprint. */
    boolean isMovementKeyDown(MovementKey key);

    /** Botão do mouse pressionado (0 esquerdo, 1 direito). */
    boolean isMouseDown(int button);

    /** Nome curto de uma tecla do jogo para mostrar (ex.: "W"). */
    String keyName(MovementKey key);

    /** Liga ou solta a tecla de correr (usado pelo Toggle Sprint). */
    void setSprintKey(boolean down);

    /** A tecla de correr está fisicamente pressionada? */
    boolean isSprintKeyPhysicallyDown();

    /** Itens da armadura (capacete primeiro) e o item na mão. Entradas podem ser nulas. */
    List<ItemInfo> armorAndHeld();

    /** Efeitos de poção ativos. */
    List<EffectInfo> effects();

    /** Idioma atual do jogo no formato do Minecraft (ex.: {@code pt_BR}). */
    String language();

    /** Tecla do teclado pressionada agora (código do LWJGL). */
    boolean isKeyDown(int key);

    /** Nome de uma tecla do LWJGL (ex.: "C", "RSHIFT"). */
    String keyLabel(int key);

    String clipboard();

    void setClipboard(String text);

    /** Jogadores na lista do servidor (0 no singleplayer). */
    int onlinePlayers();

    /** Saturação da fome (0 a 20). */
    float saturation();

    /** Ticks de "acabou de levar dano" do jogador (maior que 0 = tomou dano agora). */
    int hurtTime();

    /** Contagem de itens úteis no inventário: arrows, potions, pearls, gapples, blocks. */
    java.util.Map<String, Integer> itemCounts();

    /** Nome do resource pack ativo (o de cima), ou nulo se for o padrão. */
    String resourcePack();

    float gamma();

    void setGamma(float gamma);

    /** Segura ou solta a tecla de agachar (Toggle Sneak). */
    void setSneakKey(boolean down);

    boolean isSneakKeyPhysicallyDown();

    /** A janela do jogo está em foco? */
    boolean windowFocused();

    /** Limite de FPS das opções do jogo. */
    int maxFps();

    void setMaxFps(int fps);

    /** Está num mundo singleplayer (para o benchmark)? */
    boolean singleplayer();

    /** Gira a câmera (benchmark). */
    void setYaw(float yaw);

    /** Mostra uma mensagem no chat só para o jogador. */
    void chat(String text);

    /** Escreve uma linha no log do jogo. */
    void log(String level, String message);

    /** Mostra uma notificação discreta (toast) para o jogador. */
    void notify(String text);

    /** Nick do jogador local. */
    String playerName();

    /** Envia uma mensagem para o servidor (como se o jogador tivesse digitado). */
    void sendChatMessage(String text);

    /** 0 = primeira pessoa, 1 = terceira de trás, 2 = terceira de frente. */
    int perspective();

    void setPerspective(int perspective);

    /** Inclinação da câmera (-90 a 90). */
    float pitch();

    /** Identifica o mundo atual (servidor ou "sp:" + nome do mundo); nulo fora de um mundo. */
    String worldKey();

    /** O jogador local está morto? */
    boolean dead();

    /**
     * Opções de vídeo atuais (viewDistance, particle, cloudMode, fancyGraphics, ao, vsync,
     * maxFramerate, entityShadows, mipmapLevels).
     */
    java.util.Map<String, Integer> videoSettings();

    /** Aplica opções de vídeo (só as chaves presentes) e recarrega o que precisar. */
    void applyVideo(java.util.Map<String, Integer> values);
}
