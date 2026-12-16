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

        var pos = progress.target();
        String coordinates = progress.type() + "   " + pos.getX() + "  " + pos.getY() + "  " + pos.getZ();
        String step = progress.stage() + "/" + progress.stages();
        String stats = "完成 " + progress.completed() + "   等待 " + progress.waiting().size();
        if (progress.skipped() > 0) stats += "   跳过 " + progress.skipped();
        stats += "   累计 " + progress.total();
        int width = Math.max(128, Math.max(mc.font.width(stats), mc.font.width(coordinates)));
        graphics.fill(6, 6, width + 20, 59, 0xE5131923);
        graphics.text(mc.font, progress.label(), 13, 12, 0xFFF2F6FA, false);
        graphics.text(mc.font, step, 13 + width - mc.font.width(step), 12, 0xFF69E3C3, false);
        graphics.fill(13, 25, 13 + width, 28, 0xFF455361);
        graphics.fill(13, 25, 13 + width * progress.stage() / progress.stages(), 28, 0xFF69E3C3);
        graphics.text(mc.font, coordinates, 13, 33, 0xFFB0BCC9, false);
        graphics.text(mc.font, stats, 13, 45, 0xFFF2F6FA, false);
    }
}
