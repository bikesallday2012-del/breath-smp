package gg.breathsmp;

import net.minecraft.component.DataComponentTypes;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.screen.slot.Slot;
import net.minecraft.server.network.ServerPlayerEntity;

/**
 * Lets potions stack to 16. The limit is written onto each potion, because vanilla clients
 * only learn about it from the item itself.
 */
final class PotionStacking {
    private static final int MAX = 16;

    private PotionStacking() {}

    static void update(ServerPlayerEntity player) {
        // The open screen's slots include the player's inventory and any open container.
        for (Slot slot : player.currentScreenHandler.slots) {
            apply(slot.getStack());
        }
        apply(player.currentScreenHandler.getCursorStack());
    }

    private static void apply(ItemStack stack) {
        if (stack.isEmpty() || stack.getMaxCount() == MAX) return;
        if (stack.isOf(Items.POTION) || stack.isOf(Items.SPLASH_POTION) || stack.isOf(Items.LINGERING_POTION)) {
            stack.set(DataComponentTypes.MAX_STACK_SIZE, MAX);
        }
    }
}
