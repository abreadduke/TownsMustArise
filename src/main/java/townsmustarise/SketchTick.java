package townsmustarise.mixin;

import com.moulberry.axiom.editor.EditorUI;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import townsmustarise.Editor;

@Pseudo
@Mixin(targets="com.moulberry.axiom.ClientEvents",remap=false)
abstract class SketchTick {
    // Axiom 6.2.1 closes the editor each tick when regular Axiom access is unavailable.
    @Redirect(method="lambda$register$22",at=@At(value="INVOKE",target="Lcom/moulberry/axiom/editor/EditorUI;disable()V"))
    private static void tma$autoClose(){
        if(!Editor.sketchSession()) EditorUI.disable();
    }
}
