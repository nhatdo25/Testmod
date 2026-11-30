package com.axion.regionlock;

import com.axion.regionlock.network.RegionNetwork;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

@Mod(RegionLock.MODID)
public class RegionLock {
    public static final String MODID = "regionlock";

    public RegionLock() {
        RegionNetwork.register();
    }
}
