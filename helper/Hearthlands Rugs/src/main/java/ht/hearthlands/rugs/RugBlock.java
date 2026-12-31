package ht.hearthlands.rugs;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.block.state.properties.RotationSegment;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A rug on the floor in 16 directions or, for a phantom and a dragon, flying under a chain or another block. On walls rugs hang in item frames, see FramedRugs. Only its middle is a real block without
 * collision, so everybody walks over it, and large rugs just look larger than their block.
 */
public class RugBlock extends BaseEntityBlock {
    public static final MapCodec<RugBlock> CODEC = simpleCodec(RugBlock::new);
    /** Where the head points, like a standing sign. */
    public static final IntegerProperty ROTATION = BlockStateProperties.ROTATION_16;
    public static final EnumProperty<Place> PLACE = EnumProperty.create("place", Place.class);
    /** Animals whose rug can also hang under a chain, as if it was flying. */
    public static final TagKey<EntityType<?>> CAN_HANG = TagKey.create(Registries.ENTITY_TYPE, HearthlandsRugs.id("can_hang"));

    public enum Place implements StringRepresentable {
        FLOOR, HANGING;

        @Override
        public String getSerializedName() {
            return name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    private static final VoxelShape FLOOR = Block.box(0, 0, 0, 16, 1.5, 16);
    private static final VoxelShape FLYING = Block.box(3, 6, 3, 13, 16, 13);

    public RugBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(ROTATION, 0).setValue(PLACE, Place.FLOOR));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(ROTATION, PLACE);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction side = context.getClickedFace();
        EntityType<?> type = RugAnimals.type(RugAnimals.animal(context.getItemInHand()));
        boolean hang = side == Direction.DOWN && type != null && type.is(CAN_HANG);
        int turn = RotationSegment.convertToSegment(context.getRotation() + 180); // the head looks at the player
        BlockState state = defaultBlockState().setValue(PLACE, hang ? Place.HANGING : Place.FLOOR)
                    .setValue(ROTATION, hang ? Math.round(turn / 4F) * 4 % 16 : turn); // flying ones stay square, so chains fit
        return state.canSurvive(context.getLevel(), context.getClickedPos()) ? state : null;
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        if (state.getValue(PLACE) == Place.HANGING) {
            return Block.canSupportCenter(level, pos.above(), Direction.DOWN); // like a lantern: chains, fences, ceilings
        }
        return !level.isEmptyBlock(pos.below()); // like a carpet
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighbour, LevelAccessor level, BlockPos pos, BlockPos neighbourPos) {
        return state.canSurvive(level, pos) ? super.updateShape(state, direction, neighbour, level, pos, neighbourPos) : Blocks.AIR.defaultBlockState();
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!level.isClientSide() && state.getValue(PLACE) == Place.HANGING) {
            RugHookBlock.place(level, pos, state, RugAnimals.animal(stack));
        }
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moved) {
        if (!level.isClientSide() && state.getValue(PLACE) == Place.HANGING && !next.is(this) && level.getBlockEntity(pos) instanceof RugBlockEntity rug) {
            RugHookBlock.remove(level, pos, state, rug.animal());
        }
        super.onRemove(state, level, pos, next, moved);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(PLACE) == Place.FLOOR ? FLOOR : FLYING;
    }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return true;
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.ENTITYBLOCK_ANIMATED;
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(ROTATION, rotation.rotate(state.getValue(ROTATION), 16));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.setValue(ROTATION, mirror.mirror(state.getValue(ROTATION), 16));
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new RugBlockEntity(pos, state);
    }

    @Override
    public ItemStack getCloneItemStack(BlockState state, HitResult target, LevelReader level, BlockPos pos, net.minecraft.world.entity.player.Player player) {
        return level.getBlockEntity(pos) instanceof RugBlockEntity rug ? RugAnimals.rug(rug.animal()) : super.getCloneItemStack(state, target, level, pos, player);
    }
}
