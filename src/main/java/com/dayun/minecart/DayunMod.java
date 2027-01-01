package com.dayun.minecart;

import com.dayun.minecart.command.ModCommands;
import com.dayun.minecart.entity.DayunHeavyMinecartEntity;
import com.dayun.minecart.network.ModNetworking;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;

/** 大运重型矿车 · Fabric 1.20.1 入口点。 */
public class DayunMod implements ModInitializer {
    public static final String MODID = "dayun";

    public static final ResourceKey<DamageType> RAM =
            ResourceKey.create(Registries.DAMAGE_TYPE, id("ram"));
    public static final ResourceKey<DamageType> RAM_PIERCE =
            ResourceKey.create(Registries.DAMAGE_TYPE, id("ram_pierce"));

    public static final EntityType<DayunHeavyMinecartEntity> HEAVY_MINECART = Registry.register(
            BuiltInRegistries.ENTITY_TYPE,
            id("heavy_minecart"),
            EntityType.Builder.of(DayunHeavyMinecartEntity::new, MobCategory.MISC)
                    .sized(1.2F, 1.4F)
                    .clientTrackingRange(10)
                    .updateInterval(1)
                    .build("heavy_minecart"));

    public static ResourceLocation id(String path) {
        return new ResourceLocation(MODID, path);
    }

    @Override
    public void onInitialize() {
        ModConfigs.load();
        ModNetworking.register();

        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
                ModCommands.register(dispatcher));
        UseEntityCallback.EVENT.register(UpgradeHandler::onEntityInteract);
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) ->
                DayunHeavyMinecartEntity.onPlayerLogout(handler.getPlayer()));
    }
}
