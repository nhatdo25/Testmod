package com.axion.regionlock.event;

import com.axion.regionlock.data.LockedRegion;
import com.axion.regionlock.data.RegionSavedData;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;

import java.util.UUID;

/**
 * Centralized permission checks for RegionLock.
 */
public final class ProtectionService {
    private ProtectionService() {}

    public static LockedRegion getRegionAt(ServerLevel level, BlockPos pos) {
        RegionSavedData data = RegionSavedData.get(level);
        for (LockedRegion region : data.getRegions()) {
            if (region.accessPos.equals(pos)
                    || region.bounds.contains(Vec3.atCenterOf(pos))) {
                return region;
            }
        }
        return null;
    }

    public static boolean canAccess(ServerLevel level, BlockPos pos, UUID playerId) {
        LockedRegion region = getRegionAt(level, pos);
        return region == null || region.canAccess(playerId);
    }

    public static boolean isAccessBarrel(LockedRegion region, BlockPos pos) {
        return region.accessPos.equals(pos);
    }
}
