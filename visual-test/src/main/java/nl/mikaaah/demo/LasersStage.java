package nl.mikaaah.demo;

import com.mojang.authlib.GameProfile;
import com.simibubi.create.content.kinetics.motor.CreativeMotorBlockEntity;
import com.simibubi.create.content.logistics.depot.DepotBlockEntity;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import nl.mikaaah.alchemicallaser.LaserBlockEntity;
import nl.mikaaah.creationaugmenter.CreationAugmenterBlockEntity;

/** Integrated server fixture. The machines, lenses and inputs all use real survival interactions. */
public final class LasersStage {
    private LasersStage() {}

    public static final int EMITTER_RPM = 48;
    public static final int AUGMENTER_RPM = 192;
    private static final BlockPos LEFT = new BlockPos(-2, 65, 0);
    private static final BlockPos RIGHT = new BlockPos(2, 65, 0);

    private static Block block(String id) {
        Block block = BuiltInRegistries.BLOCK.get(ResourceLocation.parse(id));
        if (block == Blocks.AIR) throw new IllegalStateException("Missing block " + id);
        return block;
    }

    private static void station(ServerLevel level, BlockPos depot, Direction outside, int rpm) {
        level.setBlockAndUpdate(depot, block("create:depot").defaultBlockState());
        for (int dy = 1; dy <= 3; dy++) {
            if (!level.isEmptyBlock(depot.above(dy))) {
                throw new IllegalStateException("Blocked laser path at " + depot.above(dy));
            }
        }
        BlockPos head = depot.above(3);
        BlockPos motor = head.relative(outside, 3);
        level.setBlockAndUpdate(motor, block("create:creative_motor").defaultBlockState()
            .setValue(BlockStateProperties.FACING, outside.getOpposite()));
        ((CreativeMotorBlockEntity) level.getBlockEntity(motor)).generatedSpeed.setValue(rpm);
        for (int offset = 2; offset >= 1; offset--) {
            level.setBlockAndUpdate(head.relative(outside, offset),
                block("create:shaft").defaultBlockState()
                    .setValue(BlockStateProperties.AXIS, Direction.Axis.X));
        }
    }

    public static void setup(ServerLevel level) {
        station(level, LEFT, Direction.WEST, EMITTER_RPM);
        station(level, RIGHT, Direction.EAST, AUGMENTER_RPM);
    }

    private static void click(ServerLevel level, BlockPos pos, Direction face, ItemStack stack) {
        if (stack.isEmpty()) throw new IllegalStateException("Missing item at " + pos);
        var player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "LaserTest"));
        player.moveTo(pos.getX() + .5, 65, pos.getZ() + 2.5, 180, face == Direction.UP ? 25 : -40);
        player.setGameMode(GameType.SURVIVAL);
        var hand = InteractionHand.MAIN_HAND;
        player.setItemInHand(hand, stack);
        var hit = new BlockHitResult(
            Vec3.atCenterOf(pos).relative(face, face == Direction.UP ? .3125 : .5), face, pos, false);
        var result = player.gameMode.useItemOn(player, level, stack, hand, hit);
        if (!result.consumesAction()) {
            throw new IllegalStateException("Interaction failed at " + pos + ": " + result);
        }
    }

    private static void place(ServerLevel level, BlockPos depot, String id) {
        var machine = block(id);
        click(level, depot, Direction.UP, new ItemStack(machine));
        var state = level.getBlockState(depot.above(3));
        if (!state.is(machine)
            || state.getValue(BlockStateProperties.HORIZONTAL_FACING).getAxis() != Direction.Axis.X
            || !level.isEmptyBlock(depot.above()) || !level.isEmptyBlock(depot.above(2))) {
            throw new IllegalStateException("Bad auto-placement of " + id + " over " + depot + ": " + state);
        }
        System.out.println("LASER_STAGE auto-placement " + id + " " + depot + " -> " + depot.above(3));
    }

    public static void placeEmitter(ServerLevel level) {
        place(level, LEFT, "alchemicallaser:laser_emitter");
    }

    public static void placeAugmenter(ServerLevel level) {
        place(level, RIGHT, "creationaugmenter:creation_augmenter");
    }

    private static void lens(ServerLevel level, BlockPos depot, String id) {
        click(level, depot.above(3), Direction.SOUTH,
            new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(id))));
    }

    public static void loadLenses(ServerLevel level) {
        lens(level, LEFT, "alchemicallaser:power_lens");
        lens(level, RIGHT, "creationaugmenter:transmutation_lens");
        if (emitter(level).lens().isEmpty() || augmenter(level).lens().isEmpty()) {
            throw new IllegalStateException("Lens installation failed");
        }
    }

    public static void start(ServerLevel level) {
        if (!emitter(level).hasPower() || !augmenter(level).hasPower()) {
            throw new IllegalStateException("Unpowered station: " + status(level));
        }
        click(level, LEFT, Direction.UP, new ItemStack(Items.SAND));
        click(level, RIGHT, Direction.UP, new ItemStack(Items.DIAMOND));
        System.out.println("LASER_STAGE inputs " + status(level));
    }

    private static LaserBlockEntity emitter(ServerLevel level) {
        return (LaserBlockEntity) level.getBlockEntity(LEFT.above(3));
    }

    private static CreationAugmenterBlockEntity augmenter(ServerLevel level) {
        return (CreationAugmenterBlockEntity) level.getBlockEntity(RIGHT.above(3));
    }

    private static ItemStack held(ServerLevel level, BlockPos depot) {
        return level.getBlockEntity(depot) instanceof DepotBlockEntity d ? d.getHeldItem() : ItemStack.EMPTY;
    }

    public static boolean emitterActive(ServerLevel level) {
        return emitter(level) != null && emitter(level).isBeamActive();
    }

    public static boolean augmenterActive(ServerLevel level) {
        return augmenter(level) != null && augmenter(level).isBeamActive();
    }

    public static boolean done(ServerLevel level) {
        var left = held(level, LEFT);
        var right = held(level, RIGHT);
        return left.is(Items.GLASS) && left.getCount() == 1
            && right.is(Items.EMERALD) && right.getCount() == 2;
    }

    public static String status(ServerLevel level) {
        var e = emitter(level);
        var a = augmenter(level);
        return "emitter=" + (e == null ? "absent" : e.phase + "@" + e.getSpeed())
            + " left=" + held(level, LEFT)
            + " augmenter=" + (a == null ? "absent" : a.getPhase() + "@" + a.getSpeed())
            + " right=" + held(level, RIGHT);
    }
}
