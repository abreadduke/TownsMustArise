package townsmustarise.mixin;

import com.alex.test.village.brain.Activity;
import com.alex.test.village.villagers.builder.behavior.BuilderActivity;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import org.spongepowered.asm.mixin.Mixin;
import townsmustarise.Supplies;

@Mixin(value=BuilderActivity.class,remap=false)
abstract class BuilderStorage {
    @WrapMethod(method="doTick")
    private Activity.Status tma$work(Activity.Context ctx,Operation<Activity.Status> tick){
        Supplies.current.set(ctx.mgr());
        try { return tick.call(ctx); }
        finally { Supplies.current.remove(); }
    }
}
