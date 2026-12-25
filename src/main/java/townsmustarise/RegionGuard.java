package townsmustarise.mixin;

import com.moulberry.axiom.render.regions.ChunkedBlockRegion;
import com.moulberry.axiom.collections.PositionSet;
import com.moulberry.axiom.world_modification.BlockBuffer;
import net.minecraft.world.level.block.state.BlockState;
import com.moulberry.axiom.world_modification.DataStatus;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import townsmustarise.Editor;

// Capture before Axiom asks the server for NBT or queues any async work.
@Pseudo
@Mixin(targets="com.moulberry.axiom.utils.RegionHelper",remap=false)
abstract class RegionGuard {
    @Inject(method="pushBlockRegionChange(Lcom/moulberry/axiom/render/regions/ChunkedBlockRegion;Lit/unimi/dsi/fastutil/longs/Long2ObjectMap;Ljava/lang/String;ILcom/moulberry/axiom/world_modification/undo/AdditionalUndoOperation;Ljava/util/function/Consumer;)V",at=@At("HEAD"),cancellable=true)
    private static void tma$paint(ChunkedBlockRegion region, Long2ObjectMap<?> nbt, String name, int flags,
                                  @Coerce Object undo, Consumer<DataStatus> done, CallbackInfo ci){
        if(!Editor.isDrawing()) return;
        ci.cancel();
        boolean ok=Editor.capture(region,BlockPos.ZERO);
        if(done!=null) done.accept(ok?DataStatus.SUCCESS:DataStatus.RESET);
    }
    @Inject(method="pushBlockRegionChangeOffset(Lcom/moulberry/axiom/render/regions/ChunkedBlockRegion;Lit/unimi/dsi/fastutil/longs/Long2ObjectMap;Lnet/minecraft/core/BlockPos;Ljava/lang/String;ILcom/moulberry/axiom/world_modification/undo/AdditionalUndoOperation;)V",at=@At("HEAD"),cancellable=true)
    private static void tma$offset(ChunkedBlockRegion region,Long2ObjectMap<?> nbt,BlockPos offset,
                                   String name,int flags,@Coerce Object undo,CallbackInfo ci){
        if(!Editor.isDrawing()) return;
        ci.cancel();
        Editor.capture(region,offset);
    }
    @Inject(method="pushPositionSetRegionChange",at=@At("HEAD"),cancellable=true)
    private static void tma$positions(PositionSet positions,BlockState state,BlockPos origin,String name,int flags,CallbackInfo ci){
        if(!Editor.isDrawing()) return;
        ci.cancel();
        Editor.capture(positions,state);
    }
    @Inject(method="pushBlockBufferChange(Lcom/moulberry/axiom/world_modification/BlockBuffer;Lnet/minecraft/core/BlockPos;Ljava/lang/String;ILcom/moulberry/axiom/world_modification/undo/AdditionalUndoOperation;)V",at=@At("HEAD"),cancellable=true)
    private static void tma$buffer(BlockBuffer buffer,BlockPos origin,String name,int flags,@Coerce Object undo,CallbackInfo ci){
        if(!Editor.isDrawing()) return;
        ci.cancel();
        Editor.capture(buffer);
    }
    @Inject(method={"pushBlockBufferChangeWithNBT","pushPositionSetRegionChangeWithNBT","pushBlockRegionChangeWithNBT"},at=@At("HEAD"),cancellable=true)
    private static void tma$other(CallbackInfo ci){if(Editor.isDrawing()) ci.cancel();}
}
