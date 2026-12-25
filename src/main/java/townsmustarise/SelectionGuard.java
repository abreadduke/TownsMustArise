package townsmustarise.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import townsmustarise.Editor;

@Pseudo
@Mixin(targets="com.moulberry.axiom.clipboard.Selection",remap=false)
abstract class SelectionGuard {
    @Inject(method="callDelete",at=@At("HEAD"),cancellable=true)
    private static void tma$deleteSelection(CallbackInfo ci){
        if(!Editor.isDrawing()) return;
        ci.cancel();
        Editor.deleteSelection();
    }
}
