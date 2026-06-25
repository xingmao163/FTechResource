package com.starmao.ftresource.registry;

import java.util.function.Supplier;

import com.starmao.ftresource.FTechResource;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class FTabs {
    public static final DeferredRegister<CreativeModeTab> CREATIVE_TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, FTechResource.MOD_ID);

    public static final Supplier<CreativeModeTab> TAB = CREATIVE_TABS.register("ftresource",
            () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.ftresource"))
                    .icon(() -> FItems.BURNER_DRILL.get().getDefaultInstance())
                    .displayItems((parameters, output) -> {
                        output.accept(FItems.BURNER_DRILL.get());
                        output.accept(FItems.ELECTRIC_DRILL.get());
                        output.accept(FItems.VEIN.get());
                    }).build());

    private FTabs() {
    }

    public static void register(IEventBus modEventBus) {
        CREATIVE_TABS.register(modEventBus);
    }
}
