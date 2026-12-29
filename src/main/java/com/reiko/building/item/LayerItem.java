package com.reiko.building.item;

import com.reiko.building.BuildingMod;
import com.reiko.building.block.Assembly;
import com.reiko.building.layer.BuildLayer;
import com.reiko.building.layer.Insulation;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * A material that becomes a layer when used on a frame. Sheets and boards are used up one at a time;
 * cans and tubs have durability instead, and cannot be salvaged.
 */
public class LayerItem extends Item implements FrameTool {
    private static final Map<BuildLayer, Item> SALVAGE = new HashMap<>();

    private final Supplier<SoundEvent> sound;
    private final List<BuildLayer> layers;

    /** @param layers what this item turns into, at most one per kind of surface */
    public LayerItem(Properties properties, Supplier<SoundEvent> sound, BuildLayer... layers) {
        super(properties);
        this.sound = sound;
        this.layers = List.of(layers);
        if (!components().has(DataComponents.MAX_DAMAGE)) {
            for (BuildLayer layer : layers) {
                SALVAGE.put(layer, this);
            }
        }
    }

    /** For a layer whose item is also a block of its own. */
    static void salvageAs(BuildLayer layer, Item item) {
        SALVAGE.put(layer, item);
    }

    @Nullable
    public static Item salvageFor(BuildLayer layer) {
        return SALVAGE.get(layer.salvage());
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof Assembly assembly)) {
            return InteractionResult.PASS;
        }
        for (BuildLayer layer : layers) {
            BlockPos target = assembly.targetOf(layer, level, pos, state);
            if (!target.equals(pos)) {
                BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(target), context.getClickedFace(), target, false);
                return useOn(new UseOnContext(level, context.getPlayer(), context.getHand(), context.getItemInHand(), hit));
            }
        }
        Player player = context.getPlayer();
        Vec3 local = context.getClickLocation().subtract(Vec3.atLowerCornerOf(pos));

        for (BuildLayer layer : layers) {
            Component obstacle = assembly.obstacleTo(layer, state);
            if (obstacle != null) {
                return refuse(level, player, obstacle);
            }
            EnumProperty<?> property = layer instanceof Insulation && assembly.hasCavity(state)
                    ? Assembly.INSULATION
                    : assembly.surfaceFor(layer, level, pos, state, context.getClickedFace(), local);
            if (property == null || !property.getPossibleValues().contains(layer)) {
                continue;
            }
            Component problem = problemWith(assembly, state, property, layer);
            if (problem != null) {
                return refuse(level, player, problem);
            }
            if (!level.isClientSide) {
                level.setBlockAndUpdate(pos, Assembly.with(state, property, layer));
                level.playSound(null, pos, sound.get(), SoundSource.BLOCKS, 1, 1);
                useUp(context);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        return refuse(level, player, message("wrong_side"));
    }

    @Nullable
    private static Component problemWith(Assembly assembly, BlockState state, EnumProperty<?> property, BuildLayer layer) {
        BuildLayer current = Assembly.get(state, property);
        if (layer.canCover(current)) {
            return layer instanceof Insulation && !assembly.isCavityOpen(state) ? message("cavity_closed") : null;
        }
        if (current.stage() >= layer.stage()) {
            return message("already_covered", current.displayName());
        }
        return message("needs_first", layer.atStage(current.stage() + 1).displayName());
    }

    public static Component message(String key, Object... args) {
        return Component.translatable("message." + BuildingMod.MODID + "." + key, args);
    }

    static InteractionResult refuse(Level level, @Nullable Player player, Component why) {
        if (level.isClientSide && player != null) {
            player.displayClientMessage(why, true);
        }
        return InteractionResult.FAIL;
    }

    private static void useUp(UseOnContext context) {
        ItemStack stack = context.getItemInHand();
        Player player = context.getPlayer();
        if (player == null) {
            stack.shrink(1);
        } else if (stack.isDamageableItem()) {
            stack.hurtAndBreak(1, player, LivingEntity.getSlotForHand(context.getHand()));
        } else {
            stack.consume(1, player);
        }
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        for (BuildLayer layer : layers) {
            BuildLayer under = layer.atStage(layer.stage() - 1);
            tooltip.add(Component.translatable("tooltip." + BuildingMod.MODID + "." + layer.surface(), under.displayName())
                    .withStyle(ChatFormatting.GRAY));
            if (layer instanceof Insulation) {
                tooltip.add(Component.translatable("tooltip." + BuildingMod.MODID + ".r_value", (int) layer.rValue())
                        .withStyle(ChatFormatting.BLUE));
            }
        }
    }
}
