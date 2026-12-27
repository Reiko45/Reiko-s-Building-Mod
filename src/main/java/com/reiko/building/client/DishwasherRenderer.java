package com.reiko.building.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.reiko.building.BuildingMod;
import com.reiko.building.block.BaseCabinetBlock;
import com.reiko.building.block.DishwasherBlock;
import com.reiko.building.fixture.DishwasherBlockEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/** The items on the racks of an open dishwasher, and its display. */
public class DishwasherRenderer extends ApplianceRenderer<DishwasherBlockEntity> {
    static final double DISPLAY_LEFT = 5;
    static final double DISPLAY_HEIGHT = 13.55;
    static final double DISPLAY_FRONT = BaseCabinetBlock.DEPTH + 0.1;
    /** How far the three rows on a rack are from its rear end. */
    static final double[] ROWS = {2.2, 5.3, 8.4};

    private static final double[] COLUMNS = {3.6, 8, 12.4};
    private static final float[] SIZES = {2.9F, 3.6F};
    /** Things lean back a little, so that they can be seen from above. */
    private static final float TILT = -20;
    private static final int TICKS_PER_SECOND = 20;

    public DishwasherRenderer(BlockEntityRendererProvider.Context context) {
        super(context);
    }

    /** The racks stick out into the room. */
    @Override
    public AABB getRenderBoundingBox(DishwasherBlockEntity dishwasher) {
        return new AABB(dishwasher.getBlockPos()).inflate(0.6);
    }

    @Override
    protected void renderParts(DishwasherBlockEntity dishwasher, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        BlockState state = dishwasher.getBlockState();
        if (DishwasherBlock.corner(dishwasher.getLevel(), dishwasher.getBlockPos(), state).isInside()) {
            return;
        }
        if (state.getValue(DishwasherBlock.OPEN)) {
            for (int slot = 0; slot < dishwasher.getContainerSize(); slot++) {
                renderDish(dishwasher, slot, pose, buffers, light, overlay);
            }
        }
        if (state.getValue(DishwasherBlock.POWERED)) {
            renderDisplay(display(dishwasher, state), DISPLAY_HEIGHT, DISPLAY_FRONT, pose, buffers);
        }
    }

    /** They stand in the order of the window, the first row at the back. */
    private void renderDish(DishwasherBlockEntity dishwasher, int slot, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        ItemStack stack = dishwasher.getItem(slot);
        if (stack.isEmpty()) {
            return;
        }
        int rack = slot / DishwasherBlockEntity.RACK;
        int place = slot % DishwasherBlockEntity.RACK;
        float size = SIZES[rack];
        pose.pushPose();
        pose.translate(COLUMNS[place % COLUMNS.length], DishwasherMesher.RACKS[rack] + 0.4 * size, DishwasherMesher.RACK_BACK + DishwasherMesher.SLIDES[rack] + ROWS[place / COLUMNS.length]);
        pose.mulPose(Axis.XP.rotationDegrees(TILT));
        renderItem(dishwasher, stack, slot, size, pose, buffers, light, overlay);
        pose.popPose();
    }

    private static String display(DishwasherBlockEntity dishwasher, BlockState state) {
        if (state.getValue(DishwasherBlock.RUNNING)) {
            int seconds = (dishwasher.remaining() + TICKS_PER_SECOND - 1) / TICKS_PER_SECOND;
            return String.format("%d:%02d", seconds / 60, seconds % 60);
        }
        return Component.translatable("display." + BuildingMod.MODID + "." + (dishwasher.isDone() ? "done" : "ready")).getString();
    }
}
