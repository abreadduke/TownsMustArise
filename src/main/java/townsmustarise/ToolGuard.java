package townsmustarise.mixin;

import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import com.moulberry.axiom.clipboard.Placement;
import townsmustarise.Editor;

@Pseudo
@Mixin(targets="com.moulberry.axiom.tools.ToolManager",remap=false)
abstract class ToolGuard {
    @Inject(method="setCurrentToolIndex",at=@At("HEAD"),cancellable=true)
    private static void tma$tool(int index,CallbackInfo ci){
        if(Editor.isDrawing() && !Editor.allowed(index)) ci.cancel();
    }
    @Inject(method="setToolSelected",at=@At("HEAD"),cancellable=true)
    private static void tma$stayInTool(boolean selected,CallbackInfo ci){
        if(Editor.isDrawing() && !selected && !Placement.INSTANCE.isPlacing()) ci.cancel();
    }
}
