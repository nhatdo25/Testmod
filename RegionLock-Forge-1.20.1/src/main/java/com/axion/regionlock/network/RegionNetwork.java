package com.axion.regionlock.network;

import com.axion.regionlock.RegionLock;
import com.axion.regionlock.data.LockedRegion;
import com.axion.regionlock.data.RegionSavedData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.function.Supplier;

public final class RegionNetwork {
    private static final String PROTOCOL = "1";
    private static SimpleChannel CHANNEL;
    private static int id;

    private RegionNetwork() {}

    public static void register() {
        CHANNEL = NetworkRegistry.newSimpleChannel(
                new ResourceLocation(RegionLock.MODID, "main"),
                () -> PROTOCOL, PROTOCOL::equals, PROTOCOL::equals);
        CHANNEL.messageBuilder(CreateRegionPacket.class, id++)
                .encoder(CreateRegionPacket::encode)
                .decoder(CreateRegionPacket::decode)
                .consumerMainThread(CreateRegionPacket::handle)
                .add();
    }

    public static void sendToServer(Object packet) {
        CHANNEL.sendToServer(packet);
    }

    public static class CreateRegionPacket {
        private final String name, itemId;
        private final int width, height, length, count;
        private final double hitX, hitY, hitZ;

        public CreateRegionPacket(String name, int width, int height, int length,
                                  String itemId, int count, Vec3 target) {
            this.name = name;
            this.width = width;
            this.height = height;
            this.length = length;
            this.itemId = itemId;
            this.count = count;
            this.hitX = target.x;
            this.hitY = target.y;
            this.hitZ = target.z;
        }

        static void encode(CreateRegionPacket p, FriendlyByteBuf b) {
            b.writeUtf(p.name, 48);
            b.writeVarInt(p.width); b.writeVarInt(p.height); b.writeVarInt(p.length);
            b.writeUtf(p.itemId, 128); b.writeVarInt(p.count);
            b.writeDouble(p.hitX); b.writeDouble(p.hitY); b.writeDouble(p.hitZ);
        }

        static CreateRegionPacket decode(FriendlyByteBuf b) {
            return new CreateRegionPacket(b.readUtf(48), b.readVarInt(), b.readVarInt(),
                    b.readVarInt(), b.readUtf(128), b.readVarInt(),
                    new Vec3(b.readDouble(), b.readDouble(), b.readDouble()));
        }

        static void handle(CreateRegionPacket p, Supplier<NetworkEvent.Context> ctx) {
            NetworkEvent.Context context = ctx.get();
            ServerPlayer player = context.getSender();
            if (player == null) return;
            context.enqueueWork(() -> create(player, p));
            context.setPacketHandled(true);
        }

        private static void create(ServerPlayer player, CreateRegionPacket p) {
            if (p.width < 1 || p.width > 128 || p.height < 1 || p.height > 128
                    || p.length < 1 || p.length > 128 || p.count < 1 || p.count > 64000) {
                player.displayClientMessage(Component.literal("§cThông số vùng không hợp lệ."), true);
                return;
            }
            String cleanName = p.name.trim();
            if (cleanName.isEmpty()) cleanName = "Vùng của " + player.getName().getString();
            ResourceLocation itemKey = ResourceLocation.tryParse(p.itemId);
            if (itemKey == null || !BuiltInRegistries.ITEM.containsKey(itemKey)
                    || BuiltInRegistries.ITEM.get(itemKey) == Items.AIR) {
                player.displayClientMessage(Component.literal("§cID vật phẩm không hợp lệ."), true);
                return;
            }

            Vec3 eye = player.getEyePosition();
            Vec3 direction = player.getLookAngle();
            Vec3 target = eye.add(direction.scale(5.0));
            if (eye.distanceTo(target) > 6.0 || Math.abs(target.x - p.hitX) > 0.25
                    || Math.abs(target.y - p.hitY) > 0.25 || Math.abs(target.z - p.hitZ) > 0.25) {
                player.displayClientMessage(Component.literal("§cVị trí xem trước đã thay đổi, hãy thử lại."), true);
                return;
            }

            BlockPos center = BlockPos.containing(target);
            int minX = center.getX() - p.width / 2;
            int minY = center.getY();
            int minZ = center.getZ() - p.length / 2;
            AABB bounds = new AABB(minX, minY, minZ,
                    minX + p.width, minY + p.height, minZ + p.length);
            if (bounds.minY < player.serverLevel().getMinBuildHeight()
                    || bounds.maxY > player.serverLevel().getMaxBuildHeight()) {
                player.displayClientMessage(Component.literal("§cVùng vượt giới hạn chiều cao thế giới."), true);
                return;
            }
            RegionSavedData data = RegionSavedData.get(player.serverLevel());
            if (data.intersects(bounds.inflate(1.0))) {
                player.displayClientMessage(Component.literal("§cVùng này chồng lấn với vùng đã khóa."), true);
                return;
            }

            BlockPos barrelPos = new BlockPos(minX - 1, minY, minZ);
            if (!player.serverLevel().getBlockState(barrelPos).canBeReplaced()
                    || !player.serverLevel().getBlockState(barrelPos.below()).isSolid()) {
                player.displayClientMessage(Component.literal("§cKhông thể đặt thùng khóa tại cạnh vùng."), true);
                return;
            }
            player.serverLevel().setBlock(barrelPos, Blocks.BARREL.defaultBlockState(), 3);
            LockedRegion region = new LockedRegion(cleanName, player.getUUID(), bounds, barrelPos,
                    itemKey, p.count);
            data.add(region);
            player.displayClientMessage(Component.literal("§aĐã khóa vùng: " + cleanName), false);
        }
    }
}
