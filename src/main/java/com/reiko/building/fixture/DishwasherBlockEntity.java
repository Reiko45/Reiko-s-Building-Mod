package com.reiko.building.fixture;

import com.reiko.building.block.DishwasherBlock;
import com.reiko.building.plumbing.Taps;
import com.reiko.building.plumbing.WaterLine;
import com.reiko.building.registry.ModBlockEntities;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

/** What is on the two racks of a dishwasher, its water, and how far it is. */
public class DishwasherBlockEntity extends ShownStorageBlockEntity {
    /** Each rack is a row of the window. The first one is the upper rack. */
    public static final int RACK = 9;
    private static final int RACKS = 2;
    /** What one wash takes, in ticks and in millibuckets. */
    public static final int WASH_TICKS = 600;
    public static final int WASH_WATER = 500;

    private final WaterLine line = new WaterLine(this, FluidType.BUCKET_VOLUME);
    private int remaining;
    /** Whether a wash is over and nobody has opened the door since. */
    private boolean done;

    public DishwasherBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.DISHWASHER.get(), pos, state, RACKS * RACK);
    }

    // ---------------------------------------------------------------- washing

    /** How many ticks a wash still takes. */
    public int remaining() {
        return remaining;
    }

    public boolean isDone() {
        return done;
    }

    /** Starts a wash, or calls off the one that runs. */
    public void pressButton(Player player) {
        BlockState state = getBlockState();
        level.playSound(null, worldPosition, SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, 0.3F, 1.4F);
        if (state.getValue(DishwasherBlock.RUNNING)) {
            setRunning(false, 0, false);
        } else if (!state.getValue(DishwasherBlock.POWERED)) {
            Taps.tell(player, "no_power");
        } else if (line.use(WASH_WATER)) {
            setRunning(true, WASH_TICKS, false);
            level.playSound(null, worldPosition, SoundEvents.BUCKET_EMPTY, SoundSource.BLOCKS, 0.4F, 0.6F);
        } else {
            Taps.tell(player, line.isEmpty() ? "dishwasher_dry" : "tank_filling");
        }
    }

    private void setRunning(boolean running, int ticks, boolean over) {
        remaining = ticks;
        done = over;
        level.setBlockAndUpdate(worldPosition, getBlockState().setValue(DishwasherBlock.RUNNING, running));
        setChanged();
    }

    /** Runs on both sides while it washes, so that the clock on the door counts down smoothly. */
    public static void tick(Level level, BlockPos pos, BlockState state, DishwasherBlockEntity dishwasher) {
        dishwasher.remaining = Math.max(0, dishwasher.remaining - 1);
        if (level.isClientSide) {
            if (dishwasher.remaining % 30 == 0) {
                level.playLocalSound(pos, SoundEvents.WATER_AMBIENT, SoundSource.BLOCKS, 0.25F, 0.6F + level.random.nextFloat() * 0.2F, false);
            }
        } else if (dishwasher.remaining == 0) {
            dishwasher.finish((ServerLevel) level, state);
        } else {
            level.blockEntityChanged(pos);
        }
    }

    private void finish(ServerLevel level, BlockState state) {
        getItems().replaceAll(Washing::clean);
        setRunning(false, 0, true);
        level.playSound(null, worldPosition, SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.BLOCKS, 0.4F, 1.4F);
        Vec3 vent = DishwasherBlock.inWorld(state, worldPosition, 8, 14.4, 14.6);
        level.sendParticles(ParticleTypes.WHITE_SMOKE, vent.x, vent.y, vent.z, 6, 0.15, 0.02, 0.15, 0.005);
    }

    // ---------------------------------------------------------------- water

    public WaterLine line() {
        return line;
    }

    /** The supply line comes out of the wall or up through the floor. */
    @Nullable
    public IFluidHandler inletAt(@Nullable Direction side) {
        return side == Direction.DOWN || side == getBlockState().getValue(DishwasherBlock.FACING).getOpposite() ? line.inlet() : null;
    }

    // ---------------------------------------------------------------- storage

    @Override
    protected SoundEvent doorSound(boolean open) {
        return open ? SoundEvents.IRON_TRAPDOOR_OPEN : SoundEvents.IRON_TRAPDOOR_CLOSE;
    }

    @Override
    protected AbstractContainerMenu createMenu(int id, Inventory inventory) {
        return new ChestMenu(MenuType.GENERIC_9x2, id, inventory, this, RACKS);
    }

    @Override
    public void startOpen(Player player) {
        super.startOpen(player);
        if (done && !player.isSpectator()) {
            done = false;
            setChanged();
        }
    }

    @Override
    protected List<ItemStack> shownItems() {
        return getItems();
    }

    /** The clock counts down by itself. Players only need to hear when it starts and stops. */
    @Override
    protected int shownState() {
        return done ? 1 : getBlockState().getValue(DishwasherBlock.RUNNING) ? 2 : 0;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        line.writeToNBT(registries, tag);
        tag.putInt("remaining", remaining);
        tag.putBoolean("done", done);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        line.readFromNBT(registries, tag);
        remaining = tag.getInt("remaining");
        done = tag.getBoolean("done");
    }
}
