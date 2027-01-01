package com.dayun.minecart.command;

import com.dayun.minecart.ModConfigs;
import com.dayun.minecart.entity.DayunHeavyMinecartEntity;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.UUID;

/** /up、/goto、/dayun 指令，统一 OP 权限与冷却保护。 */
public final class ModCommands {
    private ModCommands() {}

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        int perm = ModConfigs.COMMAND_PERMISSION_LEVEL.get();

        dispatcher.register(Commands.literal("up")
                .requires(src -> src.hasPermission(perm))
                .executes(ctx -> up(ctx.getSource(), -1))
                .then(Commands.argument("tier", IntegerArgumentType.integer(0, 2))
                        .executes(ctx -> up(ctx.getSource(), IntegerArgumentType.getInteger(ctx, "tier")))));

        dispatcher.register(Commands.literal("goto")
                .requires(src -> src.hasPermission(perm))
                .then(Commands.literal("stop")
                        .executes(ctx -> stopGoto(ctx.getSource())))
                .then(Commands.argument("target", EntityArgument.player())
                        .executes(ctx -> gotoPlayer(ctx.getSource(), EntityArgument.getPlayer(ctx, "target")))));

        dispatcher.register(Commands.literal("dayun")
                .requires(src -> src.hasPermission(perm))
                .then(Commands.literal("reset").executes(ctx -> reset(ctx.getSource())))
                .then(Commands.literal("status").executes(ctx -> status(ctx.getSource())))
                .then(Commands.literal("whitelist")
                        .then(Commands.literal("add")
                                .then(Commands.argument("player", EntityArgument.player())
                                        .executes(ctx -> whitelist(ctx.getSource(), EntityArgument.getPlayer(ctx, "player"), true))))
                        .then(Commands.literal("remove")
                                .then(Commands.argument("player", EntityArgument.player())
                                        .executes(ctx -> whitelist(ctx.getSource(), EntityArgument.getPlayer(ctx, "player"), false))))
                        .then(Commands.literal("list").executes(ctx -> listWhitelist(ctx.getSource())))));
    }

    private static int up(CommandSourceStack source, int requestedTier) {
        DayunHeavyMinecartEntity cart = findCart(source);
        if (cart == null) {
            fail(source, "请先乘坐大运重型矿车，或准星对准 8 格内的矿车");
            return 0;
        }
        long now = cart.level().getGameTime();
        if (now < cart.getUpCooldownEnd()) {
            fail(source, String.format("/up 冷却中，还需 %.1f 秒", (cart.getUpCooldownEnd() - now) / 20.0));
            return 0;
        }
        int current = cart.getTier();
        int next = requestedTier < 0 ? Math.min(current + 1, 2) : requestedTier;
        if (next == current) {
            if (requestedTier < 0) fail(source, "已达最高档位（无敌档）");
            else source.sendSuccess(() -> Component.literal("§e大运矿车已处于 " + ModConfigs.tierName(current)), false);
            return requestedTier < 0 ? 0 : 1;
        }
        if (requestedTier >= 0 && requestedTier > current + 1) {
            fail(source, "请逐级升档，不能跳过档位");
            return 0;
        }
        cart.setTier(next);
        cart.setUpCooldownEnd(now + (long) (ModConfigs.UP_COOLDOWN.get() * 20));
        cart.playTierEffect();
        source.sendSuccess(() -> Component.literal("§a大运矿车升级至「" + ModConfigs.tierName(next) + "」"), false);
        return 1;
    }

    private static int gotoPlayer(CommandSourceStack source, ServerPlayer target) {
        DayunHeavyMinecartEntity cart = findCart(source);
        if (cart == null) {
            fail(source, "请先乘坐大运重型矿车，或准星对准 8 格内的矿车");
            return 0;
        }
        if (target.isCreative() || target.isSpectator()) {
            fail(source, "目标玩家处于创造或旁观模式，无法追踪");
            return 0;
        }
        long now = cart.level().getGameTime();
        if (now < cart.getGotoCooldownEnd()) {
            fail(source, String.format("/goto 冷却中，还需 %.1f 秒", (cart.getGotoCooldownEnd() - now) / 20.0));
            return 0;
        }
        cart.startAutopilot(target);
        source.sendSuccess(() -> Component.literal("§c已锁定目标 " + target.getGameProfile().getName() + "，自动冲撞启动（10 秒冷却）"), false);
        return 1;
    }

    private static int stopGoto(CommandSourceStack source) {
        DayunHeavyMinecartEntity cart = findCart(source);
        if (cart == null) {
            fail(source, "未找到大运重型矿车");
            return 0;
        }
        cart.stopAutopilot();
        source.sendSuccess(() -> Component.literal("§e已停止自动追踪"), false);
        return 1;
    }

    private static int reset(CommandSourceStack source) {
        DayunHeavyMinecartEntity cart = findCart(source);
        if (cart == null) {
            fail(source, "未找到大运重型矿车");
            return 0;
        }
        cart.resetAll();
        source.sendSuccess(() -> Component.literal("§e已降回普通档并清除全部冷却"), false);
        return 1;
    }

    private static int status(CommandSourceStack source) {
        DayunHeavyMinecartEntity cart = findCart(source);
        if (cart == null) {
            fail(source, "未找到大运重型矿车");
            return 0;
        }
        source.sendSuccess(() -> Component.literal(String.format(
                "§b大运状态：%s | %.1f 格/秒 | 氮气 %d tick | /goto 冷却 %.1f 秒",
                ModConfigs.tierName(cart.getTier()), cart.getSpeedBps(),
                cart.getNitroRemainingTicks(),
                Math.max(0, cart.getGotoCooldownEnd() - cart.level().getGameTime()) / 20.0)), false);
        return 1;
    }

    private static int whitelist(CommandSourceStack source, ServerPlayer player, boolean add) {
        UUID uuid = player.getUUID();
        String name = player.getGameProfile().getName();
        boolean changed = add ? DayunHeavyMinecartEntity.addFriend(uuid, name)
                : DayunHeavyMinecartEntity.removeFriend(uuid, name);
        source.sendSuccess(() -> Component.literal(changed
                ? (add ? "§a已将 " + name + " 加入友军白名单" : "§e已将 " + name + " 移出友军白名单")
                : "§7名单未变化"), false);
        return changed ? 1 : 0;
    }

    private static int listWhitelist(CommandSourceStack source) {
        source.sendSuccess(() -> Component.literal("§b友军白名单：" + DayunHeavyMinecartEntity.getFriendDisplay()), false);
        return 1;
    }

    static DayunHeavyMinecartEntity findCart(CommandSourceStack source) {
        if (!(source.getEntity() instanceof ServerPlayer player)) return null;
        if (player.getVehicle() instanceof DayunHeavyMinecartEntity riding) return riding;

        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getLookAngle();
        DayunHeavyMinecartEntity best = null;
        double bestDist = 8.0;
        for (DayunHeavyMinecartEntity cart : player.level().getEntitiesOfClass(
                DayunHeavyMinecartEntity.class, new AABB(eye, eye).inflate(8.0))) {
            Vec3 to = cart.position().add(0, 0.7, 0).subtract(eye);
            double dist = to.length();
            if (dist > 8.0 || dist >= bestDist || to.normalize().dot(look) < 0.7) continue;
            best = cart;
            bestDist = dist;
        }
        return best;
    }

    private static void fail(CommandSourceStack source, String message) {
        source.sendFailure(Component.literal("§c" + message));
    }
}
