package townsmustarise.mixin;

import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import townsmustarise.Editor;

@Mixin(value=Minecraft.class,remap=false)
abstract class MiningGuard {
    @Inject(method="continueAttack",at=@At("HEAD"),cancellable=true)
    private void tma$guardHeldAttack(boolean held,CallbackInfo callback){
        if(Editor.isDrawing()) callback.cancel();
    }
}
