package com.middlemanagement.gear;

import com.middlemanagement.MiddleManagement;
import com.middlemanagement.registry.ModDataComponents;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import org.jetbrains.annotations.Nullable;

/**
 * Armor infused into a Synergy piece at an Armor Station. The donor piece is used up and the Synergy piece takes on its
 * protection, on top of the Synergy frame's own. A new infusion replaces the old one: two diamond chestplates still
 * make a diamond-strength Synergy chestplate, never double.
 *
 * @param item      the donor's item id, for the tooltip
 * @param armor     the donor's armor points
 * @param toughness the donor's armor toughness
 * @param knockback the donor's knockback resistance
 */
public record Infusion(String item, float armor, float toughness, float knockback) {
    public static final Codec<Infusion> CODEC = RecordCodecBuilder.create(b -> b.group(
            Codec.STRING.fieldOf("item").forGetter(Infusion::item),
            Codec.FLOAT.fieldOf("armor").forGetter(Infusion::armor),
            Codec.FLOAT.fieldOf("toughness").forGetter(Infusion::toughness),
            Codec.FLOAT.fieldOf("knockback").forGetter(Infusion::knockback)
    ).apply(b, Infusion::new));
    public static final StreamCodec<ByteBuf, Infusion> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.STRING_UTF8, Infusion::item,
            ByteBufCodecs.FLOAT, Infusion::armor,
            ByteBufCodecs.FLOAT, Infusion::toughness,
            ByteBufCodecs.FLOAT, Infusion::knockback,
            Infusion::new);

    /** What a donor piece would bring when worn in {@code slot}: its armor, toughness and knockback resistance. */
    public static Infusion of(ItemStack donor, EquipmentSlot slot) {
        float[] sums = new float[3];
        donor.forEachModifier(slot, (attribute, modifier) -> {
            if (modifier.operation() != AttributeModifier.Operation.ADD_VALUE) return;
            if (attribute.value() == Attributes.ARMOR.value()) sums[0] += (float) modifier.amount();
            else if (attribute.value() == Attributes.ARMOR_TOUGHNESS.value()) sums[1] += (float) modifier.amount();
            else if (attribute.value() == Attributes.KNOCKBACK_RESISTANCE.value()) sums[2] += (float) modifier.amount();
        });
        return new Infusion(BuiltInRegistries.ITEM.getKey(donor.getItem()).toString(), sums[0], sums[1], sums[2]);
    }

    /** How strong the donor was: 0 up to diamond, 1 up to netherite, 2 anything past that. R&amp;D clears each in turn. */
    public int tier(EquipmentSlot slot) {
        for (int tier = 0; tier < 2; tier++) {
            var limit = of(new ItemStack(LIMITS[tier][3 - slot.getIndex()]), slot);
            if (armor <= limit.armor && toughness <= limit.toughness && knockback <= limit.knockback) return tier;
        }
        return 2;
    }

    private static final net.minecraft.world.item.Item[][] LIMITS = {
            {net.minecraft.world.item.Items.DIAMOND_HELMET, net.minecraft.world.item.Items.DIAMOND_CHESTPLATE, net.minecraft.world.item.Items.DIAMOND_LEGGINGS, net.minecraft.world.item.Items.DIAMOND_BOOTS},
            {net.minecraft.world.item.Items.NETHERITE_HELMET, net.minecraft.world.item.Items.NETHERITE_CHESTPLATE, net.minecraft.world.item.Items.NETHERITE_LEGGINGS, net.minecraft.world.item.Items.NETHERITE_BOOTS}};

    @Nullable
    public static Infusion get(ItemStack suit) {
        return suit.get(ModDataComponents.INFUSION.get());
    }

    /** The donor's display name, from its item id. */
    public net.minecraft.network.chat.Component donorName() {
        ResourceLocation id = ResourceLocation.tryParse(item);
        if (id == null || !BuiltInRegistries.ITEM.containsKey(id)) return net.minecraft.network.chat.Component.literal(item);
        return BuiltInRegistries.ITEM.get(id).getDescription();
    }

    /** Frame stats of an uninfused Synergy piece: its material's numbers. */
    public static float frameArmor(ItemStack suit) {
        return suit.getItem() instanceof ArmorItem a ? a.getDefense() : 0;
    }

    public static float frameToughness(ItemStack suit) {
        return suit.getItem() instanceof ArmorItem a ? a.getToughness() : 0;
    }

    public static float frameKnockback(ItemStack suit) {
        return suit.getItem() instanceof ArmorItem a ? a.getMaterial().value().knockbackResistance() : 0;
    }

    /**
     * Infuses {@code suit} with this donor: stores the infusion and rewrites the piece's attribute modifiers to the frame
     * plus the donor. Replaces any earlier infusion.
     */
    public void applyTo(ItemStack suit) {
        if (!(suit.getItem() instanceof ArmorItem armorItem)) return;
        EquipmentSlot slot = armorItem.getEquipmentSlot();
        EquipmentSlotGroup group = EquipmentSlotGroup.bySlot(slot);
        String key = slot.getName();
        ItemAttributeModifiers.Builder b = ItemAttributeModifiers.builder();
        b.add(Attributes.ARMOR, new AttributeModifier(id("synergy.armor." + key), frameArmor(suit) + armor,
                AttributeModifier.Operation.ADD_VALUE), group);
        b.add(Attributes.ARMOR_TOUGHNESS, new AttributeModifier(id("synergy.toughness." + key), frameToughness(suit) + toughness,
                AttributeModifier.Operation.ADD_VALUE), group);
        float kb = frameKnockback(suit) + knockback;
        if (kb > 0) {
            b.add(Attributes.KNOCKBACK_RESISTANCE, new AttributeModifier(id("synergy.knockback." + key), kb,
                    AttributeModifier.Operation.ADD_VALUE), group);
        }
        suit.set(DataComponents.ATTRIBUTE_MODIFIERS, b.build());
        suit.set(ModDataComponents.INFUSION.get(), this);
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MiddleManagement.MODID, path);
    }
}
