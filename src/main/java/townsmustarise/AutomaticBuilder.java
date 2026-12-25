package townsmustarise.mixin;
import com.alex.test.village.villagers.builder.project.BuildOrders;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import townsmustarise.TownsMustArise;

@Mixin(value=BuildOrders.class,remap=false)
abstract class AutomaticBuilder {
    @Redirect(method="order",at=@At(value="INVOKE",target="Lcom/alex/test/village/villagers/builder/project/BuildOrders;targetFor(Lnet/minecraft/server/level/ServerPlayer;I)Lcom/alex/test/village/villagers/builder/project/BuildOrders$Target;"))
    private static BuildOrders.Target tma$start(ServerPlayer player,int id){
        return TownsMustArise.resolveOrder(player,id,false);
    }
    @Redirect(method="finish",at=@At(value="INVOKE",target="Lcom/alex/test/village/villagers/builder/project/BuildOrders;targetFor(Lnet/minecraft/server/level/ServerPlayer;I)Lcom/alex/test/village/villagers/builder/project/BuildOrders$Target;"))
    private static BuildOrders.Target tma$finish(ServerPlayer player,int id){
        return TownsMustArise.resolveOrder(player,id,true);
    }
}
