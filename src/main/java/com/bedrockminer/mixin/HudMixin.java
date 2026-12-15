package com.bedrockminer.mixin;

import com.bedrockminer.Settings;
import com.bedrockminer.logic.Miner;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Hud;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Hud.class)
abstract class HudMixin {
    @Inject(method = "extractRenderState", at = @At("TAIL"))
    private void showMiningProgress(GuiGraphicsExtractor graphics, DeltaTracker delta, CallbackInfo callback) {
        Miner.Progress progress = Miner.progress();
        if (progress == null || !Settings.INSTANCE.showProgress) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.gui.hud.isHidden() || mc.gui.screen() != null) return;

        String stage = progress.label() + "  " + progress.stage() + "/" + progress.stages();
        String stats = "等待 " + progress.waiting().size() + "   累计成功 " + Settings.INSTANCE.successes + " 次";
        int width = Math.max(mc.font.width(stage), mc.font.width(stats));
        graphics.fill(6, 6, width + 18, 45, 0xC018181C);
        graphics.text(mc.font, stage, 12, 11, 0xFFFFFFFF);
        graphics.fill(12, 24, 12 + width, 27, 0xFF55555A);
        graphics.fill(12, 24, 12 + width * progress.stage() / progress.stages(), 27, 0xFF61E7CB);
        graphics.text(mc.font, stats, 12, 32, 0xFFDEDEDE);
    }
}
