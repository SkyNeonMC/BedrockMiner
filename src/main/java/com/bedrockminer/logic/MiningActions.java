package com.bedrockminer.logic;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.network.protocol.game.ServerboundUseItemOnPacket;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

final class MiningActions {
    final LocalPlayer player;
    final ClientLevel level;
    final MultiPlayerGameMode mode;
    final Hotbar hotbar;
    private final BlockUpdates updates;
    private int pending;
    private BlockPos digging;

    MiningActions(LocalPlayer player, ClientLevel level, MultiPlayerGameMode mode) {
        this.player = player;
        this.level = level;
        this.mode = mode;
        hotbar = new Hotbar(player.getInventory());
        updates = (BlockUpdates) level;
    }

    boolean inReach(BlockPos pos) {
        return player.isWithinBlockInteractionRange(pos, 0);
    }

    boolean awaitingServer() {
        return pending > updates.bedrockminer$confirmedSequence();
    }

    boolean placePiston(BlockPos target, Direction face, float pitch) {
        if (!hotbar.select(Items.PISTON)) return false;
        float saved = player.getXRot();
        try {
            rotate(pitch);
            return use(target, face);
        } finally {
            rotate(saved);
        }
    }

    private void rotate(float pitch) {
        player.setXRot(pitch);
        player.connection.send(new ServerboundMovePlayerPacket.Rot(
                player.getYRot(), pitch, player.onGround(), player.horizontalCollision));
    }

    private BlockHitResult hit(BlockPos pos, Direction face) {
        Vec3 point = Vec3.atCenterOf(pos).relative(face, 0.5);
        return new BlockHitResult(point, face, pos, false);
    }

    boolean use(BlockPos pos, Direction face) {
        var result = mode.useItemOn(player, InteractionHand.MAIN_HAND, hit(pos, face));
        pending = updates.bedrockminer$currentSequence();
        return result.consumesAction();
    }

    // The game is already predicting the final dig. Use its sequence to avoid
    // nesting a prediction and closing the outer prediction prematurely.
    void cutPower(BlockPos lever) {
        player.connection.send(new ServerboundUseItemOnPacket(
                InteractionHand.MAIN_HAND, hit(lever, Direction.UP), updates.bedrockminer$currentSequence()));
    }

    boolean digging(BlockPos pos) {
        return pos.equals(digging);
    }

    void mine(BlockPos pos, boolean switchTool) {
        if (!digging(pos) || !mode.isDestroying()) {
            stopMining();
            hotbar.selectTool(level.getBlockState(pos), switchTool);
            digging = pos;
            mode.startDestroyBlock(pos, Direction.UP);
        } else {
            mode.continueDestroyBlock(pos, Direction.UP);
        }
        if (level.getBlockState(pos).isAir()) {
            pending = updates.bedrockminer$currentSequence();
            digging = null;
        }
    }

    void stopMining() {
        if (digging != null && mode.isDestroying()) mode.stopDestroyBlock();
        digging = null;
    }
}
