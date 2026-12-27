package nl.mikaaah.demo;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import static net.minecraft.world.level.block.Blocks.*;

final class Workshop {
    private final ServerLevel level;
    private final int z;
    private Workshop(ServerLevel l,int z) {this.level=l; this.z=z;}
    private void block(int x,int y,int depth,Block b) {
        level.setBlock(new BlockPos(x,y,z+depth),b.defaultBlockState(),2);
    }
    private void lamp(int x, int y, int depth) {
        for(int h=y+1;h<=71;h++) block(x,h,depth,CHAIN);
        level.setBlock(new BlockPos(x,y,z+depth),LANTERN.defaultBlockState().setValue(BlockStateProperties.HANGING,true),2);
    }
    private void beam(int x, int y,int depth) {
        level.setBlock(new BlockPos(x,y,z+depth),STRIPPED_DARK_OAK_LOG.defaultBlockState().setValue(BlockStateProperties.AXIS,Direction.Axis.X),2);
    }
    static void build(ServerLevel level,int z) {new Workshop(level,z).place();}
    private void place() {
        Block alloy=BuiltInRegistries.BLOCK.get(ResourceLocation.parse("create:andesite_casing"));
        for(int x=-10;x<=10;x++) {
            int k=Math.abs(x);
            for(int d=-6;d<=10;d++){
                Block b = d > 2 || d < -2 ? SPRUCE_PLANKS : POLISHED_TUFF;
                if(d==2||d==-2) b=POLISHED_DEEPSLATE;
                if(d==0) b=(k==2||k==0||k==3)?alloy:POLISHED_ANDESITE;
                if(k==5) b=DEEPSLATE_TILES;
                block(x,64,d,b);
            }
            for(int y=65;y<=73;y++){
                boolean window=k>=5 && k<=7 && y>=67 && y<=70;
                Block rear= y<=65?DEEPSLATE_BRICKS:y==66?POLISHED_DEEPSLATE:TUFF_BRICKS;
                if(k==0||k==4||k==8) rear=STRIPPED_DARK_OAK_LOG;
                if(y==71)rear=SPRUCE_PLANKS;
                if(window) rear=LIGHT_BLUE_STAINED_GLASS;
                block(x,y,-4,rear);
                if(window && (y<=67 || k==7&&y<=68)) block(x,y,-6,AZALEA_LEAVES);
                if(k==0 || k==4 || k==8) block(x,y,-3,
                    y==65||y==70 ? DEEPSLATE_TILES : y==66||y==69 ? WAXED_EXPOSED_CUT_COPPER : STRIPPED_SPRUCE_LOG);
            }
            beam(x,71,-3);
            beam(x,72,-2);
            if(k>=5 && k<=7)block(x,66,-3,WAXED_OXIDIZED_CUT_COPPER);
            if(k==5) {
                for (int h=65;h<=71;h++) {
                    if(h!=68)block(x,h,0,h==65||h==69?POLISHED_DEEPSLATE:STRIPPED_DARK_OAK_LOG);
                    block(x,h,1,h==65||h==69?POLISHED_DEEPSLATE:h==68?alloy:STRIPPED_SPRUCE_LOG);
                }
            }
        }
        for(int side:new int[]{-1,1}) {
            lamp(side*5,68,-2);
            block(side*6,67,-3,POTTED_AZALEA_BUSH);
            for(int i=1;i<=3;i++) block(side*i,65,-3,POLISHED_DEEPSLATE);
        }
        if(z==0)lamp(0,68,-2);
        else {lamp(-3,68,-2);lamp(3,68,-2);}
    }
}
