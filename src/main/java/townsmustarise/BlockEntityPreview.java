package townsmustarise.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderDispatcher;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import townsmustarise.Editor;

@Mixin(value=BlockEntityRenderDispatcher.class,remap=false)
abstract class BlockEntityPreview {
    @Inject(method="render",at=@At("HEAD"),cancellable=true)
    private void tma$hideLocalBlockEntity(BlockEntity entity,float partialTick,PoseStack pose,MultiBufferSource buffers,CallbackInfo ci){
        if(Editor.hidesBlockEntity(entity)) ci.cancel();
    }
}
