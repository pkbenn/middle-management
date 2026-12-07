package com.middlemanagement.gear;

import net.minecraft.world.entity.EquipmentSlot;

import java.util.Locale;

/**
 * Synergy Suit modules. Each fits one piece; a piece holds two. Install by using the module while wearing the piece;
 * using one on a full piece swaps out the oldest module. Sneak-use a Maintenance Desk with an empty hand to take them
 * all out.
 */
public enum Module {
    NIGHT_SHIFT(EquipmentSlot.HEAD),          // night vision
    RISK_ASSESSMENT(EquipmentSlot.HEAD),      // nearby hostiles glow
    REBREATHER(EquipmentSlot.HEAD),           // breathe underwater
    EXECUTIVE_FLIGHT(EquipmentSlot.CHEST),    // creative flight, billed in credits away from company grounds
    HAZARD_PAY(EquipmentSlot.CHEST),          // fire immunity, half damage from explosions
    LIABILITY_SHIELD(EquipmentSlot.CHEST),    // 20% less damage from everything
    FAST_TRACK(EquipmentSlot.LEGS),           // +30% speed
    CAREER_LADDER(EquipmentSlot.LEGS),        // jump higher, fall further safely
    GOLDEN_PARACHUTE(EquipmentSlot.FEET),     // no fall damage
    UPWARD_MOBILITY(EquipmentSlot.FEET);      // step up full blocks, move freely in water

    public static final int PER_PIECE = 2;
    public final EquipmentSlot slot;

    Module(EquipmentSlot slot) {
        this.slot = slot;
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static Module byId(String id) {
        for (Module m : values()) if (m.id().equals(id)) return m;
        return null;
    }
}
