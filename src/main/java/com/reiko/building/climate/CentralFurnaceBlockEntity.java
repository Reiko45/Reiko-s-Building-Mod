package com.reiko.building.climate;

import com.reiko.building.block.CentralFurnaceBlock;
import com.reiko.building.item.LayerItem;
import com.reiko.building.registry.ModBlockEntities;
import java.util.LinkedHashSet;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Does what the thermostats ask of a furnace. They keep asking while they need it, so nothing runs on after one is gone. */
public class CentralFurnaceBlockEntity extends BlockEntity {
    /** How long it goes on after it was last asked to. Thermostats ask once a second. */
    private static final int CALL_TICKS = 30;
    /** How long they may take until they have measured their rooms again after a world was loaded. */
    private static final int LOAD_TICKS = 100;
    private static final int CHECK_TICKS = 10;
    /** How often it looks again at which vents it feeds, as ducts may have been loaded since. */
    private static final int SURVEY_TICKS = 200;
    /** How far away the air conditioner may stand. */
    public static final int REACH = 32;

    private long warmUntil;
    private long coolUntil;
    /** Where the air conditioner was last seen. */
    @Nullable
    private BlockPos conditioner;

    public CentralFurnaceBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.CENTRAL_FURNACE.get(), pos, state);
    }

    /** After a world is loaded it carries on until the thermostats have had time to ask again. */
    @Override
    public void onLoad() {
        super.onLoad();
        if (!level.isClientSide) {
            call(air(), LOAD_TICKS);
        }
    }

    public Air air() {
        return getBlockState().getValue(CentralFurnaceBlock.AIR);
    }

    public boolean isPowered() {
        return getBlockState().getValue(CentralFurnaceBlock.POWERED);
    }

    /** A thermostat asks for warm or cool air. If two ask for different things, the cold room comes first. */
    void call(Air wanted) {
        call(wanted, CALL_TICKS);
    }

    private void call(Air wanted, int ticks) {
        long until = level.getGameTime() + ticks;
        if (wanted == Air.WARM) {
            warmUntil = until;
        } else if (wanted == Air.COOL) {
            coolUntil = until;
        }
    }

    // ---------------------------------------------------------------- running

    public static void tick(Level level, BlockPos pos, BlockState state, CentralFurnaceBlockEntity furnace) {
        long time = level.getGameTime() + Math.floorMod(pos.hashCode(), SURVEY_TICKS);
        if (time % CHECK_TICKS == 0) {
            furnace.update((ServerLevel) level, state);
        }
        if (time % SURVEY_TICKS == 0) {
            AirDucts.recheck(level, pos);
            AirDucts.recheck(level, pos.above());
        }
    }

    private void update(ServerLevel level, BlockState state) {
        long now = level.getGameTime();
        Air air = Air.STILL;
        if (isPowered()) {
            if (now < warmUntil) {
                air = Air.WARM;
            } else if (now < coolUntil && conditioner() instanceof AirConditionerBlockEntity outside && outside.problem() == null) {
                outside.keepRunning();
                air = Air.COOL;
            }
        }
        if (air != state.getValue(CentralFurnaceBlock.AIR)) {
            level.setBlockAndUpdate(worldPosition, state.setValue(CentralFurnaceBlock.AIR, air));
            level.playSound(null, worldPosition, air == Air.WARM ? SoundEvents.FIRECHARGE_USE : SoundEvents.PISTON_CONTRACT, SoundSource.BLOCKS, 0.12F, air.moves() ? 0.7F : 0.5F);
        }
    }

    /** The nearest air conditioner that works, or else one that does not, or null if there is none. */
    @Nullable
    AirConditionerBlockEntity conditioner() {
        if (conditioner != null && AirDucts.isLoaded((ServerLevel) level, conditioner)
                && level.getBlockEntity(conditioner) instanceof AirConditionerBlockEntity known && known.problem() == null) {
            return known;
        }
        AirConditionerBlockEntity found = AirConditionerBlockEntity.near((ServerLevel) level, worldPosition, REACH);
        conditioner = found == null ? null : found.getBlockPos();
        return found;
    }

    /** All that this furnace blows into, by way of every duct on it. */
    private Set<AirDucts.Vent> vents() {
        Set<AirDucts.Vent> vents = new LinkedHashSet<>();
        for (BlockPos half : new BlockPos[] {worldPosition, worldPosition.above()}) {
            BlockState state = level.getBlockState(half);
            for (Direction side : Direction.values()) {
                if (CentralFurnaceBlock.takesDuct(state, side)) {
                    vents.addAll(AirDucts.survey((ServerLevel) level, half.relative(side)).vents());
                }
            }
        }
        return vents;
    }

    public Component report() {
        if (!isPowered()) {
            return LayerItem.message("no_power");
        }
        Set<AirDucts.Vent> vents = vents();
        if (vents.isEmpty()) {
            return LayerItem.message("furnace_without_vents");
        }
        long open = vents.stream().filter(vent -> vent.isOpen(level)).count();
        return LayerItem.message("furnace_" + air().getSerializedName(), open, vents.size());
    }

    /** The sound of the blower, and of the burners. */
    public static void hum(Level level, BlockPos pos, BlockState state, CentralFurnaceBlockEntity furnace) {
        Air air = state.getValue(CentralFurnaceBlock.AIR);
        long time = level.getGameTime() + pos.hashCode();
        if (air.moves() && Math.floorMod(time, 60) == 0) {
            level.playLocalSound(pos, SoundEvents.MINECART_INSIDE_UNDERWATER, SoundSource.BLOCKS, 0.05F, 0.5F, false);
        }
        if (air == Air.WARM && Math.floorMod(time, 34) == 0) {
            level.playLocalSound(pos, SoundEvents.FIRE_AMBIENT, SoundSource.BLOCKS, 0.2F, 0.6F, false);
        }
    }
}
