package com.bedrockminer.mixin;

import com.bedrockminer.logic.BlockUpdates;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.prediction.BlockStatePredictionHandler;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientLevel.class)
abstract class ClientLevelMixin implements BlockUpdates {
    @Shadow @Final private BlockStatePredictionHandler blockStatePredictionHandler;
    @Unique private int bedrockminer$confirmed;

    @Inject(method = "handleBlockChangedAck", at = @At("TAIL"))
    private void afterBlockAck(int sequence, CallbackInfo ci) {
        bedrockminer$confirmed = sequence;
    }

    @Override
    public int bedrockminer$currentSequence() {
        return blockStatePredictionHandler.currentSequence();
    }

    @Override
    public int bedrockminer$confirmedSequence() {
        return bedrockminer$confirmed;
    }
}
