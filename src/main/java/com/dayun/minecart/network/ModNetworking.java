package com.dayun.minecart.network;

import com.dayun.minecart.DayunMod;
import com.dayun.minecart.entity.DayunHeavyMinecartEntity;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

/** 客户端 -> 服务端输入包（Fabric 通道）。HUD、音效与粒子走原版通道，无需自定义 S2C 包。 */
public final class ModNetworking {
    public static final ResourceLocation DRIVE = DayunMod.id("drive");
    public static final ResourceLocation ACTION = DayunMod.id("action");

    private ModNetworking() {}

    public static void register() {
        ServerPlayNetworking.registerGlobalReceiver(DRIVE, (server, player, handler, buf, sender) -> {
            byte mask = buf.readByte();
            boolean f = (mask & 1) != 0;
            boolean b = (mask & 2) != 0;
            boolean l = (mask & 4) != 0;
            boolean r = (mask & 8) != 0;
            server.execute(() -> {
                if (player.getVehicle() instanceof DayunHeavyMinecartEntity cart) {
                    cart.setInput(f, b, l, r);
                }
            });
        });

        ServerPlayNetworking.registerGlobalReceiver(ACTION, (server, player, handler, buf, sender) -> {
            byte action = buf.readByte();
            server.execute(() -> {
                if (player.getVehicle() instanceof DayunHeavyMinecartEntity cart) {
                    if (action == ActionPacket.JUMP) cart.tryJump(player);
                    else if (action == ActionPacket.NITRO) cart.tryNitro(player);
                }
            });
        });
    }

    public static void sendDriveInput(boolean forward, boolean backward, boolean left, boolean right) {
        FriendlyByteBuf buf = PacketByteBufs.create();
        byte mask = 0;
        if (forward) mask |= 1;
        if (backward) mask |= 2;
        if (left) mask |= 4;
        if (right) mask |= 8;
        buf.writeByte(mask);
        ClientPlayNetworking.send(DRIVE, buf);
    }

    public static void sendAction(byte action) {
        FriendlyByteBuf buf = PacketByteBufs.create();
        buf.writeByte(action);
        ClientPlayNetworking.send(ACTION, buf);
    }

    public static final class ActionPacket {
        public static final byte JUMP = 1;
        public static final byte NITRO = 2;

        private ActionPacket() {}
    }
}
