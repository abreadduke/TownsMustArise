package townsmustarise.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import townsmustarise.Editor;

/** Same local draft view for the vanilla chunk renderer. */
@Pseudo
@Mixin(targets="net.minecraft.client.renderer.chunk.RenderChunkRegion", remap=false)
abstract class VanillaPreview {
    @Inject(method="getBlockState", at=@At("HEAD"), cancellable=true)
    private void tma$hide(BlockPos pos, CallbackInfoReturnable<BlockState> cir){
        var state=Editor.previewState(pos);
        if(state!=null) cir.setReturnValue(state);
    }
}
