package com.dayun.minecart.client;

import com.dayun.minecart.DayunMod;
import com.dayun.minecart.entity.DayunHeavyMinecartEntity;
import com.dayun.minecart.network.ModNetworking;
import com.mojang.blaze3d.vertex.PoseStack;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MinecartRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.lwjgl.glfw.GLFW;

/** 客户端键位、输入发包与原版材质渲染。 */
public final class ClientSetup implements ClientModInitializer {
    public static final String CATEGORY = "key.categories.dayun";

    public static final KeyMapping KEY_FORWARD = new KeyMapping("key.dayun.forward", GLFW.GLFW_KEY_W, CATEGORY);
    public static final KeyMapping KEY_BACKWARD = new KeyMapping("key.dayun.backward", GLFW.GLFW_KEY_S, CATEGORY);
    public static final KeyMapping KEY_LEFT = new KeyMapping("key.dayun.left", GLFW.GLFW_KEY_A, CATEGORY);
    public static final KeyMapping KEY_RIGHT = new KeyMapping("key.dayun.right", GLFW.GLFW_KEY_D, CATEGORY);
    public static final KeyMapping KEY_JUMP = new KeyMapping("key.dayun.jump", GLFW.GLFW_KEY_SPACE, CATEGORY);
    public static final KeyMapping KEY_NITRO = new KeyMapping("key.dayun.nitro", GLFW.GLFW_KEY_R, CATEGORY);

    private static boolean lastForward, lastBackward, lastLeft, lastRight;
    private static int tickCounter;

    @Override
    public void onInitializeClient() {
        KeyBindingHelper.registerKeyBinding(KEY_FORWARD);
        KeyBindingHelper.registerKeyBinding(KEY_BACKWARD);
        KeyBindingHelper.registerKeyBinding(KEY_LEFT);
        KeyBindingHelper.registerKeyBinding(KEY_RIGHT);
        KeyBindingHelper.registerKeyBinding(KEY_JUMP);
        KeyBindingHelper.registerKeyBinding(KEY_NITRO);

        EntityRendererRegistry.register(DayunMod.HEAVY_MINECART, DayunMinecartRenderer::new);
        ClientTickEvents.END_CLIENT_TICK.register(ClientSetup::onClientTick);
    }

    private static void onClientTick(Minecraft mc) {
        if (mc.player == null || !(mc.player.getVehicle() instanceof DayunHeavyMinecartEntity)) {
            lastForward = lastBackward = lastLeft = lastRight = false;
            return;
        }
        boolean f = KEY_FORWARD.isDown();
        boolean b = KEY_BACKWARD.isDown();
        boolean l = KEY_LEFT.isDown();
        boolean r = KEY_RIGHT.isDown();
        if (f != lastForward || b != lastBackward || l != lastLeft || r != lastRight || (tickCounter++ % 2 == 0)) {
            ModNetworking.sendDriveInput(f, b, l, r);
            lastForward = f;
            lastBackward = b;
            lastLeft = l;
            lastRight = r;
        }
        if (KEY_JUMP.consumeClick()) {
            ModNetworking.sendAction(ModNetworking.ActionPacket.JUMP);
        }
        if (KEY_NITRO.consumeClick()) {
            ModNetworking.sendAction(ModNetworking.ActionPacket.NITRO);
        }
    }

    /** 复用原版矿车模型与贴图，仅放大体量并用原版方块显示档位，纯原版客户端无需任何额外资源包。 */
    public static class DayunMinecartRenderer extends MinecartRenderer<DayunHeavyMinecartEntity> {
        public DayunMinecartRenderer(EntityRendererProvider.Context context) {
            super(context, ModelLayers.MINECART);
        }

        @Override
        public void render(DayunHeavyMinecartEntity entity, float yaw, float partialTick,
                           PoseStack poseStack, MultiBufferSource buffers, int packedLight) {
            poseStack.pushPose();
            poseStack.scale(1.28F, 1.2F, 1.28F);
            super.render(entity, yaw, partialTick, poseStack, buffers, packedLight);
            poseStack.popPose();

            int tier = entity.getTier();
            BlockState badge = switch (tier) {
                case 1 -> Blocks.GOLD_BLOCK.defaultBlockState();
                case 2 -> Blocks.NETHERITE_BLOCK.defaultBlockState();
                default -> Blocks.IRON_BLOCK.defaultBlockState();
            };
            poseStack.pushPose();
            poseStack.translate(0.0D, 0.92D, 0.0D);
            poseStack.scale(0.44F, 0.26F, 0.44F);
            Minecraft.getInstance().getBlockRenderer()
                    .renderSingleBlock(badge, poseStack, buffers, packedLight, OverlayTexture.NO_OVERLAY);
            poseStack.popPose();
        }
    }
}
