package com.bedrockminer.mixin;

import com.bedrockminer.Settings;
import com.bedrockminer.logic.Miner;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.BlockOutlineRenderState;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LevelRenderer.class)
abstract class LevelRendererMixin {
    @Shadow
    private void submitHitOutline(PoseStack pose, SubmitNodeCollector nodes, RenderType type,
                                  BlockOutlineRenderState outline, int color, float width, boolean translucent) {
        throw new AssertionError();
    }

    @Inject(method = "submitBlockOutline", at = @At("RETURN"))
    private void highlightTargets(PoseStack pose, SubmitNodeCollector nodes, LevelRenderState state, CallbackInfo ci) {
        Miner.Progress progress = Miner.progress();
        if (progress == null || !Settings.INSTANCE.highlight) return;
        Vec3 camera = state.cameraRenderState.pos;
        drawMinerTarget(pose, nodes, camera, progress.target(), 0xFF50F5DF);
        for (BlockPos pos : progress.waiting()) {
            drawMinerTarget(pose, nodes, camera, pos, 0xFFFFCF54);
        }
    }

    @Unique
    private void drawMinerTarget(PoseStack pose, SubmitNodeCollector nodes, Vec3 camera, BlockPos pos, int color) {
        pose.pushPose();
        pose.translate(pos.getX() - camera.x, pos.getY() - camera.y, pos.getZ() - camera.z);
        var outline = new BlockOutlineRenderState(pos, false, false, Shapes.block());
        submitHitOutline(pose, nodes, RenderTypes.linesDepthBias(), outline, color, 3.0F, false);
        pose.popPose();
    }
}
