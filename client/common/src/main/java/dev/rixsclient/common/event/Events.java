package dev.rixsclient.common.event;

import dev.rixsclient.render.Renderer2D;

/** Eventos publicados pelo adaptador de cada versão do jogo. */
public final class Events {
    private Events() {}

    /** Antes e depois de cada tick do jogo (20 por segundo). */
    public static final class ClientTick extends Event {
        public final boolean pre;

        public ClientTick(boolean pre) {
            this.pre = pre;
        }
    }

    /** Desenho do HUD, depois do HUD do jogo. Coordenadas na escala da GUI. */
    public static final class RenderHud extends Event {
        public final Renderer2D renderer;
        public final int width;
        public final int height;
        public final float partialTicks;

        public RenderHud(Renderer2D renderer, int width, int height, float partialTicks) {
            this.renderer = renderer;
            this.width = width;
            this.height = height;
            this.partialTicks = partialTicks;
        }
    }

    /** Antes de o jogo desenhar a mira padrão. Cancelar esconde a mira do jogo. */
    public static final class RenderCrosshair extends Cancellable {
        public final Renderer2D renderer;
        public final int width;
        public final int height;

        public RenderCrosshair(Renderer2D renderer, int width, int height) {
            this.renderer = renderer;
            this.width = width;
            this.height = height;
        }
    }

    /** Tecla do teclado (código do LWJGL). */
    public static final class KeyInput extends Event {
        public final int key;
        public final boolean pressed;

        /** Alguma tela (menu, chat) está aberta. */
        public final boolean inGui;

        public KeyInput(int key, boolean pressed, boolean inGui) {
            this.key = key;
            this.pressed = pressed;
            this.inGui = inGui;
        }
    }

    /** Botão do mouse (0 esquerdo, 1 direito, 2 meio...). */
    public static final class MouseInput extends Event {
        public final int button;
        public final boolean pressed;
        public final boolean inGui;

        public MouseInput(int button, boolean pressed, boolean inGui) {
            this.button = button;
            this.pressed = pressed;
            this.inGui = inGui;
        }
    }

    /** Rodinha do mouse. Cancelar impede o jogo de trocar o item da hotbar. */
    public static final class MouseScroll extends Cancellable {
        public final int amount;

        public MouseScroll(int amount) {
            this.amount = amount;
        }
    }

    /** Campo de visão calculado pelo jogo; módulos podem mudar {@link #fov} (ex.: Zoom). */
    public static final class Fov extends Event {
        public float fov;

        /** Sensibilidade do mouse sugerida (1 = normal). */
        public float sensitivityFactor = 1f;

        public Fov(float fov) {
            this.fov = fov;
        }
    }

    /** O jogador entrou num mundo ou servidor ({@code server} é nulo no singleplayer). */
    public static final class WorldJoin extends Event {
        public final String server;

        public WorldJoin(String server) {
            this.server = server;
        }
    }

    /** O jogador acertou uma entidade (só leitura: distância do golpe). */
    public static final class AttackEntity extends Event {
        public final double distance;

        public AttackEntity(double distance) {
            this.distance = distance;
        }
    }

    /** Uma partícula vai ser criada. Cancelar impede (limite de partículas, desempenho). */
    public static final class SpawnParticle extends Cancellable {}

    /** O jogador vai mandar uma mensagem/comando no chat. Cancelar impede o envio. */
    public static final class ChatSend extends Cancellable {
        public final String message;

        public ChatSend(String message) {
            this.message = message;
        }
    }

    /** O jogador saiu do mundo ou servidor. */
    public static final class WorldLeave extends Event {}

    /** Mensagem recebida no chat (texto sem cores). */
    public static final class ChatReceive extends Event {
        public final String text;

        public ChatReceive(String text) {
            this.text = text;
        }
    }
}
