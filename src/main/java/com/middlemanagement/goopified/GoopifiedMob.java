package com.middlemanagement.goopified;

/**
 * Marks the five goopified mobs (zombie, skeleton, spider, creeper, enderman), so other systems can treat them as goop
 * without listing them. Each one keeps its own {@link Goopified.Anger}.
 */
public interface GoopifiedMob {
    Goopified.Anger anger();

    /** Anything it should be holding when it gets up or is summoned (a goopified skeleton's bow). */
    default void goopEquip() {}
}
