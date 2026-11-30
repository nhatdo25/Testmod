package com.axion.regionlock.client;

import com.axion.regionlock.RegionLock;
import com.axion.regionlock.network.RegionNetwork;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.client.settings.KeyConflictContext;
import org.lwjgl.glfw.GLFW;

@Mod.EventBusSubscriber(modid = RegionLock.MODID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
public class RegionClient {
    public static KeyMapping OPEN_CONFIG;
    public static KeyMapping CONFIRM_LOCK;
    public static boolean previewing;
    public static String name = "Vùng khóa";
    public static int width = 5, height = 5, length = 5, count = 1;
    public static String itemId = "minecraft:diamond";

    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent event) {}

    @SubscribeEvent
    public static void registerKeys(RegisterKeyMappingsEvent event) {
        OPEN_CONFIG = new KeyMapping("key.regionlock.config", KeyConflictContext.IN_GAME,
                com.mojang.blaze3d.platform.InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_K, "key.categories.regionlock");
        CONFIRM_LOCK = new KeyMapping("key.regionlock.confirm", KeyConflictContext.IN_GAME,
                com.mojang.blaze3d.platform.InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_J, "key.categories.regionlock");
        event.register(OPEN_CONFIG);
        event.register(CONFIRM_LOCK);
    }

    @Mod.EventBusSubscriber(modid = RegionLock.MODID, value = Dist.CLIENT)
    public static class ClientEvents {
        @SubscribeEvent
        public static void onClientTick(TickEvent.ClientTickEvent event) {
            if (event.phase != TickEvent.Phase.END) return;
            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null || mc.level == null) return;
            if (OPEN_CONFIG != null && OPEN_CONFIG.consumeClick()) mc.setScreen(new RegionConfigScreen());
            if (CONFIRM_LOCK != null && CONFIRM_LOCK.consumeClick() && previewing) {
                Vec3 target = mc.player.getEyePosition().add(mc.player.getLookAngle().scale(5.0));
                RegionNetwork.sendToServer(new RegionNetwork.CreateRegionPacket(
                        name, width, height, length, itemId, count, target));
                previewing = false;
            }
        }

        @SubscribeEvent
        public static void renderPreview(RenderLevelStageEvent event) {
            if (!previewing || event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) return;
            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null) return;
            Vec3 target = mc.player.getEyePosition(1.0F).add(mc.player.getLookAngle().scale(5.0));
            net.minecraft.core.BlockPos c = net.minecraft.core.BlockPos.containing(target);
            int x = c.getX() - width / 2, y = c.getY(), z = c.getZ() - length / 2;
            AABB box = new AABB(x, y, z, x + width, y + height, z + length);
            Vec3 cam = mc.gameRenderer.getMainCamera().getPosition();
            PoseStack pose = event.getPoseStack();
            pose.pushPose();
            pose.translate(-cam.x, -cam.y, -cam.z);
            var buffer = mc.renderBuffers().bufferSource().getBuffer(RenderType.lines());
            LevelRenderer.renderLineBox(pose, buffer, box, 0.0F, 1.0F, 0.8F, 1.0F);
            pose.popPose();
            mc.renderBuffers().bufferSource().endBatch(RenderType.lines());
        }
    }
}
