package io.github.magicrpg.world;

import java.util.ArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.neoforged.neoforge.common.util.BlockSnapshot;

public final class AwakeningSealBlock extends Block {
    private static final IntegerProperty TILE = IntegerProperty.create("tile", 0, 8);
    private static final int CENTER = 4;
    private static final int FLAGS = UPDATE_CLIENTS | UPDATE_SKIP_ALL_SIDEEFFECTS;

    public AwakeningSealBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(TILE, CENTER));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(TILE);
    }

    private static BlockPos tilePosition(BlockPos center, int tile) {
        return center.offset(tile % 3 - 1, 0, tile / 3 - 1);
    }

    public boolean isComplete(Level level, BlockPos center) {
        for (int tile = 0; tile < 9; tile++) {
            BlockPos pos = tilePosition(center, tile);
            if (!level.hasChunkAt(pos) || !isTile(level.getBlockState(pos), tile)) {
                return false;
            }
        }
        return true;
    }

    private boolean isTile(BlockState state, int tile) {
        return state.is(this) && state.getValue(TILE) == tile;
    }

    @Override
    protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean moved) {
        super.affectNeighborsAfterRemoval(state, level, pos, moved);
        int tile = state.getValue(TILE);
        BlockPos center = pos.offset(1 - tile % 3, 0, 1 - tile / 3);
        for (int next = 0; next < 9; next++) {
            BlockPos other = tilePosition(center, next);
            if (next != tile && isTile(level.getBlockState(other), next)) {
                // Skip this callback for the other eight tiles.
                level.setBlock(other, Blocks.AIR.defaultBlockState(),
                    UPDATE_SKIP_ALL_SIDEEFFECTS | UPDATE_CLIENTS | UPDATE_KNOWN_SHAPE);
            }
        }
    }

    public BlockItem createItem(Item.Properties properties) {
        return new SealItem(this, properties);
    }

    private static final class SealItem extends BlockItem {
        private SealItem(AwakeningSealBlock block, Item.Properties properties) {
            super(block, properties);
        }

        @Override
        public InteractionResult place(BlockPlaceContext context) {
            return super.place(new BlockPlaceContext(context) {
                @Override
                public boolean canPlace() {
                    return true;
                }
            });
        }

        @Override
        protected boolean placeBlock(BlockPlaceContext context, BlockState centerState) {
            var level = context.getLevel();
            var center = context.getClickedPos();
            var player = context.getPlayer();
            var collision = player == null ? CollisionContext.empty() : CollisionContext.of(player);
            for (int tile = 0; tile < 9; tile++) {
                BlockPos pos = tilePosition(center, tile);
                if (!level.isInWorldBounds(pos) || !level.getWorldBorder().isWithinBounds(pos) || !level.hasChunkAt(pos)
                    || player != null && (!level.mayInteract(player, pos)
                        || !player.mayUseItemAt(pos, Direction.UP, context.getItemInHand()))
                    || !level.isUnobstructed(centerState, pos, collision)) {
                    return false;
                }
            }

            var placed = new ArrayList<BlockSnapshot>(9);
            for (int tile = 0; tile < 9; tile++) {
                var pos = tilePosition(center, tile);
                var replacement = centerState.setValue(TILE, tile);
                if (level.getBlockState(pos) == replacement) {
                    continue;
                }
                var original = BlockSnapshot.create(level.dimension(), level, pos, FLAGS);
                if (!level.setBlock(pos, replacement, FLAGS)) {
                    for (var snapshot : placed.reversed()) {
                        snapshot.restore();
                    }
                    return false;
                }
                placed.add(original);
            }
            return !placed.isEmpty();
        }
    }
}
