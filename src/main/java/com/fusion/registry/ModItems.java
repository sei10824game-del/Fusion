package com.fusion.registry;

import com.fusion.FusionMod;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraftforge.common.ForgeSpawnEggItem;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModItems {
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, FusionMod.ID);
    public static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, FusionMod.ID);

    public static final RegistryObject<Item> CREEPER_ENDER_ZOMBIE_EGG = ITEMS.register("creeper_ender_zombie_spawn_egg",
            () -> new ForgeSpawnEggItem(ModEntities.CREEPER_ENDER_ZOMBIE, 0x3FA83A, 0xC040FF, new Item.Properties()));
    public static final RegistryObject<Item> MUTANT_BEAST_EGG = ITEMS.register("mutant_beast_spawn_egg",
            () -> new ForgeSpawnEggItem(ModEntities.MUTANT_BEAST, 0x4A7A3A, 0x1A0F24, new Item.Properties()));

    public static final RegistryObject<CreativeModeTab> TAB = TABS.register("fusion", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.fusion"))
            .icon(() -> Items.CREEPER_HEAD.getDefaultInstance())
            .displayItems((p, out) -> {
                out.accept(CREEPER_ENDER_ZOMBIE_EGG.get());
                out.accept(MUTANT_BEAST_EGG.get());
            }).build());

    private ModItems() {}
}
