package com.axion.regionlock.event;

import com.axion.regionlock.RegionLock;
import com.axion.regionlock.data.LockedRegion;
import com.axion.regionlock.data.RegionSavedData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.event.level.ExplosionEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

@Mod.EventBusSubscriber(modid = RegionLock.MODID)
public class RegionProtectionEvents {
    private static final Map<UUID, Long> MESSAGE_COOLDOWN = new HashMap<>();
    private static final Map<GlobalPos, UUID> LAST_BARREL_USER = new HashMap<>();

    private static void deny(ServerPlayer player, String message) {
        player.displayClientMessage(Component.literal("§c" + message), true);
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END
                || !(event.player instanceof ServerPlayer player)) return;

        RegionSavedData data = RegionSavedData.get(player.serverLevel());
        for (LockedRegion region : data.getRegions()) {
            if (region.canAccess(player.getUUID())
                    || !region.bounds.inflate(0.15).intersects(player.getBoundingBox())) {
                continue;
            }

            Vec3 center = region.bounds.getCenter();
            Vec3 away = player.position().subtract(center);
            double dx = away.x;
            double dz = away.z;
            double length = Math.sqrt(dx * dx + dz * dz);
            if (length < 0.001) {
                dx = 1.0;
                dz = 0.0;
                length = 1.0;
            }

            player.setDeltaMovement(dx / length * 0.65, 0.15, dz / length * 0.65);
            player.hurtMarked = true;

            long now = player.serverLevel().getGameTime();
            if (now - MESSAGE_COOLDOWN.getOrDefault(player.getUUID(), -100L) > 40) {
                player.displayClientMessage(Component.literal(
                        "§cVùng [" + region.name + "] đang khóa. Nộp "
                                + region.requiredCount + " " + region.requiredItem
                                + " vào thùng để được vào."
                ), true);
                MESSAGE_COOLDOWN.put(player.getUUID(), now);
            }
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onBreak(BlockEvent.BreakEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level)
                || !(event.getPlayer() instanceof ServerPlayer player)) return;
        BlockPos pos = event.getPos();

        // Check payment-barrel coordinates directly before any region/bounds lookup.
        // This prevents accessPos being missed when the barrel is outside the claim AABB.
        for (LockedRegion locked : RegionSavedData.get(level).getRegions()) {
            if (locked.accessPos.equals(pos)) {
                if (!locked.owner.equals(player.getUUID())) {
                    event.setCanceled(true);
                    deny(player, "Rương thanh toán được bảo vệ, chỉ chủ vùng mới có thể phá!");
                    return;
                }
                RegionSavedData.get(level).removeRegion(locked);
                player.displayClientMessage(Component.literal(
                        "§eĐã phá rương và gỡ khóa vùng [" + locked.name + "]."
                ), true);
                return;
            }
        }

        LockedRegion region = ProtectionService.getRegionAt(level, pos);
        if (region == null) return;

        if (ProtectionService.isAccessBarrel(region, pos)) {
            if (!region.owner.equals(player.getUUID())) {
                event.setCanceled(true);
                deny(player, "Chỉ chủ vùng mới được phá thùng thanh toán!");
                return;
            }

            RegionSavedData.get(level).removeRegion(region);
            player.displayClientMessage(Component.literal(
                    "§eĐã phá thùng và gỡ khóa vùng [" + region.name + "]."
            ), true);
            return;
        }

        if (!region.canAccess(player.getUUID())) {
            event.setCanceled(true);
            deny(player, "Bạn không có quyền phá block trong vùng này!");
        }
    }

    @SubscribeEvent
    public static void onPlace(BlockEvent.EntityPlaceEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level)
                || !(event.getEntity() instanceof ServerPlayer player)) return;

        if (!ProtectionService.canAccess(level, event.getPos(), player.getUUID())) {
            event.setCanceled(true);
            deny(player, "Bạn không có quyền đặt block trong vùng này!");
        }
    }

    @SubscribeEvent
    public static void onInteract(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getEntity() instanceof ServerPlayer player)
                || !(event.getLevel() instanceof ServerLevel level)) return;

        BlockPos pos = event.getPos();
        LockedRegion region = ProtectionService.getRegionAt(level, pos);
        if (region == null) return;

        // The payment barrel must remain usable by everyone.
        if (ProtectionService.isAccessBarrel(region, pos)) {
            LAST_BARREL_USER.put(
                    GlobalPos.of(level.dimension(), pos),
                    player.getUUID()
            );
            return;
        }

        if (!region.canAccess(player.getUUID())) {
            event.setCanceled(true);
            deny(player, "Bạn chưa được cấp quyền tương tác trong vùng này!");
        }
    }

    @SubscribeEvent
    public static void onExplosionDetonate(ExplosionEvent.Detonate event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;

        RegionSavedData data = RegionSavedData.get(level);
        Iterator<BlockPos> iterator = event.getAffectedBlocks().iterator();

        while (iterator.hasNext()) {
            BlockPos pos = iterator.next();
            for (LockedRegion region : data.getRegions()) {
                boolean isPaymentBarrel = region.accessPos.equals(pos);
                boolean isInsideRegion = region.bounds.contains(Vec3.atCenterOf(pos));
                if (isPaymentBarrel || isInsideRegion) {
                    iterator.remove();
                    break;
                }
            }
        }
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.LevelTickEvent event) {
        if (event.phase != TickEvent.Phase.END || event.level.isClientSide) return;
        if (!(event.level instanceof ServerLevel level)) return;

        RegionSavedData data = RegionSavedData.get(level);
        for (LockedRegion region : data.getRegions()) {
            if (!level.getBlockState(region.accessPos).is(Blocks.BARREL)) continue;

            var blockEntity = level.getBlockEntity(region.accessPos);
            if (!(blockEntity instanceof Container container)) continue;

            Item target = net.minecraft.core.registries.BuiltInRegistries.ITEM.get(region.requiredItem);
            if (target == null || target == Items.AIR) continue;

            int matching = 0;
            for (int slot = 0; slot < container.getContainerSize(); slot++) {
                ItemStack stack = container.getItem(slot);
                if (stack.is(target)) matching += stack.getCount();
            }
            if (matching < region.requiredCount) continue;

            GlobalPos key = GlobalPos.of(level.dimension(), region.accessPos);
            UUID payerId = LAST_BARREL_USER.get(key);
            if (payerId == null || region.canAccess(payerId)) continue;

            Player candidate = level.getPlayerByUUID(payerId);
            if (candidate == null
                    || candidate.distanceToSqr(Vec3.atCenterOf(region.accessPos)) > 64.0) {
                continue;
            }

            int remaining = region.requiredCount;
            for (int slot = 0; slot < container.getContainerSize() && remaining > 0; slot++) {
                ItemStack stack = container.getItem(slot);
                if (!stack.is(target)) continue;

                int amount = Math.min(remaining, stack.getCount());
                stack.shrink(amount);
                remaining -= amount;
            }
            if (remaining != 0) continue;

            container.setChanged();
            region.unlockedPlayers.add(candidate.getUUID());
            LAST_BARREL_USER.remove(key);
            data.setDirty();
            candidate.displayClientMessage(
                    Component.literal("§aĐã mở khóa vùng: " + region.name), false
            );
        }
    }
}
