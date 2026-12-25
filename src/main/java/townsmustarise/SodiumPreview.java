package townsmustarise.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import townsmustarise.Editor;

/** Makes Sodium's copied render view see the current state for draft cells. */
@Pseudo
@Mixin(targets="net.caffeinemc.mods.sodium.client.world.LevelSlice", remap=false)
abstract class SodiumPreview {
    @Inject(method="getBlockState(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/block/state/BlockState;", at=@At("HEAD"), cancellable=true)
    private void tma$hide(BlockPos pos, CallbackInfoReturnable<BlockState> cir){
        var state=Editor.previewState(pos);
        if(state!=null) cir.setReturnValue(state);
    }
    @Inject(method="getBlockState(III)Lnet/minecraft/world/level/block/state/BlockState;", at=@At("HEAD"), cancellable=true)
    private void tma$hide(int x, int y, int z, CallbackInfoReturnable<BlockState> cir){
        var state=Editor.previewState(x,y,z);
        if(state!=null) cir.setReturnValue(state);
    }
}
