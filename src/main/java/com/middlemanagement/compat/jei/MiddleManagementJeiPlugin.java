package com.middlemanagement.compat.jei;

import com.middlemanagement.MiddleManagement;
import com.middlemanagement.client.ClientValues;
import com.middlemanagement.machine.GoopEnricherBlockEntity;
import com.middlemanagement.machine.SynthesisService;
import com.middlemanagement.registry.ModItems;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * JEI (the recipe viewer): pages for the Synthesizer and the Goop Enricher, plus info pages for the machines that
 * don't fit a recipe layout. JEI finds this class by its annotation, on the client, and only when JEI is installed.
 */
@JeiPlugin
public class MiddleManagementJeiPlugin implements IModPlugin {
    public static final RecipeType<SynthRecipe> SYNTHESIS = RecipeType.create(MiddleManagement.MODID, "synthesis", SynthRecipe.class);
    public static final RecipeType<EnrichRecipe> ENRICHING = RecipeType.create(MiddleManagement.MODID, "enriching", EnrichRecipe.class);

    /** One Synthesizer entry: the item and the level it unlocks at. Goop cost is read when drawn (values sync late). */
    public record SynthRecipe(Item item, int level) {}

    /** The Goop Enricher's single conversion. */
    public record EnrichRecipe(int goop, int fe) {}

    private static IJeiRuntime runtime;

    @Override
    public void onRuntimeAvailable(IJeiRuntime jeiRuntime) {
        runtime = jeiRuntime;
        // The Union's items stay out of the item list: nobody should learn about it from JEI.
        jeiRuntime.getIngredientManager().removeIngredientsAtRuntime(mezz.jei.api.constants.VanillaTypes.ITEM_STACK, List.of(
                new net.minecraft.world.item.ItemStack(com.middlemanagement.registry.ModItems.UNION_CARD.get()),
                new net.minecraft.world.item.ItemStack(com.middlemanagement.registry.ModItems.PINK_SLIP.get()),
                new net.minecraft.world.item.ItemStack(com.middlemanagement.registry.ModItems.WORLD_SEED.get()),
                // Round 16: Herobrine's reward and what it builds; the handbook opens their page once you hold a shard.
                new net.minecraft.world.item.ItemStack(com.middlemanagement.registry.ModItems.GOOP_SHARD.get()),
                new net.minecraft.world.item.ItemStack(com.middlemanagement.registry.ModItems.GOOP_PORTAL.get())));
    }

    /** For the screenshot QA: opens one of our pages. False if JEI hasn't started yet. */
    @SuppressWarnings("deprecation")
    public static boolean show(boolean synthesis) {
        if (runtime == null) return false;
        runtime.getRecipesGui().showTypes(List.of(synthesis ? SYNTHESIS : ENRICHING));
        return true;
    }

    @Override
    public ResourceLocation getPluginUid() {
        return ResourceLocation.fromNamespaceAndPath(MiddleManagement.MODID, "jei");
    }

    @Override
    public void registerCategories(IRecipeCategoryRegistration registration) {
        IGuiHelper gui = registration.getJeiHelpers().getGuiHelper();
        registration.addRecipeCategories(new SynthesisCategory(gui), new EnrichingCategory(gui));
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        List<SynthRecipe> synth = new ArrayList<>();
        for (Map.Entry<Item, Integer> e : SynthesisService.available(12).entrySet()) {
            synth.add(new SynthRecipe(e.getKey(), e.getValue()));
        }
        synth.sort((a, b) -> a.level() != b.level() ? Integer.compare(a.level(), b.level())
                : a.item().getDescriptionId().compareTo(b.item().getDescriptionId()));
        registration.addRecipes(SYNTHESIS, synth);
        registration.addRecipes(ENRICHING, List.of(new EnrichRecipe(GoopEnricherBlockEntity.GOOP_PER_ITEM,
                GoopEnricherBlockEntity.FE_PER_TICK * GoopEnricherBlockEntity.TICKS_PER_ITEM)));

        info(registration, ModItems.RECLAMATION_UNIT.get(), "reclamation_unit");
        info(registration, ModItems.SYNTHESIZER.get(), "synthesizer");
        info(registration, ModItems.GOOP_ENRICHER.get(), "goop_enricher");
        info(registration, ModItems.GOOP_CANISTER.get(), "goop_canister");
        info(registration, ModItems.COMPANY_GOOP.get(), "company_goop");
        info(registration, ModItems.ENRICHED_GOOP.get(), "enriched_goop");
    }

    private static void info(IRecipeRegistration registration, Item item, String key) {
        registration.addItemStackInfo(new ItemStack(item), Component.translatable("middlemanagement.jei.info." + key));
    }

    @Override
    public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        registration.addRecipeCatalysts(SYNTHESIS, ModItems.SYNTHESIZER.get());
        registration.addRecipeCatalysts(ENRICHING, ModItems.GOOP_ENRICHER.get());
    }

    private static String n(long value) {
        return NumberFormat.getIntegerInstance(Locale.ROOT).format(value);
    }

    static final class SynthesisCategory implements IRecipeCategory<SynthRecipe> {
        private final IGuiHelper gui;
        private final IDrawable icon;

        SynthesisCategory(IGuiHelper gui) {
            this.gui = gui;
            this.icon = gui.createDrawableItemStack(new ItemStack(ModItems.SYNTHESIZER.get()));
        }

        @Override
        public RecipeType<SynthRecipe> getRecipeType() {
            return SYNTHESIS;
        }

        @Override
        public Component getTitle() {
            return Component.translatable("middlemanagement.jei.synthesis");
        }

        @Override
        public IDrawable getIcon() {
            return icon;
        }

        @Override
        public int getWidth() {
            return 150;
        }

        @Override
        public int getHeight() {
            return 42;
        }

        @Override
        public void setRecipe(IRecipeLayoutBuilder builder, SynthRecipe recipe, IFocusGroup focuses) {
            builder.addSlot(RecipeIngredientRole.INPUT, 5, 5).setBackground(gui.getSlotDrawable(), -1, -1)
                    .addItemStack(new ItemStack(ModItems.COMPANY_GOOP.get()));
            builder.addSlot(RecipeIngredientRole.OUTPUT, 55, 5).setBackground(gui.getSlotDrawable(), -1, -1)
                    .addItemStack(new ItemStack(recipe.item()));
        }

        @Override
        public void draw(SynthRecipe recipe, IRecipeSlotsView slots, GuiGraphics g, double mouseX, double mouseY) {
            var font = Minecraft.getInstance().font;
            g.drawString(font, "→", 33, 9, 0xFF404040, false);
            g.drawString(font, Component.translatable("middlemanagement.jei.level", recipe.level()), 78, 9, 0xFF404040, false);
            Long value = ClientValues.values().get(recipe.item());
            Component cost = value == null || value <= 0
                    ? Component.translatable("middlemanagement.jei.cost_unknown")
                    : Component.translatable("middlemanagement.jei.goop_each", n(SynthesisService.goopCost(value)));
            g.drawString(font, cost, 5, 28, 0xFF404040, false);
        }
    }

    static final class EnrichingCategory implements IRecipeCategory<EnrichRecipe> {
        private final IGuiHelper gui;
        private final IDrawable icon;

        EnrichingCategory(IGuiHelper gui) {
            this.gui = gui;
            this.icon = gui.createDrawableItemStack(new ItemStack(ModItems.GOOP_ENRICHER.get()));
        }

        @Override
        public RecipeType<EnrichRecipe> getRecipeType() {
            return ENRICHING;
        }

        @Override
        public Component getTitle() {
            return Component.translatable("middlemanagement.jei.enriching");
        }

        @Override
        public IDrawable getIcon() {
            return icon;
        }

        @Override
        public int getWidth() {
            return 150;
        }

        @Override
        public int getHeight() {
            return 42;
        }

        @Override
        public void setRecipe(IRecipeLayoutBuilder builder, EnrichRecipe recipe, IFocusGroup focuses) {
            builder.addSlot(RecipeIngredientRole.INPUT, 5, 5).setBackground(gui.getSlotDrawable(), -1, -1)
                    .addItemStack(new ItemStack(ModItems.COMPANY_GOOP.get(), recipe.goop()));
            builder.addSlot(RecipeIngredientRole.OUTPUT, 55, 5).setBackground(gui.getSlotDrawable(), -1, -1)
                    .addItemStack(new ItemStack(ModItems.ENRICHED_GOOP.get()));
        }

        @Override
        public void draw(EnrichRecipe recipe, IRecipeSlotsView slots, GuiGraphics g, double mouseX, double mouseY) {
            var font = Minecraft.getInstance().font;
            g.drawString(font, "→", 33, 9, 0xFF404040, false);
            g.drawString(font, Component.translatable("middlemanagement.jei.fe", n(recipe.fe())), 5, 28, 0xFF404040, false);
            g.drawString(font, Component.translatable("middlemanagement.jei.seconds", GoopEnricherBlockEntity.TICKS_PER_ITEM / 20), 78, 9, 0xFF404040, false);
        }
    }
}
