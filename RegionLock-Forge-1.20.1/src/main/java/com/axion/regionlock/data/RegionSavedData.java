package com.axion.regionlock.data;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.AABB;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class RegionSavedData extends SavedData {
    private static final String DATA_NAME = "regionlock_regions";
    private final List<LockedRegion> regions = new ArrayList<>();

    public static RegionSavedData get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(RegionSavedData::load,
                RegionSavedData::new, DATA_NAME);
    }

    public List<LockedRegion> getRegions() {
        return Collections.unmodifiableList(regions);
    }

    public void add(LockedRegion region) {
        regions.add(region);
        setDirty();
    }

    public boolean removeRegion(LockedRegion region) {
        boolean removed = regions.remove(region);
        if (removed) setDirty();
        return removed;
    }

    public LockedRegion getAt(BlockPos pos) {
        for (LockedRegion region : regions) {
            if (region.accessPos.equals(pos)) return region;
        }
        return null;
    }

    public boolean intersects(AABB box) {
        for (LockedRegion region : regions) {
            if (region.bounds.intersects(box)) return true;
        }
        return false;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        ListTag list = new ListTag();
        for (LockedRegion region : regions) list.add(region.save());
        tag.put("Regions", list);
        return tag;
    }

    public static RegionSavedData load(CompoundTag tag) {
        RegionSavedData data = new RegionSavedData();
        ListTag list = tag.getList("Regions", 10);
        for (int i = 0; i < list.size(); i++) {
            try {
                data.regions.add(LockedRegion.load(list.getCompound(i)));
            } catch (RuntimeException ignored) {
            }
        }
        return data;
    }
}
