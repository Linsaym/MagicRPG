package io.github.magicrpg.jar;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.block.BreakBlockEvent;
import org.jspecify.annotations.Nullable;

public final class ContainmentJarBlock extends BaseEntityBlock {
    private final JarSize size;

    public ContainmentJarBlock(Properties properties, JarSize size) {
        super(properties);
        this.size = size;
        registerDefaultState(defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH));
    }

    public JarSize size() {
        return size;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING,
            context.getHorizontalDirection().getOpposite());
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(BlockStateProperties.HORIZONTAL_FACING);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ContainmentJarEntity(pos, state);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return size.shape();
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity player, ItemStack stack) {
        if (level instanceof ServerLevel && level.getBlockEntity(pos) instanceof ContainmentJarEntity jar) {
            jar.setChanged();
            level.sendBlockUpdated(pos, state, state, UPDATE_CLIENTS);
        }
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
                                               BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof ContainmentJarEntity jar) || jar.contents() == null) {
            return InteractionResult.PASS;
        }
        if (level instanceof ServerLevel serverLevel) {
            jar.playAmbientSound(serverLevel);
        }
        return InteractionResult.SUCCESS;
    }

    public static void onAttack(PlayerInteractEvent.LeftClickBlock event) {
        var player = event.getEntity();
        var pos = event.getPos();
        if (event.getAction() == PlayerInteractEvent.LeftClickBlock.Action.START && !event.getUseBlock().isFalse()
            && !player.isSpectator() && player.isWithinBlockInteractionRange(pos, 1)
            && event.getLevel() instanceof ServerLevel level && level.mayInteract(player, pos)
            && level.getBlockEntity(pos) instanceof ContainmentJarEntity jar) {
            jar.reactToHit(level);
        }
    }

    public static void onBreak(BreakBlockEvent event) {
        var pos = event.getPos();
        var player = event.getPlayer();
        if (event.getLevel() instanceof ServerLevel level
            && event.getState().getBlock() instanceof ContainmentJarBlock block && block.size() == JarSize.BOSS
            && !player.isSpectator() && level.mayInteract(player, pos)
            && level.getBlockEntity(pos) instanceof ContainmentJarEntity jar
            && jar.tryAwakeningOnBreak(level, player)) {
            event.setCanceled(true);
        }
    }
}
