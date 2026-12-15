package com.bedrockminer.mixin;

import com.bedrockminer.logic.Miner;
import com.bedrockminer.ui.MinerScreen;

import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Minecraft.class)
abstract class MinecraftMixin {
    @Inject(method = "startAttack", at = @At("HEAD"), cancellable = true)
    private void onAttack(CallbackInfoReturnable<Boolean> callback) {
        if (Miner.start(Minecraft.getInstance())) callback.setReturnValue(false);
    }

    @Inject(method = "continueAttack", at = @At("HEAD"), cancellable = true)
    private void keepMining(boolean held, CallbackInfo callback) {
        if (Miner.active()) callback.cancel();
    }

    @Inject(method = "tick", at = @At("TAIL"))
    private void tickMiner(CallbackInfo callback) {
        Minecraft mc = Minecraft.getInstance();
        while (MinerScreen.OPEN.consumeClick()) {
            if (mc.player != null && mc.gui.screen() == null && mc.gui.overlay() == null) {
                mc.gui.setScreen(new MinerScreen());
            }
        }
        Miner.tick(mc);
    }
}
