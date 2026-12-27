package nl.mikaaah.demo;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import static net.minecraft.world.level.block.Blocks.*;

/** Greenhouse surrounding the belt. Free space along the center lines for the two drives. */
final class GalleryFarm {
    private static void set(ServerLevel level,int x,int y,int z,Block block) {
        level.setBlock(new BlockPos(x,y,16+z),block.defaultBlockState(),2);
    }
    static void build(ServerLevel level) {
        Block alloy=BuiltInRegistries.BLOCK.get(ResourceLocation.parse("create:andesite_casing"));
        for(int x=-15;x<=15;x++){
            int a=Math.abs(x);
            for(int d=-9;d<=9;d++){
                Block floor=d<=-2?DIRT:d==0?alloy:d==1?POLISHED_ANDESITE:SPRUCE_PLANKS;
                if(d==-1||d==2)floor=STRIPPED_SPRUCE_LOG;
                set(level,x,64,d,floor);
                if(d<=-2 && d>=-5){
                    level.setBlock(new BlockPos(x,64,16+d),FARMLAND.defaultBlockState().setValue(net.minecraft.world.level.block.FarmBlock.MOISTURE,7),2);
                    level.setBlock(new BlockPos(x,65,16+d),WHEAT.defaultBlockState().setValue(net.minecraft.world.level.block.CropBlock.AGE,(a+3*d)%9==0?6:7),2);
                }
            }
            set(level,x,64,-6,WATER);
            for(int y=65;y<=74;y++){
                boolean post=a%5==0;
                Block wall=post?STRIPPED_SPRUCE_LOG:y<=65?MOSSY_STONE_BRICKS:y==66?WAXED_OXIDIZED_CUT_COPPER:GLASS;
                if(y==71)wall=SPRUCE_PLANKS;
                set(level,x,y,-7,wall);
                if(y<67+(a%3))set(level,x,y,-8,AZALEA_LEAVES);
                if(y==67+(a%3))set(level,x,y,-8,a%3==0?FLOWERING_AZALEA_LEAVES:OAK_LEAVES);
            }
            set(level,x,71,-4,SPRUCE_PLANKS);
            if(a%5==2){
                for(int y=69;y<=70;y++)set(level,x,y,-4,CHAIN);
                level.setBlock(new BlockPos(x,68,12),LANTERN.defaultBlockState().setValue(BlockStateProperties.HANGING,true),2);
            }
        }
        for(int x:new int[]{-5,5}){
            for(int y=65;y<=72;y++)set(level,x,y,-1,y==65||y==70?WAXED_OXIDIZED_CUT_COPPER:STRIPPED_DARK_OAK_LOG);
            for(int z=-6;z<8;z++)set(level,x,71,z,STRIPPED_SPRUCE_LOG);
            for(int z=0;z<=1;z++){
                set(level,x,65,z,BARREL);
                set(level,x,66,z,z==0?HAY_BLOCK:FLOWERING_AZALEA_LEAVES);
            }
        }
        for(int x=-1;x<=1;x++){
            for(int y=65;y<=71;y++) {
                if(x==0 && y==68)continue;
                set(level,x,y,-2,x==0?STRIPPED_DARK_OAK_LOG:y==68?alloy:y==66||y==70?WAXED_EXPOSED_CUT_COPPER:STRIPPED_SPRUCE_LOG);
            }
        }
        for(int x=-3;x<=3;x++) {
            if(x!=-2&&x!=0&&x!=2) {
                set(level,x,65,-1,WAXED_OXIDIZED_CUT_COPPER);
                set(level,x,66,-1,OAK_LEAVES);
            }
        }
    }
}
