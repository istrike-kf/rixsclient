package dev.rixsclient.common.game;

/** Item como os módulos veem. {@code handle} é o objeto do jogo, usado só para desenhar o ícone. */
public final class ItemInfo {
    public final Object handle;
    public final String name;
    public final int count;
    public final int damage;
    public final int maxDamage;

    public ItemInfo(Object handle, String name, int count, int damage, int maxDamage) {
        this.handle = handle;
        this.name = name;
        this.count = count;
        this.damage = damage;
        this.maxDamage = maxDamage;
    }

    /** Durabilidade restante (0 a 1), ou -1 se o item não gasta. */
    public double durability() {
        return maxDamage <= 0 ? -1 : Math.max(0, (maxDamage - damage) / (double) maxDamage);
    }
}
