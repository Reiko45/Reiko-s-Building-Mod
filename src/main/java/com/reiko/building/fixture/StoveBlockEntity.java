package com.reiko.building.fixture;

import com.reiko.building.block.ApplianceBlock;
import com.reiko.building.block.StoveBlock;
import com.reiko.building.plumbing.Taps;
import com.reiko.building.registry.ModBlockEntities;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.AbstractCookingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * What cooks in and on a stove. The oven bakes four things side by side with the recipes of a smoker. Every burner has
 * a pan for one thing, with those of a campfire. Nothing cooks without power.
 */
public class StoveBlockEntity extends StorageBlockEntity implements WorldlyContainer {
    /** The slots: first what is to be baked, then what has been, then the pans. */
    public static final int RACKS = 4;
    public static final int BAKED = RACKS;
    public static final int PANS = 2 * RACKS;
    public static final int BURNERS = 4;
    /** For the screen: how far each rack is, how long it takes, and whether there is power. */
    public static final int DATA = 2 * RACKS + 1;

    private static final int[] OVEN = IntStream.range(0, PANS).toArray();
    /** How much faster a burner is than a campfire. */
    private static final int BURNER_SPEED = 2;

    private final List<Cooking<?>> racks = new ArrayList<>();
    private final List<Cooking<?>> pans = new ArrayList<>();
    private int burners;
    private float experience;
    /** What players nearby were last shown of it. */
    private List<ItemStack> shown = List.of();
    private int shownBurners;

    private final ContainerData data = new ContainerData() {
        @Override
        public int get(int index) {
            return index == DATA - 1 ? getBlockState().getValue(ApplianceBlock.POWERED) ? 1 : 0
                    : index < RACKS ? racks.get(index).time : racks.get(index - RACKS).total;
        }

        @Override
        public void set(int index, int value) {
        }

        @Override
        public int getCount() {
            return DATA;
        }
    };

    /** One thing that cooks. */
    private static final class Cooking<R extends AbstractCookingRecipe> {
        private final RecipeManager.CachedCheck<SingleRecipeInput, R> recipes;
        private final int speed;
        private int time;
        private int total;

        private Cooking(RecipeType<R> type, int speed) {
            recipes = RecipeManager.createCheck(type);
            this.speed = speed;
        }

        @Nullable
        private AbstractCookingRecipe recipeFor(ItemStack food, Level level) {
            return food.isEmpty() ? null : recipes.getRecipeFor(new SingleRecipeInput(food), level).map(RecipeHolder::value).orElse(null);
        }

        /** Goes on for a tick, and returns whether it is done. */
        private boolean advance(AbstractCookingRecipe recipe) {
            total = Math.max(1, recipe.getCookingTime() / speed);
            if (++time < total) {
                return false;
            }
            time = 0;
            return true;
        }
    }

    public StoveBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.STOVE.get(), pos, state, PANS + BURNERS);
        for (int i = 0; i < RACKS; i++) {
            racks.add(new Cooking<>(RecipeType.SMOKING, 1));
        }
        for (int i = 0; i < BURNERS; i++) {
            pans.add(new Cooking<>(RecipeType.CAMPFIRE_COOKING, BURNER_SPEED));
        }
    }

    public static boolean canBake(ItemStack stack, Level level) {
        return level.getRecipeManager().getRecipeFor(RecipeType.SMOKING, new SingleRecipeInput(stack), level).isPresent();
    }

    public static boolean canFry(ItemStack stack, Level level) {
        return !stack.isEmpty() && level.getRecipeManager().getRecipeFor(RecipeType.CAMPFIRE_COOKING, new SingleRecipeInput(stack), level).isPresent();
    }

    // ---------------------------------------------------------------- cooking

    public static void tick(Level level, BlockPos pos, BlockState state, StoveBlockEntity stove) {
        boolean powered = state.getValue(ApplianceBlock.POWERED);
        boolean baking = false;
        for (int rack = 0; rack < RACKS; rack++) {
            baking |= stove.bake(rack, powered);
        }
        for (int burner = 0; powered && burner < BURNERS; burner++) {
            stove.fry(burner);
        }
        if (baking != state.getValue(StoveBlock.LIT)) {
            level.setBlockAndUpdate(pos, state.setValue(StoveBlock.LIT, baking));
        }
    }

    /** Returns whether there is something on that rack that the oven has to be hot for. */
    private boolean bake(int rack, boolean powered) {
        Cooking<?> cooking = racks.get(rack);
        ItemStack raw = getItem(rack);
        AbstractCookingRecipe recipe = powered ? cooking.recipeFor(raw, level) : null;
        ItemStack result = recipe == null ? ItemStack.EMPTY : recipe.assemble(new SingleRecipeInput(raw), level.registryAccess());
        ItemStack done = getItem(BAKED + rack);
        if (result.isEmpty() || !done.isEmpty() && (!ItemStack.isSameItemSameComponents(done, result) || done.getCount() + result.getCount() > done.getMaxStackSize())) {
            cooking.time = 0;
            return false;
        }
        if (cooking.advance(recipe)) {
            raw.shrink(1);
            if (done.isEmpty()) {
                getItems().set(BAKED + rack, result);
            } else {
                done.grow(result.getCount());
            }
            experience += recipe.getExperience();
            if (raw.isEmpty()) {
                ring();
            }
            setChanged();
        }
        return true;
    }

    /** A burner goes off by itself when its food is done, and the food stays in the pan until someone takes it. */
    private void fry(int burner) {
        Cooking<?> cooking = pans.get(burner);
        ItemStack raw = getItem(PANS + burner);
        AbstractCookingRecipe recipe = isOn(burner) ? cooking.recipeFor(raw, level) : null;
        if (recipe != null && cooking.advance(recipe)) {
            getItems().set(PANS + burner, recipe.assemble(new SingleRecipeInput(raw), level.registryAccess()));
            set(burner, false);
            ring();
        }
    }

    private void ring() {
        level.playSound(null, worldPosition, SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.BLOCKS, 0.4F, 1.6F);
    }

    /** Drops the experience for what has been baked since the last time. */
    public void dropExperience(Vec3 place) {
        if (level instanceof ServerLevel serverLevel) {
            int whole = Mth.floor(experience);
            if (level.random.nextFloat() < experience - whole) {
                whole++;
            }
            experience = 0;
            ExperienceOrb.award(serverLevel, place, whole);
        }
    }

    // ---------------------------------------------------------------- burners

    /** Numbered from the left, the back one before the front one. */
    public boolean isOn(int burner) {
        return (burners & 1 << burner) != 0;
    }

    /** Whether it is on and there is power. */
    public boolean isHot(int burner) {
        return isOn(burner) && getBlockState().getValue(ApplianceBlock.POWERED);
    }

    private void set(int burner, boolean on) {
        burners = on ? burners | 1 << burner : burners & ~(1 << burner);
        setChanged();
    }

    /** Turns the knob of a burner. */
    public void turn(int burner, Player player) {
        if (!isOn(burner) && !getBlockState().getValue(ApplianceBlock.POWERED)) {
            Taps.tell(player, "no_power");
        } else {
            set(burner, !isOn(burner));
        }
        level.playSound(null, worldPosition, SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, 0.3F, 0.9F);
    }

    /** Puts one piece of food into the pan on a burner and turns it on. */
    public void startFrying(int burner, ItemStack stack, Player player) {
        if (!getItem(PANS + burner).isEmpty()) {
            return;
        }
        if (!getBlockState().getValue(ApplianceBlock.POWERED)) {
            Taps.tell(player, "no_power");
            return;
        }
        pans.get(burner).time = 0;
        getItems().set(PANS + burner, stack.consumeAndReturn(1, player));
        set(burner, true);
        level.playSound(null, worldPosition, SoundEvents.LANTERN_PLACE, SoundSource.BLOCKS, 0.6F, 0.8F);
    }

    /** Takes the food off a burner and turns it off, or returns false if there is none. */
    public boolean takeFood(int burner, Player player) {
        ItemStack food = removeItemNoUpdate(PANS + burner);
        if (food.isEmpty()) {
            return false;
        }
        set(burner, false);
        if (!player.getInventory().add(food)) {
            player.drop(food, false);
        }
        level.playSound(null, worldPosition, SoundEvents.ITEM_PICKUP, SoundSource.BLOCKS, 0.2F, 1.6F);
        return true;
    }

    /** What can be seen on a rack: the raw food, or the baked one when there is no more. */
    public ItemStack onRack(int rack) {
        ItemStack raw = getItem(rack);
        return raw.isEmpty() ? getItem(BAKED + rack) : raw;
    }

    // ---------------------------------------------------------------- storage

    @Override
    protected SoundEvent doorSound(boolean open) {
        return open ? SoundEvents.IRON_TRAPDOOR_OPEN : SoundEvents.IRON_TRAPDOOR_CLOSE;
    }

    @Override
    protected boolean isShownIn(AbstractContainerMenu menu) {
        return menu instanceof StoveMenu stove && stove.container() == this;
    }

    @Override
    protected AbstractContainerMenu createMenu(int id, Inventory inventory) {
        return new StoveMenu(id, inventory, this, data);
    }

    @Override
    public void setItem(int slot, ItemStack stack) {
        if (slot < RACKS && !ItemStack.isSameItemSameComponents(getItem(slot), stack)) {
            racks.get(slot).time = 0;
        }
        super.setItem(slot, stack);
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        return slot < RACKS && canBake(stack, level);
    }

    /** Hoppers and pipes reach the oven from every side, but not the pans. */
    @Override
    public int[] getSlotsForFace(Direction side) {
        return OVEN;
    }

    @Override
    public boolean canPlaceItemThroughFace(int slot, ItemStack stack, @Nullable Direction side) {
        return canPlaceItem(slot, stack);
    }

    @Override
    public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction side) {
        return slot >= BAKED && slot < PANS;
    }

    // ---------------------------------------------------------------- saving and showing

    /** Players nearby only hear about it when something looks different. */
    @Override
    public void setChanged() {
        super.setChanged();
        if (level == null || level.isClientSide) {
            return;
        }
        List<ItemStack> now = new ArrayList<>();
        for (int rack = 0; rack < RACKS; rack++) {
            now.add(onRack(rack).copy());
        }
        for (int burner = 0; burner < BURNERS; burner++) {
            now.add(getItem(PANS + burner).copy());
        }
        boolean same = burners == shownBurners && shown.size() == now.size()
                && IntStream.range(0, now.size()).allMatch(i -> ItemStack.isSameItemSameComponents(shown.get(i), now.get(i)));
        if (!same) {
            shown = now;
            shownBurners = burners;
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveCustomOnly(registries);
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("burners", burners);
        tag.putFloat("experience", experience);
        tag.putIntArray("baking", racks.stream().map(cooking -> cooking.time).toList());
        tag.putIntArray("frying", pans.stream().map(cooking -> cooking.time).toList());
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        burners = tag.getInt("burners");
        experience = tag.getFloat("experience");
        load(tag.getIntArray("baking"), racks);
        load(tag.getIntArray("frying"), pans);
    }

    private static void load(int[] times, List<Cooking<?>> cooking) {
        for (int i = 0; i < Math.min(times.length, cooking.size()); i++) {
            cooking.get(i).time = times[i];
        }
    }
}
