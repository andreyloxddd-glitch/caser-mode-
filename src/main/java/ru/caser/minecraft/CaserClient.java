package ru.caser.minecraft;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.item.ItemGroups;
import net.minecraft.util.TypedActionResult;

public class CaserClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        ItemGroupEvents.modifyEntriesEvent(ItemGroups.TOOLS_AND_UTILITIES)
            .register(entries -> entries.add(CaserMod.CASER));

        UseItemCallback.EVENT.register((player, world, hand) -> {
            if (player.getStackInHand(hand).isOf(CaserMod.CASER)) {
                if (world.isClient) {
                    net.minecraft.client.MinecraftClient.getInstance().setScreen(new CaserScreen());
                }
                return TypedActionResult.success(player.getStackInHand(hand), world.isClient);
            }
            return TypedActionResult.pass(player.getStackInHand(hand));
        });
    }
}
