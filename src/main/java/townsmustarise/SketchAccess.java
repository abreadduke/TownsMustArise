package townsmustarise.mixin;

import java.util.EnumSet;
import com.moulberry.axiom.restrictions.AxiomPermission;
import net.minecraft.world.level.GameType;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import townsmustarise.Editor;

@Pseudo
@Mixin(targets="com.moulberry.axiom.AxiomClient",remap=false)
abstract class SketchAccess {
    @Inject(method="isAxiomActive(Lnet/minecraft/world/level/GameType;)Z",at=@At("HEAD"),cancellable=true)
    private static void tma$preview(GameType mode,CallbackInfoReturnable<Boolean> ci){
        if(mode==GameType.SPECTATOR && Editor.sketchSession()) ci.setReturnValue(true);
    }

    @Inject(method="hasPermissions",at=@At("HEAD"),cancellable=true)
    private static void tma$tools(EnumSet<AxiomPermission> permissions,CallbackInfoReturnable<Boolean> ci){
        if(Editor.sketchPermissions(permissions)) ci.setReturnValue(true);
    }
}
