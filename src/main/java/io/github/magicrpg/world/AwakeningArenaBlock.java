package io.github.magicrpg.world;

import java.util.Locale;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;

public final class AwakeningArenaBlock extends Block {
    public static final EnumProperty<Tile> TILE = EnumProperty.create("tile", Tile.class);

    public AwakeningArenaBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(TILE);
    }

    public enum Tile implements StringRepresentable {
        WHITE_STONE, DEEPSLATE, AMETHYST, LILAC_MOSAIC(9),
        HONEYSTONE, MOSSY_BRICKS, GOLDENWOOD, AMBER(10),
        TUFF, COPPER, WEATHERED_COPPER, COPPER_BULB(12),
        BASALT, DARK_PRISMARINE, PRISMARINE, SEA_LANTERN(13);

        private final String name = name().toLowerCase(Locale.ROOT);
        private final int light;

        Tile() {
            this(0);
        }

        Tile(int light) {
            this.light = light;
        }

        public int light() { return light; }

        @Override
        public String getSerializedName() { return name; }
    }
}
