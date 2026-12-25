package townsmustarise.mixin;

import com.moulberry.axiom.packets.AxiomServerboundPacket;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import townsmustarise.Editor;

@Pseudo
@Mixin(targets="com.moulberry.axiom.AxiomClient",remap=false)
abstract class PacketGuard {
    @Inject(method="send",at=@At("HEAD"),cancellable=true)
    private static void tma$sessionOnly(AxiomServerboundPacket packet,CallbackInfo ci){
        if(Editor.isDrawing()) ci.cancel();
    }
}
