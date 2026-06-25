package com.starmao.ftresource.integration.jei;

import com.starmao.ftresource.FTechResource;
import com.starmao.ftresource.config.CompiledVeinType;
import com.starmao.ftresource.config.VeinTypeConfig;
import com.starmao.ftresource.registry.FBlocks;
import com.starmao.ftresource.registry.FItems;

import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.registration.IRecipeRegistration;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

@JeiPlugin
public class FTechResourceJEIPlugin implements IModPlugin {

    @Override
    public ResourceLocation getPluginUid() {
        return ResourceLocation.fromNamespaceAndPath(FTechResource.MOD_ID, "jei_plugin");
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {

        registration.addIngredientInfo(
                new ItemStack(FItems.BURNER_DRILL.get()),
                VanillaTypes.ITEM_STACK,
                Component.translatable("info.ftresource.burner_miningdrill.line1"),
                Component.translatable("info.ftresource.burner_miningdrill.line2"),
                Component.translatable("info.ftresource.burner_miningdrill.line3")
        );

        registration.addIngredientInfo(
                new ItemStack(FItems.ELECTRIC_DRILL.get()),
                VanillaTypes.ITEM_STACK,
                Component.translatable("info.ftresource.electric_miningdrill.line1"),
                Component.translatable("info.ftresource.electric_miningdrill.line2"),
                Component.translatable("info.ftresource.electric_miningdrill.line3")
        );

        registration.addIngredientInfo(
                new ItemStack(FBlocks.VEIN.get()),
                VanillaTypes.ITEM_STACK,
                Component.translatable("info.ftresource.vein.line1"),
                Component.translatable("info.ftresource.vein.line2"),
                Component.translatable("info.ftresource.vein.line3")
        );

        for (CompiledVeinType veinType : VeinTypeConfig.getAllTypes()) {
            addVeinTypeInfo(registration, veinType);
        }
    }

    private static void addVeinTypeInfo(IRecipeRegistration registration, CompiledVeinType veinType) {
        String outputId = veinType.outputItem;
        Item product = BuiltInRegistries.ITEM.get(ResourceLocation.tryParse(outputId));
        if (product == null) return;

        List<Component> lines = new ArrayList<>();

        lines.add(Component.translatable("info.ftresource.vein_type.header"));

        String dimStr = formatDimensionInfo(veinType);
        lines.add(Component.translatable("info.ftresource.vein_type.dimension", dimStr));

        String biomeStr = formatBiomeInfo(veinType);
        if (!biomeStr.isEmpty()) {
            lines.add(Component.translatable("info.ftresource.vein_type.biome", biomeStr));
        }

        registration.addIngredientInfo(
                new ItemStack(product),
                VanillaTypes.ITEM_STACK,
                lines.toArray(new Component[0])
        );
    }

    private static String formatDimensionInfo(CompiledVeinType veinType) {
        List<String> parts = new ArrayList<>();
        for (String dim : veinType.allowedDimensions) {
            if (dim.equals("minecraft:overworld")) {
                parts.add(Component.translatable("info.ftresource.vein_type.overworld").getString());
            } else if (dim.equals("minecraft:the_nether")) {
                parts.add(Component.translatable("info.ftresource.vein_type.nether").getString());
            } else if (dim.equals("minecraft:the_end")) {
                parts.add(Component.translatable("info.ftresource.vein_type.the_end").getString());
            } else {
                parts.add(dim);
            }
        }
        if (parts.isEmpty()) {
            return Component.translatable("info.ftresource.vein_type.all").getString();
        }
        return String.join("、", parts);
    }

    private static String formatBiomeInfo(CompiledVeinType veinType) {
        List<String> parts = new ArrayList<>();
        for (String biome : veinType.rawBiomes) {
            if (biome.equals("minecraft:overworld")) {
                parts.add(Component.translatable("info.ftresource.vein_type.overworld").getString());
            } else if (biome.equals("minecraft:nether")) {
                parts.add(Component.translatable("info.ftresource.vein_type.nether").getString());
            } else if (biome.equals("minecraft:the_end")) {
                parts.add(Component.translatable("info.ftresource.vein_type.the_end").getString());
            } else if (biome.isEmpty()) {
                continue;
            } else {
                parts.add(biome);
            }
        }
        if (parts.isEmpty()) {
            return Component.translatable("info.ftresource.vein_type.all").getString();
        }
        return String.join("、", parts);
    }

}
