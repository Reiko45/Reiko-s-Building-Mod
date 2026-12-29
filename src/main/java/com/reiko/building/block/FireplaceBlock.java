package com.reiko.building.block;

import com.mojang.serialization.MapCodec;
import com.reiko.building.fireplace.FireplaceBlockEntity;
import com.reiko.building.fireplace.Flue;
import com.reiko.building.item.LayerItem;
import com.reiko.building.layer.BuildLayer;
import com.reiko.building.layer.MasonryFinish;
import com.reiko.building.registry.ModBlockEntities;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.common.ItemAbilities;

/** A firebox with a grate for logs. Several side by side make one wide opening, and burn together. */
public class FireplaceBlock extends FloorFixtureBlock implements Assembly {
    public static final MapCodec<FireplaceBlock> CODEC = simpleCodec(FireplaceBlock::new);
    public static final EnumProperty<MasonryFinish> FINISH = ChimneyBlock.FINISH;
    public static final BooleanProperty LIT = BlockStateProperties.LIT;
    /** Whether it goes on in the block to its left and right, seen from the room. */
    public static final BooleanProperty LEFT = BooleanProperty.create("left");
    public static final BooleanProperty RIGHT = BooleanProperty.create("right");
    private static final List<EnumProperty<?>> SURFACES = List.of(FINISH);

    /** The opening: its floor and top, how far it is from an end, and how thick the wall behind it is. */
    public static final double FLOOR = 1;
    public static final double OPENING = 12;
    public static final double JAMB = 3;
    public static final double BACK = 3;
    /** How many fireplaces can share a fire. */
    private static final int ROW = 8;

    private static final List<Map<Direction, VoxelShape>> SHAPES = new ArrayList<>();

    static {
        for (int joined = 0; joined < 4; joined++) {
            double left = (joined & 1) != 0 ? 0 : JAMB;
            double right = (joined & 2) != 0 ? 16 : 16 - JAMB;
            SHAPES.add(shapes(new double[] {0, 0, 0, 16, FLOOR, 16}, new double[] {0, OPENING, 0, 16, 16, 16}, new double[] {0, 0, 0, 16, 16, BACK},
                    new double[] {0, 0, 0, left, 16, 16}, new double[] {right, 0, 0, 16, 16, 16}));
        }
    }

    public FireplaceBlock(BlockBehaviour.Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(FINISH, MasonryFinish.BARE).setValue(LIT, false).setValue(LEFT, false).setValue(RIGHT, false));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(FINISH, LIT, LEFT, RIGHT);
    }

    // ---------------------------------------------------------------- shape

    @Override
    protected boolean linesUpWith(BlockState other) {
        return other.is(this);
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = super.getStateForPlacement(context);
        if (state == null) {
            return null;
        }
        for (Direction side : Direction.Plane.HORIZONTAL) {
            state = join(state, side, context.getLevel().getBlockState(context.getClickedPos().relative(side)));
        }
        return state;
    }

    private BlockState join(BlockState state, Direction side, BlockState neighbor) {
        Direction right = across(state.getValue(FACING));
        return side.getAxis() != right.getAxis() ? state : state.setValue(side == right ? RIGHT : LEFT, neighbor.is(this) && neighbor.getValue(FACING) == state.getValue(FACING));
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction side, BlockState neighbor, LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        return join(state, side, neighbor);
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return super.mirror(state, mirror).setValue(LEFT, state.getValue(RIGHT)).setValue(RIGHT, state.getValue(LEFT));
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES.get((state.getValue(LEFT) ? 1 : 0) + (state.getValue(RIGHT) ? 2 : 0)).get(state.getValue(FACING));
    }

    /** No daylight comes in through the masonry behind the fire. */
    @Override
    protected boolean useShapeForLightOcclusion(BlockState state) {
        return true;
    }

    /** All fireplaces that share a fire with this one. */
    public static List<BlockPos> row(BlockGetter level, BlockPos pos, BlockState state) {
        List<BlockPos> row = new ArrayList<>(List.of(pos));
        Direction right = across(state.getValue(FACING));
        for (Direction side : new Direction[] {right, right.getOpposite()}) {
            BooleanProperty joined = side == right ? RIGHT : LEFT;
            BlockPos next = pos;
            BlockState at = state;
            while (row.size() < ROW && at.getBlock() instanceof FireplaceBlock && at.getValue(joined)) {
                next = next.relative(side);
                at = level.getBlockState(next);
                if (at.getBlock() instanceof FireplaceBlock) {
                    row.add(next);
                }
            }
        }
        return row;
    }

    // ---------------------------------------------------------------- fire

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (stack.isEmpty()) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (isAtFire(state, pos, hit) && level.getBlockEntity(pos) instanceof FireplaceBlockEntity fireplace) {
            if (stack.is(ItemTags.LOGS_THAT_BURN)) {
                if (!fireplace.hasRoom()) {
                    return ItemInteractionResult.CONSUME;
                }
                if (!level.isClientSide) {
                    fireplace.add(stack.consumeAndReturn(1, player));
                    level.playSound(null, pos, SoundEvents.WOOD_PLACE, SoundSource.BLOCKS, 1, 0.8F);
                    if (row(level, pos, state).stream().anyMatch(fire -> isLit(level.getBlockState(fire)))) {
                        light(level, pos, state);
                    }
                }
                return ItemInteractionResult.sidedSuccess(level.isClientSide);
            }
            boolean charge = stack.is(Items.FIRE_CHARGE);
            if (charge || stack.canPerformAction(ItemAbilities.FIRESTARTER_LIGHT)) {
                return kindle(stack, charge, state, level, pos, player, hand);
            }
            boolean water = stack.is(Items.WATER_BUCKET);
            if (state.getValue(LIT) && (water || stack.canPerformAction(ItemAbilities.SHOVEL_DOUSE))) {
                if (!level.isClientSide) {
                    putOut(level, pos, state);
                    if (water) {
                        player.setItemInHand(hand, player.hasInfiniteMaterials() ? stack : new ItemStack(Items.BUCKET));
                    } else {
                        stack.hurtAndBreak(1, player, LivingEntity.getSlotForHand(hand));
                    }
                }
                return ItemInteractionResult.sidedSuccess(level.isClientSide);
            }
        }
        return ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
    }

    private static ItemInteractionResult kindle(ItemStack stack, boolean charge, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand) {
        List<BlockPos> row = row(level, pos, state);
        if (row.stream().noneMatch(fire -> level.getBlockEntity(fire) instanceof FireplaceBlockEntity other && other.hasLogs())) {
            if (level.isClientSide) {
                player.displayClientMessage(LayerItem.message("needs_logs"), true);
            }
            return ItemInteractionResult.CONSUME;
        }
        if (state.getValue(LIT)) {
            return ItemInteractionResult.CONSUME;
        }
        if (!level.isClientSide) {
            light(level, pos, state);
            level.playSound(null, pos, charge ? SoundEvents.FIRECHARGE_USE : SoundEvents.FLINTANDSTEEL_USE, SoundSource.BLOCKS, 1, level.random.nextFloat() * 0.4F + 0.8F);
            if (charge) {
                stack.consume(1, player);
            } else {
                stack.hurtAndBreak(1, player, LivingEntity.getSlotForHand(hand));
            }
            if (Flue.outlet(level, pos, row) == null) {
                player.displayClientMessage(LayerItem.message("no_chimney"), true);
            }
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    /** An empty hand takes a log back out, as long as nothing burns. */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!player.getMainHandItem().isEmpty() || state.getValue(LIT) || !isAtFire(state, pos, hit)
                || !(level.getBlockEntity(pos) instanceof FireplaceBlockEntity fireplace) || !fireplace.hasLogs()) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide) {
            player.getInventory().placeItemBackInInventory(fireplace.take());
            level.playSound(null, pos, SoundEvents.WOOD_HIT, SoundSource.BLOCKS, 1, 0.8F);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    /** Whether a click was meant for the fire, and not for the masonry around it. */
    private static boolean isAtFire(BlockState state, BlockPos pos, BlockHitResult hit) {
        Vec3 at = onFixture(state, pos, hit.getLocation());
        boolean outside = at.x < 0.01 || at.x > 15.99 || at.y > 15.99 || at.y < 0.01 || at.z < 0.01;
        return hit.getDirection() == state.getValue(FACING) || !outside;
    }

    public static boolean isLit(BlockState state) {
        return state.getBlock() instanceof FireplaceBlock && state.getValue(LIT);
    }

    /** Lights every fireplace of the row that has something to burn. */
    public static void light(Level level, BlockPos pos, BlockState state) {
        for (BlockPos fire : row(level, pos, state)) {
            BlockState at = level.getBlockState(fire);
            if (!isLit(at) && level.getBlockEntity(fire) instanceof FireplaceBlockEntity fireplace && fireplace.hasLogs()) {
                level.setBlockAndUpdate(fire, at.setValue(LIT, true));
            }
        }
    }

    private static void putOut(Level level, BlockPos pos, BlockState state) {
        for (BlockPos fire : row(level, pos, state)) {
            BlockState at = level.getBlockState(fire);
            if (isLit(at)) {
                level.setBlockAndUpdate(fire, at.setValue(LIT, false));
            }
        }
        level.playSound(null, pos, SoundEvents.GENERIC_EXTINGUISH_FIRE, SoundSource.BLOCKS, 0.7F, 1);
    }

    @Override
    protected void onProjectileHit(Level level, BlockState state, BlockHitResult hit, Projectile projectile) {
        BlockPos pos = hit.getBlockPos();
        if (!level.isClientSide && projectile.isOnFire() && projectile.mayInteract(level, pos) && isAtFire(state, pos, hit)) {
            light(level, pos, state);
        }
    }

    @Override
    protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
        if (state.getValue(LIT) && entity instanceof LivingEntity) {
            entity.hurt(level.damageSources().inFire(), 1);
        }
        super.entityInside(state, level, pos, entity);
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (!state.getValue(LIT)) {
            return;
        }
        if (random.nextInt(10) == 0) {
            level.playLocalSound(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, SoundEvents.CAMPFIRE_CRACKLE, SoundSource.BLOCKS, 0.5F + random.nextFloat(), random.nextFloat() * 0.7F + 0.6F, false);
        }
        if (random.nextInt(4) == 0) {
            Vec3 spark = inWorld(state, pos, 5 + 6 * random.nextDouble(), 5 + 3 * random.nextDouble(), 6 + 4 * random.nextDouble());
            level.addParticle(random.nextInt(3) == 0 ? ParticleTypes.LAVA : ParticleTypes.SMALL_FLAME, spark.x, spark.y, spark.z, 0, 0.01, 0);
        }
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new FireplaceBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return !state.getValue(LIT) ? null
                : ModBlockEntities.ticker(type, ModBlockEntities.FIREPLACE.get(), level.isClientSide ? FireplaceBlockEntity::smoke : FireplaceBlockEntity::burn);
    }

    // ---------------------------------------------------------------- layers

    @Override
    public List<EnumProperty<?>> surfaces() {
        return SURFACES;
    }

    @Override
    public EnumProperty<?> surfaceAt(BlockGetter level, BlockPos pos, BlockState state, Direction face, Vec3 local) {
        return FINISH;
    }

    @Nullable
    @Override
    public EnumProperty<?> surfaceFor(BuildLayer layer, BlockGetter level, BlockPos pos, BlockState state, Direction face, Vec3 local) {
        return layer instanceof MasonryFinish ? FINISH : null;
    }

    @Nullable
    @Override
    public Component obstacleTo(BuildLayer layer, BlockState state) {
        return ChimneyBlock.paintObstacle(layer, state);
    }

    @Override
    public BlockPos targetOf(BuildLayer layer, BlockGetter level, BlockPos pos, BlockState state) {
        return ChimneyBlock.chimneyTarget(layer, level, pos, state);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof FireplaceBlockEntity fireplace) {
            fireplace.dropLogs();
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    @Override
    protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        List<ItemStack> drops = new ArrayList<>(super.getDrops(state, params));
        if (!drops.isEmpty()) {
            addLayerDrops(state, drops);
        }
        return drops;
    }
}
