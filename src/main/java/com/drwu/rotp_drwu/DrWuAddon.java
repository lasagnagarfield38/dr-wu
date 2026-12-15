package com.drwu.rotp_drwu;

import com.drwu.rotp_drwu.init.InitStands;
import com.drwu.rotp_drwu.network.DrWuNetwork;

import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

@Mod(DrWuAddon.MOD_ID)
public class DrWuAddon {
    // Must match modId in META-INF/mods.toml
    public static final String MOD_ID = "rotp_drwu";

    public DrWuAddon() {
        IEventBus modEventBus = FMLJavaModLoadingContext.get().getModEventBus();

        InitStands.ACTIONS.register(modEventBus);
        InitStands.STANDS.register(modEventBus);
        DrWuNetwork.init();
    }
}
