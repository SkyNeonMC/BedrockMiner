package com.bedrockminer.mixin;

import com.bedrockminer.logic.Miner;

import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.core.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(MultiPlayerGameMode.class)
abstract class MiningMixin {
    @Inject(method = "destroyBlock", at = @At("HEAD"))
    private void beforeBreak(BlockPos pos, CallbackInfoReturnable<Boolean> callback) {
        Miner.beforeBreak(pos);
    }
}
