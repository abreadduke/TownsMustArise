package townsmustarise.mixin;

import com.moulberry.axiom.clipboard.Selection;
import com.moulberry.axiom.world_modification.BlockBuffer;
import com.moulberry.axiom.world_modification.HistoryEntry;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import townsmustarise.Editor;

// Includes the integrated-server fast path, which does not send a packet.
@Pseudo
@Mixin(targets="com.moulberry.axiom.world_modification.Dispatcher",remap=false)
abstract class DispatchGuard {
    @Inject(method="push",at=@At("HEAD"),cancellable=true)
    private static void tma$captureHistory(HistoryEntry<?> entry,CallbackInfo ci){
        if(!Editor.isDrawing()) return;
        ci.cancel();
        if(entry.forwards() instanceof BlockBuffer buffer) Editor.capture(buffer);
    }
    @Inject(method="pushActiveSelection",at=@At("HEAD"),cancellable=true)
    private static void tma$localSelection(CallbackInfo ci){
        if(!Editor.isDrawing()) return;
        Selection.setShouldRenderSelection(true);
        ci.cancel();
    }
    @Inject(method={"apply","applyBlockBuffer","applyBiomeBuffer","addTask","setHistoryPosition","requestChunkData","requestEntityData"},at=@At("HEAD"),cancellable=true)
    private static void tma$preventCommit(CallbackInfo ci){if(Editor.isDrawing()) ci.cancel();}
    @Inject(method="undo(ZZZ)V",at=@At("HEAD"),cancellable=true)
    private static void tma$undo(CallbackInfo ci){
        if(Editor.isDrawing()){ci.cancel();Editor.history(false);}
    }
    @Inject(method="redo(ZZ)V",at=@At("HEAD"),cancellable=true)
    private static void tma$redo(CallbackInfo ci){
        if(Editor.isDrawing()){ci.cancel();Editor.history(true);}
    }
}
