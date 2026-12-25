package townsmustarise.mixin;
import com.alex.test.village.VillageManager;
import com.alex.test.village.villagers.builder.project.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;

@Mixin(value=BuildOrders.class,remap=false)
abstract class OrderBounds {
    @Redirect(method="check",at=@At(value="INVOKE",target="Lcom/alex/test/village/VillageManager;borderBounds()Lnet/minecraft/world/phys/AABB;"))
    private static AABB tma$bounds(VillageManager v, ServerLevel level, VillageManager town, BuildProjects projects, BlockPos origin, @Coerce Object prepared){
        AABB base=v.borderBounds();
        if(base==null) return null;
        Dimensions shape=(Dimensions)prepared;
        int w=shape.tma$width(),d=shape.tma$depth();
        if(w>64 || d>64) return base;
        for(int x=0;x<w;x++) for(int z=0;z<d;z++) if(!v.contains(origin.offset(x,0,z))) return base;
        return base.inflate(32,0,32);
    }
}
