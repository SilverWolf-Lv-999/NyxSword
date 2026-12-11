package io.github.seraphina.nyx.mod;

import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

@Mod("nyxclient")
public final class NyxMod {
    public NyxMod(FMLJavaModLoadingContext context) {
        IEventBus event  = context.getModEventBus();
    }
}
