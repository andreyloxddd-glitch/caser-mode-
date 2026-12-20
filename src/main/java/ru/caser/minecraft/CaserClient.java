package ru.caser.minecraft;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.item.ItemGroups;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.TypedActionResult;

public class CaserClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        ItemGroupEvents.modifyEntriesEvent(ItemGroups.TOOLS).register(entries -> {
            ItemStack terminal = new ItemStack(Items.NETHER_STAR);
            terminal.set(DataComponentTypes.CUSTOM_NAME,
                    Text.literal("CASER Терминал").formatted(Formatting.AQUA, Formatting.BOLD));
            entries.add(terminal);

            for (CaserArtifacts.ArtifactDef art : CaserArtifacts.ARTIFACTS.values()) {
                entries.add(art.createStack());
            }
        });

        UseItemCallback.EVENT.register((player, world, hand) -> {
            ItemStack stack = player.getStackInHand(hand);
            if (stack.isOf(Items.NETHER_STAR)) {
                Text customName = stack.get(DataComponentTypes.CUSTOM_NAME);
                if (customName != null && customName.getString().contains("CASER")) {
                    if (world.isClient) {
                        MinecraftClient.getInstance().setScreen(new CaserScreen());
                    }
                    return TypedActionResult.success(stack);
                }
            }
            return TypedActionResult.pass(stack);
        });
    }
}
