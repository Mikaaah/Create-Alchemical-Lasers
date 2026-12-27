package nl.mikaaah.demo;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.decoration.GlowItemFrame;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import static net.minecraft.world.level.block.Blocks.*;

/** Camera at (0.5, 65.38, 42.40) with yaw 180, pitch 0, vertical FOV 40. */
final class LensGallery {
    private static Block create(String name) {
        return BuiltInRegistries.BLOCK.get(ResourceLocation.parse("create:" + name));
    }

    private static void block(ServerLevel level, int x, int y, int z, Block material) {
        level.setBlock(new BlockPos(x,y,z), material.defaultBlockState(), 2);
    }

    private static void display(ServerLevel level, int x, int y, String name) {
        var stack = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(name + "_lens")));
        if (stack.isEmpty()) throw new IllegalStateException("Unknown lens " + name);
        var frame = new GlowItemFrame(level, new BlockPos(x,y,37), Direction.SOUTH);
        frame.setItem(stack);
        if (!level.addFreshEntity(frame)) throw new IllegalStateException("Missing frame " + name);
    }

    static void build(ServerLevel level) {
        Block iron = create("andesite_casing");
        Block brass = create("brass_casing");
        for (int x = -6; x <= 6; x++) {
            int k = Math.abs(x);
            for (int y = 63; y <= 71; y++) {
                block(level,x,y,36, k > 2 ? TUFF_BRICKS : STRIPPED_DARK_OAK_LOG);
            }
            if (k > 3) continue;
            for (int y : new int[]{65,68}) {
                level.setBlock(new BlockPos(x,y,36), STRIPPED_SPRUCE_LOG.defaultBlockState()
                    .setValue(BlockStateProperties.AXIS, Direction.Axis.X), 2);
                block(level,x,y,37, k==3 ? brass : k==2 ? WAXED_EXPOSED_CUT_COPPER : DARK_OAK_PLANKS);
            }
            if (k == 3) {
                for (int y = 66; y <= 67; y++) block(level,x,y,37,STRIPPED_DARK_OAK_LOG);
                continue;
            }
            block(level,x,67,36,iron);
            block(level,x,66,36,k == 2 ? POLISHED_DEEPSLATE : brass);
            if (k==2) block(level,x,66,37,LANTERN);
        }
        String[] standard={"power","growth","splitting","convergence","eclipse"};
        String[] creative={"unbreaking","transmutation","absolute_conversion"};
        for (int i=0;i<standard.length;i++) display(level,i-2,67,"alchemicallaser:"+standard[i]);
        for (int i=0;i<creative.length;i++) display(level,i-1,66,"creationaugmenter:"+creative[i]);
    }
}
