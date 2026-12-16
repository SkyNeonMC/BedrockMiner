package com.bedrockminer.logic;

import com.bedrockminer.Settings;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

import java.util.ArrayDeque;
import java.util.List;

/** One batch belongs to one player, level and interaction controller. */
public final class Miner {
    public record Progress(BlockPos target, String type, List<BlockPos> waiting, String label, int stage, int stages,
                           int completed, int skipped, long total) {}

    private static final int LIMIT = 8;
    private static Miner current;
    private static volatile Progress progress;

    private final MiningActions actions;
    private final ArrayDeque<MiningTarget> waiting = new ArrayDeque<>();
    private MiningJob job;
    private int completed;
    private int skipped;

    private Miner(Minecraft mc, MiningTarget target, BlockPos lever) {
        actions = new MiningActions(mc.player, mc.level, mc.gameMode);
        job = new MiningJob(actions, target, lever);
        publish();
    }

    public static Progress progress() {
        return progress;
    }

    public static boolean active() {
        return current != null;
    }

    public static boolean onAttack(Minecraft mc) {
        if (!active() && Settings.INSTANCE.automatic && mc.player.getMainHandItem().getItem() != Items.PISTON) {
            return false;
        }
        return startTarget(mc);
    }

    public static boolean startTarget(Minecraft mc) {
        Settings settings = Settings.INSTANCE;
        if (!settings.enabled || mc.gameMode.getPlayerMode() != GameType.SURVIVAL
                || mc.player.isShiftKeyDown() || !(mc.hitResult instanceof BlockHitResult hit)
                || hit.getType() != HitResult.Type.BLOCK) return active();

        BlockPos pos = hit.getBlockPos();
        MiningTarget target = MiningTarget.at(mc.level, settings.automatic ? pos : pos.below());
        if (target == null) return active();
        if (current != null) {
            if (settings.automatic && settings.batch) current.enqueue(target);
            return true;
        }

        if (settings.automatic) {
            current = new Miner(mc, target, null);
        } else {
            BlockPos lever = MiningJob.poweredLever(mc.level, pos);
            if (lever == null) return false;
            current = new Miner(mc, target, lever);
        }
        return true;
    }

    private void enqueue(MiningTarget target) {
        if (target.pos().equals(job.target.pos()) || waiting.stream().anyMatch(t -> t.pos().equals(target.pos()))) return;
        if (waiting.size() >= LIMIT - 1) {
            message("队列已满，最多同时选择 " + LIMIT + " 个目标");
            return;
        }
        waiting.addLast(target);
        publish();
    }

    public static void beforeBreak(BlockPos pos) {
        if (current != null) current.job.beforeBreak(pos);
    }

    public static void tick(Minecraft mc) {
        if (current != null) current.advance(mc);
    }

    private void advance(Minecraft mc) {
        if (mc.level != actions.level || mc.player != actions.player || mc.gameMode != actions.mode) {
            if (mc.player == actions.player) actions.hotbar.restore();
            clear();
            return;
        }
        if (!Settings.INSTANCE.enabled || mc.gui.screen() != null || !mc.player.isAlive()
                || mc.player.isShiftKeyDown() || mc.gameMode.getPlayerMode() != GameType.SURVIVAL) {
            finish(Settings.INSTANCE.enabled ? "任务已取消" : "模组已关闭");
            return;
        }

        switch (job.tick()) {
            case RUNNING -> {
                if (progress.stage() != job.stage() || !progress.label().equals(job.label())) publish();
            }
            case STOPPED -> finish(job.reason());
            case SKIPPED -> {
                skipped++;
                if (waiting.isEmpty() && completed == 0) finish(job.reason());
                else advanceQueue();
            }
            case DONE -> {
                completed++;
                advanceQueue();
            }
        }
    }

    private void advanceQueue() {
        if (waiting.isEmpty()) {
            String summary = "已破除 " + completed + " 块";
            if (skipped > 0) summary += "，跳过 " + skipped + " 块";
            finish(summary + "，累计 " + Settings.INSTANCE.successes + " 块");
            return;
        }
        actions.stopMining();
        job = new MiningJob(actions, waiting.removeFirst(), null);
        publish();
    }

    private void publish() {
        List<BlockPos> positions = waiting.stream().map(MiningTarget::pos).toList();
        progress = new Progress(job.target.pos(), job.target.name(), positions, job.label(), job.stage(), job.stages(),
                completed, skipped, Settings.INSTANCE.successes);
    }

    private void finish(String reason) {
        actions.stopMining();
        actions.hotbar.restore();
        message(reason);
        clear();
    }

    private void message(String text) {
        actions.player.sendOverlayMessage(Component.literal(text));
    }

    private static void clear() {
        current = null;
        progress = null;
    }
}
