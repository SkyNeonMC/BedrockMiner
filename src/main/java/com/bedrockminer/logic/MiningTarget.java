package com.bedrockminer.logic;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

// Capture the selected block type as well as its position. A queued frame may
// have been replaced by the time its turn comes.
record MiningTarget(BlockPos pos, Block block) {
    static MiningTarget at(ClientLevel level, BlockPos pos) {
        Block block = level.getBlockState(pos).getBlock();
        if (block != Blocks.END_PORTAL_FRAME && block != Blocks.BEDROCK) return null;
        return new MiningTarget(pos.immutable(), block);
    }

    String name() {
        return block == Blocks.END_PORTAL_FRAME ? "末地门框" : "基岩";
    }
}
