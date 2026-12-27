package com.reiko.building.fixture;

import com.reiko.building.registry.ModMenus;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** The inside of the oven: four racks, each with a place for raw food above one for what comes out. */
public class StoveMenu extends AbstractContainerMenu {
    /** Where the slots are on the screen, and how far the racks are apart. */
    public static final int LEFT = 44;
    public static final int RAW = 20;
    public static final int DONE = 52;
    public static final int PITCH = 24;

    private static final int OVEN = StoveBlockEntity.PANS;
    private static final int HOTBAR = OVEN + 27;
    private static final int END = HOTBAR + 9;

    private final Container container;
    private final ContainerData data;

    /** On the client, which gets what is inside from the server. */
    public StoveMenu(int id, Inventory inventory) {
        this(id, inventory, new SimpleContainer(StoveBlockEntity.PANS), new SimpleContainerData(StoveBlockEntity.DATA));
    }

    public StoveMenu(int id, Inventory inventory, Container container, ContainerData data) {
        super(ModMenus.STOVE.get(), id);
        this.container = container;
        this.data = data;
        for (int rack = 0; rack < StoveBlockEntity.RACKS; rack++) {
            addSlot(new Slot(container, rack, LEFT + rack * PITCH, RAW) {
                @Override
                public boolean mayPlace(ItemStack stack) {
                    return StoveBlockEntity.canBake(stack, inventory.player.level());
                }
            });
        }
        for (int rack = 0; rack < StoveBlockEntity.RACKS; rack++) {
            addSlot(new Slot(container, StoveBlockEntity.BAKED + rack, LEFT + rack * PITCH, DONE) {
                @Override
                public boolean mayPlace(ItemStack stack) {
                    return false;
                }

                @Override
                public void onTake(Player player, ItemStack stack) {
                    super.onTake(player, stack);
                    if (container instanceof StoveBlockEntity stove) {
                        stove.dropExperience(player.position());
                    }
                }
            });
        }
        for (int row = 0; row < 3; row++) {
            for (int column = 0; column < 9; column++) {
                addSlot(new Slot(inventory, 9 + row * 9 + column, 8 + column * 18, 84 + row * 18));
            }
        }
        for (int column = 0; column < 9; column++) {
            addSlot(new Slot(inventory, column, 8 + column * 18, 142));
        }
        addDataSlots(data);
        container.startOpen(inventory.player);
    }

    Container container() {
        return container;
    }

    /** How far the food on a rack is, from 0 to 1. */
    public float progress(int rack) {
        int total = data.get(StoveBlockEntity.RACKS + rack);
        return total == 0 ? 0 : Math.clamp((float) data.get(rack) / total, 0, 1);
    }

    public boolean isPowered() {
        return data.get(StoveBlockEntity.DATA - 1) != 0;
    }

    @Override
    public boolean stillValid(Player player) {
        return container.stillValid(player);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        ItemStack before = stack.copy();
        boolean moved = index < OVEN ? moveItemStackTo(stack, OVEN, END, true)
                : StoveBlockEntity.canBake(stack, player.level()) && spread(stack)
                || (index < HOTBAR ? moveItemStackTo(stack, HOTBAR, END, false) : moveItemStackTo(stack, OVEN, HOTBAR, false));
        if (!moved) {
            return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) {
            slot.setByPlayer(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        slot.onTake(player, stack);
        return before;
    }

    /** Shares food out evenly between the racks, so that all of them bake at the same time. */
    private boolean spread(ItemStack stack) {
        int before = stack.getCount();
        while (!stack.isEmpty()) {
            Slot emptiest = null;
            for (Slot rack : slots.subList(0, StoveBlockEntity.RACKS)) {
                boolean takes = !rack.hasItem() || ItemStack.isSameItemSameComponents(rack.getItem(), stack) && rack.getItem().getCount() < stack.getMaxStackSize();
                if (takes && (emptiest == null || rack.getItem().getCount() < emptiest.getItem().getCount())) {
                    emptiest = rack;
                }
            }
            if (emptiest == null) {
                break;
            }
            emptiest.safeInsert(stack, 1);
        }
        return stack.getCount() < before;
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        container.stopOpen(player);
    }
}
