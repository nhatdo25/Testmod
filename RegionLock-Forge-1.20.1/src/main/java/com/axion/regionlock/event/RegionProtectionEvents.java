package com.axion.regionlock.event;

import com.axion.regionlock.RegionLock;
import com.axion.regionlock.data.LockedRegion;
import com.axion.regionlock.data.RegionSavedData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

@Mod.EventBusSubscriber(modid = RegionLock.MODID)
public class RegionProtectionEvents {
    private static final Map<UUID, Long> MESSAGE_COOLDOWN = new HashMap<>();
    private static final Map<GlobalPos, UUID> LAST_BARREL_USER = new HashMap<>();

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer player)) return;
        RegionSavedData data = RegionSavedData.get(player.serverLevel());

        for (LockedRegion region : data.getRegions()) {
            if (!region.canAccess(player.getUUID()) && region.bounds.inflate(0.15).intersects(player.getBoundingBox())) {
                Vec3 center = region.bounds.getCenter();
                Vec3 away = player.position().subtract(center);
                double dx = away.x, dz = away.z;
                double len = Math.sqrt(dx * dx + dz * dz);
                if (len < 0.001) { dx = 1; dz = 0; len = 1; }
                player.setDeltaMovement(dx / len * 0.65, 0.15, dz / len * 0.65);
                player.hurtMarked = true;
                long now = player.serverLevel().getGameTime();
                if (now - MESSAGE_COOLDOWN.getOrDefault(player.getUUID(), -100L) > 40) {
                    player.displayClientMessage(Component.literal("§cVùng [" + region.name + "] đang khóa. Nộp "
                            + region.requiredCount + " " + region.requiredItem + " vào thùng để được vào."), true);
                    MESSAGE_COOLDOWN.put(player.getUUID(), now);
                }
            }
        }
    }

    @SubscribeEvent
    public static void onBreak(BlockEvent.BreakEvent event) {
        if (!(event.getPlayer() instanceof ServerPlayer player)) return;
        for (LockedRegion region : RegionSavedData.get(player.serverLevel()).getRegions()) {
            boolean protectedPos = region.bounds.contains(Vec3.atCenterOf(event.getPos()))
                    || region.accessPos.equals(event.getPos());
            if (protectedPos && !region.canAccess(player.getUUID())) {
                event.setCanceled(true);
                player.displayClientMessage(Component.literal("§cBạn không có quyền phá block trong vùng này."), true);
            }
        }
    }

    @SubscribeEvent
    public static void onPlace(BlockEvent.EntityPlaceEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        for (LockedRegion region : RegionSavedData.get(player.serverLevel()).getRegions()) {
            if (region.bounds.contains(Vec3.atCenterOf(event.getPos())) && !region.canAccess(player.getUUID())) {
                event.setCanceled(true);
            }
        }
    }

    @SubscribeEvent
    public static void onInteract(PlayerInteractEvent.RightClickBlock event) {
        Player player = event.getEntity();
        if (!(player instanceof ServerPlayer serverPlayer)) return;
        BlockPos pos = event.getPos();
        RegionSavedData data = RegionSavedData.get(serverPlayer.serverLevel());

        LockedRegion chestRegion = data.getAt(pos);
        if (chestRegion != null) {
            if (event.getLevel() instanceof net.minecraft.server.level.ServerLevel serverLevel) {
                LAST_BARREL_USER.put(GlobalPos.of(serverLevel.dimension(), pos), serverPlayer.getUUID());
            }
            // The access barrel remains usable by everyone for payment; do not cancel.
            return;
        }

        for (LockedRegion region : data.getRegions()) {
            if (region.bounds.contains(Vec3.atCenterOf(pos)) && !region.canAccess(player.getUUID())) {
                event.setCanceled(true);
                player.displayClientMessage(Component.literal("§cBạn chưa được cấp quyền vào vùng này."), true);
                return;
            }
        }
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.LevelTickEvent event) {
        if (event.phase != TickEvent.Phase.END || event.level.isClientSide) return;
        if (!(event.level instanceof net.minecraft.server.level.ServerLevel level)) return;
        RegionSavedData data = RegionSavedData.get(level);
        for (LockedRegion region : data.getRegions()) {
            if (!level.getBlockState(region.accessPos).is(Blocks.BARREL)) continue;
            var be = level.getBlockEntity(region.accessPos);
            if (!(be instanceof Container container)) continue;
            int matching = 0;
            net.minecraft.world.item.Item target = net.minecraft.core.registries.BuiltInRegistries.ITEM.get(region.requiredItem);
            if (target == null || target == net.minecraft.world.item.Items.AIR) continue;
            for (int i = 0; i < container.getContainerSize(); i++) {
                ItemStack stack = container.getItem(i);
                if (stack.is(target)) matching += stack.getCount();
            }
            if (matching < region.requiredCount) continue;

            // Only the player who most recently interacted with this barrel can receive this payment.
            GlobalPos key = GlobalPos.of(level.dimension(), region.accessPos);
            UUID payerId = LAST_BARREL_USER.get(key);
            if (payerId == null || region.canAccess(payerId)) continue;
            Player candidate = level.getPlayerByUUID(payerId);
            if (candidate == null || candidate.distanceToSqr(Vec3.atCenterOf(region.accessPos)) > 64.0) continue;

            int remaining = region.requiredCount;
            for (int i = 0; i < container.getContainerSize() && remaining > 0; i++) {
                ItemStack stack = container.getItem(i);
                if (!stack.is(target)) continue;
                int take = Math.min(remaining, stack.getCount());
                stack.shrink(take);
                remaining -= take;
            }
            container.setChanged();
            region.unlockedPlayers.add(candidate.getUUID());
            LAST_BARREL_USER.remove(key);
            data.setDirty();
            candidate.displayClientMessage(Component.literal("§aĐã mở khóa vùng: " + region.name), false);
        }
    }
}
