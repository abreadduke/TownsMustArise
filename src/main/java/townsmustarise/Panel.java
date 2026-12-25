package townsmustarise.mixin;

import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import net.minecraft.world.level.GameType;
import com.moulberry.axiom.integration.ServerIntegration;
import townsmustarise.Editor;
import com.moulberry.axiom.AxiomClient;
import com.moulberry.axiom.restrictions.AxiomPermission;

@Pseudo
@Mixin(targets="com.moulberry.axiom.editor.EditorUI",remap=false)
abstract class Panel {
    @Redirect(method="enable",at=@At(value="INVOKE",target="Lcom/moulberry/axiom/AxiomClient;hasPermission(Lcom/moulberry/axiom/restrictions/AxiomPermission;)Z"))
    private static boolean tma$openSketch(AxiomPermission permission){
        return Editor.sketchSession() && (permission==AxiomPermission.EDITOR_USE || permission==AxiomPermission.PLAYER_GAMEMODE_SPECTATOR)
            || AxiomClient.hasPermission(permission);
    }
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
