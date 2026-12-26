package com.reiko.building.block;

import com.reiko.building.BuildingMod;
import com.reiko.building.roughin.Circuits;
import com.reiko.building.roughin.RoughIn;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

/** A lamp that is switched by the cables in the frame it is mounted on. */
public interface LightFixture {
    BooleanProperty LIT = BlockStateProperties.LIT;

    /** The direction from the frame to the lamp. */
    Direction facing(BlockState state);

    static BlockBehaviour.Properties shining(BlockBehaviour.Properties properties) {
        return properties.lightLevel(state -> state.getValue(LIT) ? 15 : 0);
    }

    /** Lights itself if the frame is live, and says so if there is no cable that ever could. */
    default void connect(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer) {
        if (level.isClientSide) {
            return;
        }
        Circuits.recheck(level, pos);
        RoughIn frame = RoughIn.at(level, pos.relative(facing(state).getOpposite()));
        if (placer instanceof Player player && (frame == null || frame.wiring().last() == null)) {
            player.displayClientMessage(Component.translatable("message." + BuildingMod.MODID + ".light_without_cable"), true);
        }
    }
}
