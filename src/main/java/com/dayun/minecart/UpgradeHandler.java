package com.dayun.minecart;

import com.dayun.minecart.entity.DayunHeavyMinecartEntity;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.Minecart;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/** M1：铁锭 + 活塞右键升级原版矿车。 */
public final class UpgradeHandler {
    private UpgradeHandler() {}

    public static InteractionResult onEntityInteract(Player player, Level level, InteractionHand hand,
                                                      Entity target, @Nullable EntityHitResult hitResult) {
        if (level.isClientSide || player.isShiftKeyDown()) return InteractionResult.PASS;
        if (!(target instanceof Minecart old) || old instanceof DayunHeavyMinecartEntity) {
            return InteractionResult.PASS;
        }

        int ironCost = ModConfigs.UPGRADE_IRON_COST.get();
        int pistonCost = ModConfigs.UPGRADE_PISTON_COST.get();
        if (countItems(player, Items.IRON_INGOT) < ironCost
                || countItems(player, Items.PISTON) < pistonCost) {
            player.displayClientMessage(Component.literal(
                    "§e升级需要：铁锭 ×" + ironCost + " + 活塞 ×" + pistonCost), true);
            return InteractionResult.PASS;
        }

        if (!player.isCreative()) {
            consumeItems(player, Items.IRON_INGOT, ironCost);
            consumeItems(player, Items.PISTON, pistonCost);
        }

        List<Entity> passengers = new ArrayList<>(old.getPassengers());
        Component customName = old.getCustomName();
        DayunHeavyMinecartEntity cart = new DayunHeavyMinecartEntity(DayunMod.HEAVY_MINECART, old.level());
        cart.moveTo(old.getX(), old.getY(), old.getZ(), old.getYRot(), old.getXRot());
        cart.setDeltaMovement(old.getDeltaMovement());
        cart.setTier(0);
        cart.setOwnerUUID(player.getUUID());
        if (customName != null) cart.setCustomName(customName);
        old.discard();
        old.level().addFreshEntity(cart);
        for (Entity passenger : passengers) {
            passenger.startRiding(cart, true);
        }

        player.playSound(SoundEvents.ANVIL_USE, 1.0F, 0.9F);
        player.displayClientMessage(Component.literal("§a大运重型矿车·普通档 已就绪！§7 W加速 / S刹车 / 空格跳 / R氮气"), true);
        return InteractionResult.SUCCESS;
    }

    private static int countItems(Player player, Item item) {
        int count = 0;
        for (ItemStack stack : player.getInventory().items) {
            if (stack.is(item)) count += stack.getCount();
        }
        return count;
    }

    private static void consumeItems(Player player, Item item, int amount) {
        for (ItemStack stack : player.getInventory().items) {
            if (amount <= 0) break;
            if (!stack.is(item)) continue;
            int take = Math.min(amount, stack.getCount());
            stack.shrink(take);
            amount -= take;
        }
        player.containerMenu.broadcastChanges();
    }
}
