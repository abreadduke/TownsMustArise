package townsmustarise.mixin;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
@Mixin(targets="com.alex.test.village.villagers.builder.project.BuildOrders$Prepared",remap=false)
public interface Dimensions {
    @Accessor("sizeX") int tma$width();
    @Accessor("sizeZ") int tma$depth();
}
