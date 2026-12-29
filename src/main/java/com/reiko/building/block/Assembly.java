package com.reiko.building.block;

import com.reiko.building.item.LayerItem;
import com.reiko.building.layer.BuildLayer;
import com.reiko.building.layer.Insulation;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.Vec3;

/** A block built up layer by layer. Every layer lives in the block state. */
public interface Assembly {
    EnumProperty<Insulation> INSULATION = EnumProperty.create("insulation", Insulation.class);

    /** The covering properties of this block, not counting insulation. */
    List<EnumProperty<?>> surfaces();

    /** The covering on the side that was clicked, or null if that side takes none. */
    @Nullable
    EnumProperty<?> surfaceAt(BlockGetter level, BlockPos pos, BlockState state, Direction face, Vec3 local);

    /** The covering a new layer would go on when that side is clicked. */
    @Nullable
    default EnumProperty<?> surfaceFor(BuildLayer layer, BlockGetter level, BlockPos pos, BlockState state, Direction face, Vec3 local) {
        return surfaceAt(level, pos, state, face, local);
    }

    /** The block that a layer goes on when this one is clicked, which may be another one further on. */
    default BlockPos targetOf(BuildLayer layer, BlockGetter level, BlockPos pos, BlockState state) {
        return pos;
    }

    /** Why a layer cannot go on for a reason that lies outside its own surface, or null if nothing is in the way. */
    @Nullable
    default Component obstacleTo(BuildLayer layer, BlockState state) {
        return null;
    }

    default boolean hasCavity(BlockState state) {
        return state.hasProperty(INSULATION);
    }

    /** Insulation fits only while one side of the frame is still open. */
    default boolean isCavityOpen(BlockState state) {
        for (EnumProperty<?> surface : surfaces()) {
            if (get(state, surface).stage() == 0) {
                return true;
            }
        }
        return false;
    }

    default double rValue(BlockState state) {
        double total = hasCavity(state) ? state.getValue(INSULATION).rValue() : 0;
        for (EnumProperty<?> surface : surfaces()) {
            total += get(state, surface).rValue();
        }
        return total;
    }

    /** Adds the materials of every installed layer to the drops of the bare frame. */
    default void addLayerDrops(BlockState state, List<ItemStack> drops) {
        for (EnumProperty<?> surface : surfaces()) {
            BuildLayer layer = get(state, surface);
            while (layer.stage() > 0) {
                addSalvage(layer, drops);
                layer = layer.afterRemoval();
            }
        }
        if (hasCavity(state)) {
            addSalvage(state.getValue(INSULATION), drops);
        }
    }

    private static void addSalvage(BuildLayer layer, List<ItemStack> drops) {
        Item item = LayerItem.salvageFor(layer);
        if (item != null) {
            drops.add(new ItemStack(item));
        }
    }

    static BuildLayer get(BlockState state, EnumProperty<?> property) {
        return (BuildLayer) (Object) state.getValue(property);
    }

    static <T extends Enum<T> & StringRepresentable> BlockState with(BlockState state, EnumProperty<T> property, BuildLayer layer) {
        return state.setValue(property, property.getValueClass().cast(layer));
    }
}
