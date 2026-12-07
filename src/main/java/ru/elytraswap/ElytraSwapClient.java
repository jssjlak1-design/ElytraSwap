package ru.elytraswap;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.lwjgl.glfw.GLFW;

/**
 * Elytra Swap: on the key you choose in Options > Controls, swaps your chestplate for an
 * elytra. Press again to put the chestplate back.
 *
 * If the item to wear is in your hotbar, it is equipped the same way as right-clicking armor
 * in vanilla (select the slot, use, select your slot again) - this also works while moving.
 * If it is only in the main inventory, it is moved with inventory clicks instead (many servers
 * block that while you are moving).
 *
 * The key is unbound by default.
 */
public class ElytraSwapClient implements ClientModInitializer {
    public static final String MOD_ID = "elytraswap";

    private static final int CHEST_MENU_SLOT = 6; // chest armor slot in the player inventory menu

    private static KeyMapping swapKey;

    /** Hotbar slot where the chestplate was left after the last hotbar swap, or -1. */
    private static int lastChestplateSlot = -1;

    @Override
    public void onInitializeClient() {
        KeyMapping.Category category = KeyMapping.Category.register(
                Identifier.fromNamespaceAndPath(MOD_ID, "main"));

        swapKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.elytraswap.swap",
                InputConstants.Type.KEYSYM,
                GLFW.GLFW_KEY_UNKNOWN,
                category));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (swapKey.consumeClick()) {
                swap(client);
            }
        });
    }

    private static boolean isElytra(ItemStack s) {
        return s.is(Items.ELYTRA);
    }

    private static boolean isChestplate(ItemStack s) {
        return s.is(ItemTags.CHEST_ARMOR);
    }

    private static void swap(Minecraft client) {
        LocalPlayer player = client.player;
        if (player == null || client.gameMode == null) {
            return;
        }

        boolean wearingElytra = isElytra(player.getItemBySlot(EquipmentSlot.CHEST));
        Inventory inv = player.getInventory();

        // -------- find what to put on
        int hotbar = -1;
        int main = -1;

        if (wearingElytra) {
            // prefer the slot the chestplate was left in
            if (lastChestplateSlot != -1 && isChestplate(inv.getItem(lastChestplateSlot))) {
                hotbar = lastChestplateSlot;
            }
            for (int i = 0; hotbar == -1 && i < 9; i++) {
                if (isChestplate(inv.getItem(i))) hotbar = i;
            }
            for (int i = 9; hotbar == -1 && main == -1 && i < 36; i++) {
                if (isChestplate(inv.getItem(i))) main = i;
            }
        } else {
            for (int i = 0; hotbar == -1 && i < 9; i++) {
                if (isElytra(inv.getItem(i))) hotbar = i;
            }
            for (int i = 9; hotbar == -1 && main == -1 && i < 36; i++) {
                if (isElytra(inv.getItem(i))) main = i;
            }
        }

        if (hotbar != -1) {
            equipFromHotbar(client, player, hotbar);
            // after the swap, the item we took off sits in that same hotbar slot
            lastChestplateSlot = wearingElytra ? -1 : hotbar;
            return;
        }
        if (main != -1) {
            equipFromInventory(client, player, main);
            lastChestplateSlot = -1;
            return;
        }

        player.displayClientMessage(Component.translatable(
                wearingElytra ? "message.elytraswap.no_chestplate" : "message.elytraswap.no_elytra"), true);
    }

    /** Right-clicking armor swaps it with the worn piece; the old piece lands in the used slot. */
    private static void equipFromHotbar(Minecraft client, LocalPlayer player, int hotbarSlot) {
        Inventory inv = player.getInventory();
        int previous = inv.getSelectedSlot();
        if (hotbarSlot != previous) {
            inv.setSelectedSlot(hotbarSlot);
        }
        client.gameMode.useItem(player, InteractionHand.MAIN_HAND);
        if (hotbarSlot != previous) {
            inv.setSelectedSlot(previous);
        }
    }

    /** Fallback: pick up the item, drop it on the chest slot (swaps), put the old piece back. */
    private static void equipFromInventory(Minecraft client, LocalPlayer player, int invIndex) {
        if (player.containerMenu != player.inventoryMenu) {
            return; // another container is open
        }
        int containerId = player.inventoryMenu.containerId;
        int menuSlot = invIndex; // main inventory indexes 9-35 equal menu slot ids
        client.gameMode.handleInventoryMouseClick(containerId, menuSlot, 0, ClickType.PICKUP, player);
        client.gameMode.handleInventoryMouseClick(containerId, CHEST_MENU_SLOT, 0, ClickType.PICKUP, player);
        client.gameMode.handleInventoryMouseClick(containerId, menuSlot, 0, ClickType.PICKUP, player);
    }
}
