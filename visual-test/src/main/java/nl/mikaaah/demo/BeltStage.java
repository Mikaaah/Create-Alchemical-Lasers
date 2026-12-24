package nl.mikaaah.demo;

import com.mojang.authlib.GameProfile;
import com.simibubi.create.content.kinetics.belt.BeltBlock;
import com.simibubi.create.content.kinetics.belt.BeltBlockEntity;
import com.simibubi.create.content.kinetics.belt.item.BeltConnectorItem;
import com.simibubi.create.content.kinetics.belt.transport.TransportedItemStack;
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

/** The Growth Lens processes a passing stack. Create delivers the wheat to an adjacent Depot. */
public final class BeltStage {
    private BeltStage() {}
    public static final int EMITTER_RPM = 96;
    public static final int BELT_RPM = -32;
    private static final BlockPos CENTER = new BlockPos(0, 65, 16);
    private static final BlockPos HEAD = CENTER.above(3);
    private static final BlockPos LEFT = CENTER.west(2);
    private static final BlockPos RIGHT = CENTER.east(2);
    private static final BlockPos OUTPUT = RIGHT.east();

    private static Block block(String id) {
        Block block = BuiltInRegistries.BLOCK.get(ResourceLocation.parse(id));
        if (block == Blocks.AIR) throw new IllegalStateException("Missing block " + id);
        return block;
    }

    private static void power(ServerLevel level, BlockPos driven, int rpm) {
        BlockPos motor = driven.north(2);
        level.setBlockAndUpdate(motor, block("create:creative_motor").defaultBlockState()
            .setValue(BlockStateProperties.FACING, Direction.SOUTH));
        ((CreativeMotorBlockEntity) level.getBlockEntity(motor)).generatedSpeed.setValue(rpm);
        level.setBlockAndUpdate(driven.north(), block("create:shaft").defaultBlockState()
            .setValue(BlockStateProperties.AXIS, Direction.Axis.Z));
    }

    public static void setup(ServerLevel level) {
        var pulley = block("create:shaft").defaultBlockState()
            .setValue(BlockStateProperties.AXIS, Direction.Axis.Z);
        level.setBlockAndUpdate(LEFT, pulley);
        level.setBlockAndUpdate(RIGHT, pulley);
        BeltConnectorItem.createBelts(level, LEFT, RIGHT);
        BeltBlock.initBelt(level, CENTER);
        if (!level.getBlockState(CENTER).is(block("create:belt")))
            throw new IllegalStateException("Belt did not form");
        level.setBlockAndUpdate(OUTPUT, block("create:depot").defaultBlockState());
        power(level, LEFT, BELT_RPM);
        power(level, HEAD, EMITTER_RPM);
    }

    public static void place(ServerLevel level) {
        var player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "BeltTest"));
        player.moveTo(.5, 65, 18.5, 180, 25);
        player.setGameMode(GameType.SURVIVAL);
        var hand = InteractionHand.MAIN_HAND;
        var laser = block("alchemicallaser:laser_emitter");
        player.setItemInHand(hand, new ItemStack(laser));
        var hit = new BlockHitResult(Vec3.atCenterOf(CENTER).relative(Direction.UP, .3125),
            Direction.UP, CENTER, false);
        var result = player.gameMode.useItemOn(player, level, player.getItemInHand(hand), hand, hit);
        var state = level.getBlockState(HEAD);
        if (!result.consumesAction() || !state.is(laser)
            || state.getValue(BlockStateProperties.HORIZONTAL_FACING).getAxis() != Direction.Axis.Z
            || !level.isEmptyBlock(CENTER.above()) || !level.isEmptyBlock(CENTER.above(2))) {
            throw new IllegalStateException("Emitter did not auto-place across the belt: " + state);
        }
        player.setXRot(-40);
        var lens = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("alchemicallaser:growth_lens")));
        player.setItemInHand(hand, lens);
        var socket = new BlockHitResult(Vec3.atCenterOf(HEAD).relative(Direction.SOUTH, .5),
            Direction.SOUTH, HEAD, false);
        if (!player.gameMode.useItemOn(player, level, lens, hand, socket).consumesAction()
            || emitter(level).lens().isEmpty()) throw new IllegalStateException("Growth Lens did not install");
        System.out.println("LASER_STAGE belt auto-placement " + CENTER + " -> " + HEAD + " Growth Lens");
    }

    private static BeltBlockEntity controller(ServerLevel level) {
        return level.getBlockEntity(CENTER) instanceof BeltBlockEntity belt ? belt.getControllerBE() : null;
    }

    private static LaserBlockEntity emitter(ServerLevel level) {
        return level.getBlockEntity(HEAD) instanceof LaserBlockEntity laser ? laser : null;
    }

    public static void start(ServerLevel level) {
        var belt = controller(level);
        if (belt == null || belt.getSpeed() == 0 || !emitter(level).hasPower()
            || belt.getMovementFacing() != Direction.EAST) {
            throw new IllegalStateException("Belt setup error: " + status(level));
        }
        var input = new TransportedItemStack(new ItemStack(Items.WHEAT_SEEDS));
        int index = belt.getDirectionAwareBeltMovementSpeed() > 0 ? 0 : belt.beltLength - 1;
        input.insertedAt = index;
        input.prevBeltPosition = input.beltPosition = index + .5f;
        belt.getInventory().addItem(input);
        System.out.println("LASER_STAGE inserted wheat seeds " + status(level));
    }

    public static boolean emitterActive(ServerLevel level) {
        return emitter(level) != null && emitter(level).isBeamActive();
    }

    public static boolean done(ServerLevel level) {
        return level.getBlockEntity(OUTPUT) instanceof DepotBlockEntity depot
            && depot.getHeldItem().is(Items.WHEAT);
    }

    public static String status(ServerLevel level) {
        var belt = controller(level);
        var laser = emitter(level);
        return "belt=" + (belt == null ? "absent" : belt.getMovementFacing() + "@" + belt.getSpeed()
            + " items=" + belt.getInventory().getTransportedItems().stream()
                .map(stack -> stack.stack + "@" + stack.beltPosition).toList())
            + " laser=" + (laser == null ? "absent" : laser.phase + "@" + laser.getSpeed())
            + " output=" + (level.getBlockEntity(OUTPUT) instanceof DepotBlockEntity depot
                ? depot.getHeldItem() : "absent");
    }
}
