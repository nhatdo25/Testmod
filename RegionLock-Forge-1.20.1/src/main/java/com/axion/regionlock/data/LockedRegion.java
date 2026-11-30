package com.axion.regionlock.data;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.AABB;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

public class LockedRegion {
    public final String name;
    public final UUID owner;
    public final AABB bounds;
    public final BlockPos accessPos;
    public final ResourceLocation requiredItem;
    public final int requiredCount;
    public final Set<UUID> unlockedPlayers = new HashSet<>();

    public LockedRegion(String name, UUID owner, AABB bounds, BlockPos accessPos,
                        ResourceLocation requiredItem, int requiredCount) {
        this.name = name;
        this.owner = owner;
        this.bounds = bounds;
        this.accessPos = accessPos.immutable();
        this.requiredItem = requiredItem;
        this.requiredCount = requiredCount;
    }

    public boolean canAccess(UUID id) {
        return owner.equals(id) || unlockedPlayers.contains(id);
    }

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putString("Name", name);
        tag.putUUID("Owner", owner);
        tag.putDouble("MinX", bounds.minX);
        tag.putDouble("MinY", bounds.minY);
        tag.putDouble("MinZ", bounds.minZ);
        tag.putDouble("MaxX", bounds.maxX);
        tag.putDouble("MaxY", bounds.maxY);
        tag.putDouble("MaxZ", bounds.maxZ);
        tag.putLong("AccessPos", accessPos.asLong());
        tag.putString("RequiredItem", requiredItem.toString());
        tag.putInt("RequiredCount", requiredCount);
        ListTag allowed = new ListTag();
        for (UUID id : unlockedPlayers) allowed.add(StringTag.valueOf(id.toString()));
        tag.put("Unlocked", allowed);
        return tag;
    }

    public static LockedRegion load(CompoundTag tag) {
        AABB box = new AABB(tag.getDouble("MinX"), tag.getDouble("MinY"), tag.getDouble("MinZ"),
                tag.getDouble("MaxX"), tag.getDouble("MaxY"), tag.getDouble("MaxZ"));
        ResourceLocation item = ResourceLocation.tryParse(tag.getString("RequiredItem"));
        if (item == null) throw new IllegalArgumentException("Invalid saved item id");
        LockedRegion region = new LockedRegion(tag.getString("Name"), tag.getUUID("Owner"), box,
                BlockPos.of(tag.getLong("AccessPos")), item, tag.getInt("RequiredCount"));
        ListTag list = tag.getList("Unlocked", Tag.TAG_STRING);
        for (int i = 0; i < list.size(); i++) {
            try { region.unlockedPlayers.add(UUID.fromString(list.getString(i))); }
            catch (IllegalArgumentException ignored) {}
        }
        return region;
    }
}
