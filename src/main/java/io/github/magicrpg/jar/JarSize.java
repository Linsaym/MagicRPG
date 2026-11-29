package io.github.magicrpg.jar;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public enum JarSize {
    REGULAR(4.55, 0, 8.85, 3.55, 11.75, 0.055, 0.40F, 0.46F),
    BOSS(6.75, 1.8, 12.3, 4.95, 16, 0.15, 0.67F, 0.59F);

    private final VoxelShape shape;
    private final double innerFloor;
    private final float innerWidth;
    private final float innerHeight;

    JarSize(double bodyRadius, double baseHeight, double shoulderY, double lidRadius, double totalHeight,
            double innerFloor, float innerWidth, float innerHeight) {
        var body = box(bodyRadius, baseHeight, shoulderY);
        var neck = box(lidRadius, shoulderY, totalHeight);
        this.shape = baseHeight == 0 ? Shapes.or(body, neck) : Shapes.or(box(7.55, 0, baseHeight), body, neck);
        this.innerFloor = innerFloor;
        this.innerWidth = innerWidth;
        this.innerHeight = innerHeight;
    }

    VoxelShape shape() {
        return shape;
    }

    public double innerFloor() {
        return innerFloor;
    }

    public float fit(LivingEntity entity) {
        return Math.min(0.67F, Math.min(innerWidth / Math.max(0.1F, entity.getBbWidth()),
            innerHeight / Math.max(0.1F, entity.getBbHeight())));
    }

    private static VoxelShape box(double radius, double bottom, double top) {
        return Block.box(8 - radius, bottom, 8 - radius, 8 + radius, top, 8 + radius);
    }
}
