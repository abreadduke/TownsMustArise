package townsmustarise.mixin;
import com.alex.test.village.VillageManager;
import net.minecraft.core.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import townsmustarise.Land;

@Mixin(value=VillageManager.class,remap=false)
abstract class Boundary {
    @Inject(method="contains",at=@At("RETURN"),cancellable=true)
    private void tma$contains(BlockPos p, CallbackInfoReturnable<Boolean> result){
        if(!result.getReturnValue() && Land.extra((VillageManager)(Object)this,p)) result.setReturnValue(true);
    }
}
