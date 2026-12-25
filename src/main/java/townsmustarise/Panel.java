package townsmustarise.mixin;

import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import net.minecraft.world.level.GameType;
import com.moulberry.axiom.integration.ServerIntegration;
import townsmustarise.Editor;

@Pseudo
@Mixin(targets="com.moulberry.axiom.editor.EditorUI",remap=false)
abstract class Panel {
    @Inject(method="drawOverlayInternal",at=@At(value="INVOKE",target="Limgui/moulberry92/ImGui;render()V",ordinal=1))
    private static void tma$panel(CallbackInfo ci){if(Editor.isDrawing()) Editor.panel();}
    @Redirect(method={"enable","disable"},at=@At(value="INVOKE",target="Lcom/moulberry/axiom/integration/ServerIntegration;changeGameMode(Lnet/minecraft/world/level/GameType;)V"))
    private static void tma$serverMode(GameType mode){
        if(!Editor.isDrawing()) ServerIntegration.changeGameMode(mode);
    }
    @Redirect(method={"enable","disable"},at=@At(value="INVOKE",target="Lcom/moulberry/axiom/integration/ServerIntegration;changeFlySpeed(F)V"))
    private static void tma$serverSpeed(float speed){
        if(!Editor.isDrawing()) ServerIntegration.changeFlySpeed(speed);
    }
    @Inject(method="disable",at=@At("HEAD"))
    private static void tma$discardSlots(CallbackInfo ci){if(Editor.isDrawing()) Editor.discardSlots();}
}
