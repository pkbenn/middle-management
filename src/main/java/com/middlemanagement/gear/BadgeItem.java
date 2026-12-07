package com.middlemanagement.gear;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;

/** A company badge. Its effect comes from {@link GearService} while it's worn in its curio slot. */
public class BadgeItem extends Item {
    private final Badge badge;

    public BadgeItem(Badge badge, Properties properties) {
        super(properties);
        this.badge = badge;
    }

    public Badge badge() {
        return badge;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("middlemanagement.badge.slot", Component.translatable("middlemanagement.badge.slot." + badge.slot))
                .withStyle(ChatFormatting.DARK_GRAY));
        if (!badge.career()) {
            tooltip.add(Component.translatable("middlemanagement.badge." + badge.id() + ".effect").withStyle(ChatFormatting.GRAY));
            return;
        }
        int level = net.neoforged.fml.loading.FMLEnvironment.dist.isClient() ? ClientLevel.level() : 0;
        int tier = badge.tier(level);
        if (tier == 0) {
            tooltip.add(Component.translatable("middlemanagement.badge.inactive", badge.unlockLevel).withStyle(ChatFormatting.RED));
            tier = 1;
        } else {
            tooltip.add(Component.translatable("middlemanagement.badge.tier", tier).withStyle(ChatFormatting.AQUA));
        }
        tooltip.add(Component.translatable("middlemanagement.badge." + badge.id() + ".effect", (Object[]) strength(badge, tier)).withStyle(ChatFormatting.GRAY));
        int next = badge.nextTierLevel(level);
        if (next > 0 && badge.tier(level) > 0) {
            tooltip.add(Component.translatable("middlemanagement.badge.next", next).withStyle(ChatFormatting.DARK_GRAY));
        }
    }

    /** The numbers for the tooltip line, already formatted. */
    static String[] strength(Badge badge, int tier) {
        return switch (badge) {
            case ID_BADGE -> new String[]{String.valueOf((int) (Badge.HEALTH_PER_TIER * tier / 2))};
            case PEDOMETER -> new String[]{Math.round(Badge.SPEED_PER_TIER * tier * 100) + "%"};
            case WRISTWATCH -> new String[]{Math.round(Badge.XP_PER_TIER * tier * 100) + "%"};
            case POCKET_PROTECTOR -> new String[]{Math.round(Badge.PROJECTILE_PER_TIER * tier * 100) + "%"};
            case EXECUTIVE_CUFFLINKS -> new String[]{String.valueOf(Math.round(Badge.LUCK_PER_TIER * tier)), Math.round(Badge.ATTACK_PER_TIER * tier * 100) + "%"};
            default -> new String[0];
        };
    }

    /** Client-only lookup of the viewer's level, kept out of the server class path. */
    private static final class ClientLevel {
        static int level() {
            return com.middlemanagement.client.ClientCareer.get().level;
        }
    }
}
