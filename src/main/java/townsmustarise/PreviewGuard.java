package townsmustarise.mixin;

import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import townsmustarise.Editor;

// Native terrain brushes acquire this same renderer during their stroke.
@Pseudo
@Mixin(targets="com.moulberry.axiom.render.ChunkRenderOverrider",remap=false)
abstract class PreviewGuard {
    @Shadow private static String lockedBy;
    @Inject(method="acquire",at=@At("HEAD"),cancellable=true)
    private static void tma$share(String name,CallbackInfo ci){
        if(!Editor.isDrawing()) return;
        if(name.equals("towns_must_arise")){
            if(lockedBy!=null) ci.cancel();
            else Editor.ownsPreview=true;
        }else Editor.releasePreview();
    }
}
