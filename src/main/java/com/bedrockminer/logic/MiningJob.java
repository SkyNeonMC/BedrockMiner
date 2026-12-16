package com.bedrockminer.logic;

import com.bedrockminer.Settings;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;

final class MiningJob {
    enum Step {
        PREPARE("检查材料"), SUPPORT("搭建拉杆支撑"), PISTON("放置活塞"), LEVER("放置拉杆"),
        POWER("接通电源"), EXTEND("等待伸出"), MINE("挖掘活塞"), VERIFY("确认破除"),
        CLEAR_LEVER("回收拉杆"), CLEAR_PISTON("回收活塞"), CLEAR_SUPPORT("回收临时支撑");

        final String label;

        Step(String label) {
            this.label = label;
        }
    }

    enum Status { RUNNING, DONE, SKIPPED, STOPPED }

    final MiningTarget target;
    private final BlockPos base;
    private final MiningActions actions;
    private final Settings settings = Settings.INSTANCE;
    private final boolean manual;
    private BlockPos lever;
    private LeverMount mount;
    private Step step = Step.PREPARE;
    private Status status = Status.RUNNING;
    private String reason;
    private int ticks;
    private int stableTicks;
    private boolean cutPower;
    private boolean removalSent;

    MiningJob(MiningActions actions, MiningTarget target, BlockPos existingLever) {
        this.actions = actions;
        this.target = target;
        base = target.pos().above();
        lever = existingLever;
        manual = existingLever != null;
    }

    static BlockPos poweredLever(ClientLevel level, BlockPos base) {
        if (!isUpPiston(level.getBlockState(base), true)) return null;
        for (Direction side : Direction.Plane.HORIZONTAL) {
            BlockPos candidate = base.relative(side);
            if (powered(level.getBlockState(candidate))) return candidate;
        }
        return null;
    }

    private static boolean powered(BlockState block) {
        return block.getBlock() == Blocks.LEVER && block.getValue(LeverBlock.POWERED);
    }

    private static boolean isUpPiston(BlockState block, boolean extended) {
        return block.getBlock() == Blocks.PISTON && block.getValue(PistonBaseBlock.FACING) == Direction.UP
                && block.getValue(PistonBaseBlock.EXTENDED) == extended;
    }

    private BlockState state(BlockPos pos) {
        return actions.level.getBlockState(pos);
    }

    private void next(Step next) {
        step = next;
        ticks = 0;
        removalSent = false;
    }

    private void stop(String message) {
        status = Status.STOPPED;
        reason = message;
    }

    private void skip(String message) {
        status = Status.SKIPPED;
        reason = message;
    }

    String reason() {
        return reason;
    }

    String label() {
        return actions.awaitingServer() ? "等待服务器确认" : step.label;
    }

    private boolean needsSupport() {
        return mount != null && mount.temporary();
    }

    private int stageNumber(Step phase) {
        if (phase == Step.PREPARE) return 1;
        Step first = manual ? Step.EXTEND : needsSupport() ? Step.SUPPORT : Step.PISTON;
        return phase.ordinal() - first.ordinal() + 2;
    }

    int stage() {
        return stageNumber(step);
    }

    int stages() {
        if (!settings.cleanup) return stageNumber(Step.VERIFY);
        return stageNumber(needsSupport() ? Step.CLEAR_SUPPORT : Step.CLEAR_PISTON);
    }

    Status tick() {
        ticks++;
        if (step == Step.PREPARE) {
            prepare();
            return status;
        }
        if (!actions.inReach(target.pos()) || !actions.inReach(base) || !actions.inReach(lever)) {
            stop("已超出交互距离");
        } else if (ticks > 100 && actions.awaitingServer()) {
            stop("服务器确认超时");
        } else if (actions.awaitingServer()) {
            return status;
        } else if (ticks > 240) {
            stop(step.label + "超时");
        } else if (step.ordinal() < Step.VERIFY.ordinal() && state(target.pos()).getBlock() != target.block()) {
            stop("目标已改变");
        } else {
            advance();
        }
        return status;
    }

    private void prepare() {
        if (!actions.inReach(target.pos()) || !actions.inReach(base)) {
            skip("目标超出交互距离");
            return;
        }
        if (state(target.pos()).getBlock() != target.block()) {
            skip("目标已改变");
            return;
        }
        int needed = manual ? 1 : 2;
        int pistons = actions.hotbar.count(Items.PISTON);
        int levers = actions.hotbar.count(Items.LEVER);
        if (pistons < needed || (!manual && levers == 0)) {
            // Give dropped supplies time to return to the hotbar between queued jobs.
            if (ticks >= 20) {
                stop(pistons < needed ? "快捷栏还缺 " + (needed - pistons) + " 个普通活塞" : "快捷栏缺少拉杆");
            }
            return;
        }
        if (manual) {
            next(Step.EXTEND);
        } else if (!state(base).isAir() || !state(base.above()).isAir()) {
            skip(target.name() + "上方需要两格空气");
        } else if (!actions.level.isUnobstructed(Blocks.PISTON.defaultBlockState(), base, CollisionContext.empty())) {
            skip("活塞位置被实体挡住");
        } else if (actions.level.hasNeighborSignal(base)) {
            skip("活塞位置已有红石信号");
        } else {
            mount = LeverMount.find(actions, base);
            if (mount == null) {
                skip("相邻位置没有可用的拉杆支撑面");
                return;
            }
            if (needsSupport() && pistons < 3) {
                if (ticks >= 20) stop("缺少拉杆支撑面，需 3 个普通活塞或在旁边垫一块实心方块");
                return;
            }
            lever = mount.pos();
            next(needsSupport() ? Step.SUPPORT : Step.PISTON);
        }
    }

    private void advance() {
        BlockState piston = state(base);
        BlockState power = state(lever);
        switch (step) {
            case PREPARE -> throw new IllegalStateException("Missing placement plan");
            case SUPPORT -> {
                if (!state(mount.support()).isAir() || !power.isAir()) skip("支撑位置已改变");
                else if (!actions.placePiston(target.pos(), mount.buildSide(), 90)) stop("无法放置临时支撑");
                else next(Step.PISTON);
            }
            case PISTON -> {
                if (needsSupport() && !isUpPiston(state(mount.support()), false)) stop("服务器未确认临时支撑");
                else if (!piston.isAir() || !power.isAir() || !state(base.above()).isAir()) stop("放置位置已改变");
                else if (!actions.placePiston(target.pos(), Direction.UP, 90)) stop("无法放置活塞");
                else next(Step.LEVER);
            }
            case LEVER -> {
                if (!isUpPiston(piston, false)) stop("服务器未确认朝上的活塞");
                else if (!power.isAir() || !actions.inReach(mount.support())) stop("拉杆位置已改变");
                else if (!actions.hotbar.select(Items.LEVER) || !actions.use(mount.support(), mount.face())) stop("无法放置拉杆");
                else next(Step.POWER);
            }
            case POWER -> {
                if (power.getBlock() != Blocks.LEVER) stop("服务器未确认拉杆");
                else if (!isUpPiston(piston, false)) stop("活塞已改变");
                else if (!powered(power) && !actions.use(lever, Direction.UP)) stop("无法打开拉杆");
                else next(Step.EXTEND);
            }
            case EXTEND -> {
                if (!powered(power)) stop("拉杆未供电");
                else if (isUpPiston(piston, true) && state(base.above()).getBlock() == Blocks.PISTON_HEAD) {
                    next(Step.MINE);
                } else if (ticks > 60) stop("活塞未完全伸出");
            }
            case MINE -> mine(piston, power);
            case VERIFY -> verify();
            case CLEAR_LEVER -> {
                if (power.isAir()) next(Step.CLEAR_PISTON);
                else if (power.getBlock() != Blocks.LEVER || powered(power)) stop("拉杆状态已改变，已停止清理");
                else remove(lever);
            }
            case CLEAR_PISTON -> {
                if (piston.isAir()) {
                    if (needsSupport()) next(Step.CLEAR_SUPPORT);
                    else status = Status.DONE;
                } else if (piston.getBlock() == Blocks.PISTON && !piston.getValue(PistonBaseBlock.EXTENDED)
                        && piston.getValue(PistonBaseBlock.FACING).getAxis() == Direction.Axis.Y) {
                    remove(base);
                } else stop("活塞状态已改变，已停止清理");
            }
            case CLEAR_SUPPORT -> {
                BlockState support = state(mount.support());
                if (support.isAir()) status = Status.DONE;
                else if (!actions.inReach(mount.support()) || !isUpPiston(support, false)) stop("临时支撑已改变或超出距离");
                else remove(mount.support());
            }
        }
    }

    private void remove(BlockPos pos) {
        if (removalSent) {
            stop("服务器未确认清理，已停止挖掘");
            return;
        }
        actions.mine(pos, settings.switchTool);
        removalSent = state(pos).isAir();
    }

    private void mine(BlockState piston, BlockState power) {
        if (!isUpPiston(piston, true) || !powered(power)) {
            stop("活塞或供电状态已改变");
            return;
        }
        if (actions.hotbar.count(Items.PISTON) == 0) {
            stop("反向补放需要一个普通活塞");
            return;
        }
        actions.mine(base, settings.switchTool);
        if (cutPower) {
            if (state(base).isAir() && actions.placePiston(target.pos(), Direction.UP, -90)) next(Step.VERIFY);
            else stop("反向补放失败");
        }
    }

    // Called synchronously inside the final vanilla dig, including instant breaks.
    void beforeBreak(BlockPos pos) {
        if (step == Step.MINE && !cutPower && base.equals(pos) && actions.digging(pos) && powered(state(lever))) {
            actions.cutPower(lever);
            cutPower = true;
        }
    }

    private void verify() {
        stableTicks = state(target.pos()).isAir() ? stableTicks + 1 : 0;
        if (stableTicks >= 3 && ticks >= 6) {
            settings.successes++;
            settings.save();
            if (settings.cleanup) next(Step.CLEAR_LEVER);
            else status = Status.DONE;
        } else if (ticks > 60) {
            stop("服务器未确认" + target.name() + "破除");
        }
    }
}
