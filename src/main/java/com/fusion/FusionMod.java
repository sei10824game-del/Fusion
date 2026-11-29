package com.fusion;

import com.fusion.registry.ModEntities;
import com.fusion.registry.ModItems;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

@Mod(FusionMod.ID)
public class FusionMod {
    public static final String ID = "fusion";

    public FusionMod() {
        IEventBus bus = FMLJavaModLoadingContext.get().getModEventBus();
        ModEntities.ENTITIES.register(bus);
        ModItems.ITEMS.register(bus);
        ModItems.TABS.register(bus);
        bus.addListener(ModEntities::onAttributes);
        MinecraftForge.EVENT_BUS.register(new FusionEvents());
        MinecraftForge.EVENT_BUS.register(new FusionCommands());
    }
}
