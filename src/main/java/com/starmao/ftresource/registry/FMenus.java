package com.starmao.ftresource.registry;

import com.starmao.ftresource.FTechResource;
import com.starmao.ftresource.menu.BurnerDrillMenu;
import com.starmao.ftresource.menu.ElectricDrillMenu;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.inventory.MenuType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.function.Supplier;

public final class FMenus {
    public static final DeferredRegister<MenuType<?>> MENUS =
            DeferredRegister.create(Registries.MENU, FTechResource.MOD_ID);

    public static final Supplier<MenuType<BurnerDrillMenu>> BURNER_DRILL = MENUS.register("burner_miningdrill",
            () -> IMenuTypeExtension.create(BurnerDrillMenu::new));

    public static final Supplier<MenuType<ElectricDrillMenu>> ELECTRIC_DRILL = MENUS.register("electric_miningdrill",
            () -> IMenuTypeExtension.create(ElectricDrillMenu::new));

    private FMenus() {
    }

    public static void register(IEventBus modEventBus) {
        MENUS.register(modEventBus);
    }
}
