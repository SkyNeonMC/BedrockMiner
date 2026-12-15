package com.bedrockminer.logic;

import com.bedrockminer.Settings;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;

public final class Miner {
    private enum Step {
        PLACE("放置活塞"), LEVER("放置拉杆"), POWER("接通电源"), EXTEND("等待活塞伸出"),
        MINE("挖掘活塞"), CHECK("确认结果"), CLEAN("清理现场");

        final String label;

        Step(String label) {
            this.label = label;
        }
    }

    public record Progress(BlockPos target, List<BlockPos> waiting, String label, int stage, int stages) {}
    private static final Settings settings = Settings.INSTANCE;
    private static volatile Progress progress;
    private static Miner job;
    private final Deque<BlockPos> waiting;
    private final Minecraft mc;
    private final LocalPlayer player;
    private final ClientLevel level;
    private final BlockPos target, base, lever;
    private final int original;
    private Step step = Step.PLACE;
    private int ticks;
    private boolean cutting;
    private boolean mining;

    private Miner(Minecraft mc, BlockPos target, BlockPos lever, Deque<BlockPos> waiting) {
        this.mc = mc;
        player = mc.player;
        level = mc.level;
        original = player.getInventory().getSelectedSlot();
        this.target = target;
        base = target.above();
        this.lever = lever;
        this.waiting = waiting;
        if (!settings.automatic) step = Step.EXTEND;
    }

    public static Progress progress() {
        return progress;
    }

    public static boolean active() {
        return job != null;
    }

    public static boolean onAttack(Minecraft mc) {
        if (!active() && settings.automatic && mc.player.getMainHandItem().getItem() != Items.PISTON) return false;
        return startTarget(mc);
    }

    public static boolean startTarget(Minecraft mc) {
        if (!settings.enabled || mc.gameMode.getPlayerMode() != GameType.SURVIVAL
                || mc.player.isShiftKeyDown() || !(mc.hitResult instanceof BlockHitResult hit)
                || hit.getType() != HitResult.Type.BLOCK) return active();

        BlockPos pos = hit.getBlockPos().immutable();
        BlockState block = mc.level.getBlockState(pos);
        if (active()) {
            if (settings.automatic && settings.batch && block.getBlock() == Blocks.BEDROCK
                    && !pos.equals(job.target) && !job.waiting.contains(pos)) {
                if (job.waiting.size() < 7) {
                    job.waiting.addLast(pos.immutable());
                    job.publish();
                } else mc.player.sendOverlayMessage(Component.literal("最多同时选择 8 块基岩"));
            }
            return true;
        }

        if (!settings.automatic) {
            if (block.getBlock() != Blocks.PISTON || block.getValue(PistonBaseBlock.FACING) != Direction.UP
                    || !block.getValue(PistonBaseBlock.EXTENDED)
                    || mc.level.getBlockState(pos.below()).getBlock() != Blocks.BEDROCK) return false;
            for (Direction side : Direction.Plane.HORIZONTAL) {
                BlockPos lever = pos.relative(side);
                BlockState power = mc.level.getBlockState(lever);
                if (power.getBlock() == Blocks.LEVER && power.getValue(LeverBlock.POWERED)) {
                    job = new Miner(mc, pos.below(), lever, new ArrayDeque<>());
                    job.publish();
                    return true;
                }
            }
            return false;
        }
        if (block.getBlock() != Blocks.BEDROCK) return false;
        job = plan(mc, pos, new ArrayDeque<>());
        if (job == null) mc.player.sendOverlayMessage(Component.literal("上方需留两格空气，旁边需有拉杆落脚点"));
        else job.publish();
        return true;
    }

    private static Miner plan(Minecraft mc, BlockPos target, Deque<BlockPos> waiting) {
        if (mc.level.getBlockState(target).getBlock() != Blocks.BEDROCK
                || !mc.player.isWithinBlockInteractionRange(target, 0)) return null;
        if (mc.level.isEmptyBlock(target.above()) && mc.level.isEmptyBlock(target.above(2))) {
            for (Direction side : Direction.Plane.HORIZONTAL) {
                BlockPos support = target.relative(side);
                if (mc.level.isEmptyBlock(support.above())
                        && mc.level.getBlockState(support).isFaceSturdy(mc.level, support, Direction.UP)
                        && mc.player.isWithinBlockInteractionRange(support, 0)
                        && mc.player.isWithinBlockInteractionRange(support.above(), 0)) {
                    return new Miner(mc, target, support.above(), waiting);
                }
            }
        }
        return null;
    }

    public static void tick(Minecraft mc) {
        if (job == null) return;
        if (mc.level != job.level || mc.player != job.player || mc.gameMode == null) {
            job = null;
            progress = null;
            return;
        }
        job.advance();
    }

    private BlockState state(BlockPos pos) {
        return level.getBlockState(pos);
    }

    private void finish(String message) {
        if (mining) mc.gameMode.stopDestroyBlock();
        player.getInventory().setSelectedSlot(original);
        player.sendOverlayMessage(Component.literal(message));
        job = null;
        progress = null;
    }

    private void complete() {
        finish("基岩已破除，累计成功 " + settings.successes + " 次");
        while (!waiting.isEmpty()) {
            job = plan(mc, waiting.removeFirst(), waiting);
            if (job != null) {
                job.publish();
                return;
            }
            player.sendOverlayMessage(Component.literal("已跳过超出距离或空间不足的目标"));
        }
    }

    private void publish() {
        int first = settings.automatic ? Step.PLACE.ordinal() : Step.EXTEND.ordinal();
        int last = settings.cleanup ? Step.CLEAN.ordinal() : Step.CHECK.ordinal();
        progress = new Progress(target, List.copyOf(waiting), step.label, step.ordinal() - first + 1, last - first + 1);
    }

    private void next(Step step) {
        this.step = step;
        ticks = 0;
        publish();
    }

    private boolean use(BlockPos support) {
        Vec3 point = Vec3.atCenterOf(support).add(0, 0.5, 0);
        BlockHitResult hit = new BlockHitResult(point, Direction.UP, support, false);
        return mc.gameMode.useItemOn(player, InteractionHand.MAIN_HAND, hit).consumesAction();
    }

    private void rotate(float pitch) {
        player.setXRot(pitch);
        player.connection.send(new ServerboundMovePlayerPacket.Rot(
                player.getYRot(), pitch, player.onGround(), player.horizontalCollision));
    }

    private int pistonSlot() {
        var inventory = player.getInventory();
        for (int slot = 0; slot < 9; slot++) {
            if (inventory.getItem(slot).getItem() == Items.PISTON) return slot;
        }
        return -1;
    }

    private boolean place(float pitch) {
        int slot = pistonSlot();
        if (slot < 0) return false;
        player.getInventory().setSelectedSlot(slot);
        float saved = player.getXRot();
        try {
            rotate(pitch);
            return use(target);
        } finally {
            rotate(saved);
        }
    }

    private void selectTool(BlockState block) {
        var inventory = player.getInventory();
        if (!settings.switchTool) {
            inventory.setSelectedSlot(original);
            return;
        }
        int best = original;
        for (int slot = 0; slot < 9; slot++) {
            if (inventory.getItem(slot).getDestroySpeed(block) > inventory.getItem(best).getDestroySpeed(block)) {
                best = slot;
            }
        }
        inventory.setSelectedSlot(best);
    }

    private void mine(BlockPos pos) {
        if (mining) {
            mc.gameMode.continueDestroyBlock(pos, Direction.NORTH);
        } else {
            mining = true;
            mc.gameMode.startDestroyBlock(pos, Direction.NORTH);
        }
    }

    // Vanilla builds the final dig packet inside destroyBlock's prediction scope.
    // Switch off before that packet, then replace immediately after the dig call returns.
    public static void beforeBreak(BlockPos pos) {
        if (job != null && job.step == Step.MINE && job.mining && job.base.equals(pos)
                && job.state(job.lever).getBlock() == Blocks.LEVER
                && job.state(job.lever).getValue(LeverBlock.POWERED)) {
            job.cutting = job.use(job.lever);
        }
    }

    private void advance() {
        if (!settings.enabled || mc.gui.screen() != null || player.isShiftKeyDown() || !player.isAlive()
                || mc.gameMode.getPlayerMode() != GameType.SURVIVAL
                || !player.isWithinBlockInteractionRange(target, 0)
                || !player.isWithinBlockInteractionRange(lever, 0)) {
            finish("已停止破基岩");
            return;
        }
        if (++ticks > (step == Step.MINE || step == Step.CLEAN ? 200 : 50)) {
            finish("操作超时，请检查活塞和拉杆");
            return;
        }
        var inventory = player.getInventory();
        BlockState piston = state(base);
        BlockState switchState = state(lever);
        switch (step) {
            case PLACE -> {
                if (state(target).getBlock() != Blocks.BEDROCK || !piston.isAir()
                        || !state(base.above()).isAir() || !switchState.isAir()) {
                    finish("目标或放置空间已改变");
                    return;
                }
                int count = 0;
                boolean hasLever = false;
                for (int slot = 0; slot < 9; slot++) {
                    var stack = inventory.getItem(slot);
                    if (stack.getItem() == Items.PISTON) count += stack.getCount();
                    if (stack.getItem() == Items.LEVER) hasLever = true;
                }
                if (count < 2 || !hasLever) {
                    if (ticks >= 15) finish("快捷栏需要两个普通活塞和一个拉杆");
                } else if (place(90)) next(Step.LEVER);
                else finish("活塞放置失败");
            }
            case LEVER -> {
                if (piston.getBlock() != Blocks.PISTON || piston.getValue(PistonBaseBlock.FACING) != Direction.UP
                        || !switchState.isAir()) return;
                for (int slot = 0; slot < 9; slot++) {
                    if (inventory.getItem(slot).getItem() != Items.LEVER) continue;
                    inventory.setSelectedSlot(slot);
                    if (use(lever.below())) next(Step.POWER);
                    else finish("拉杆放置失败");
                    return;
                }
            }
            case POWER -> {
                if (switchState.getBlock() != Blocks.LEVER) return;
                if (switchState.getValue(LeverBlock.POWERED) || use(lever)) next(Step.EXTEND);
            }
            case EXTEND -> {
                if (pistonSlot() < 0) {
                    finish("请在快捷栏准备一个普通活塞");
                    return;
                }
                if (piston.getBlock() == Blocks.PISTON && piston.getValue(PistonBaseBlock.EXTENDED)
                        && state(base.above()).getBlock() == Blocks.PISTON_HEAD) {
                    selectTool(piston);
                    next(Step.MINE);
                }
            }
            case MINE -> {
                if (piston.getBlock() != Blocks.PISTON || !piston.getValue(PistonBaseBlock.EXTENDED)
                        || switchState.getBlock() != Blocks.LEVER || !switchState.getValue(LeverBlock.POWERED)) {
                    finish("活塞或供电状态已改变");
                    return;
                }
                mine(base);
                if (cutting) {
                    mining = false;
                    if (state(base).isAir() && place(-90)) next(Step.CHECK);
                    else finish("反向补放失败");
                }
            }
            case CHECK -> {
                if (ticks >= 6 && state(target).isAir()) {
                    settings.successes++;
                    settings.save();
                    if (settings.cleanup) next(Step.CLEAN);
                    else complete();
                }
            }
            case CLEAN -> {
                if (switchState.getBlock() == Blocks.LEVER) {
                    selectTool(switchState);
                    mine(lever);
                } else if (piston.getBlock() == Blocks.PISTON && !piston.getValue(PistonBaseBlock.EXTENDED)
                        && piston.getValue(PistonBaseBlock.FACING).getAxis() == Direction.Axis.Y) {
                    selectTool(piston);
                    mine(base);
                } else complete();
            }
        }
    }
}
