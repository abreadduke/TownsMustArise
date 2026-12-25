package townsmustarise.mixin;

import com.alex.test.village.building.*;
import com.alex.test.village.tokens.VillageTokenBinding;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import townsmustarise.Supplies;
import java.util.*;

@Mixin(value=StorageBuilding.class,remap=false)
abstract class Warehouse {
    /** Builder construction may use every stack in its town storage. */
    @Inject(method="mayUse", at=@At("HEAD"), cancellable=true)
    private void tma$allMaterials(ServerLevel level, ItemStack stack, CallbackInfoReturnable<Boolean> cir){
        if(Supplies.current.get()!=null) cir.setReturnValue(true);
    }

    @Inject(method="mayUseAsMaterial", at=@At("HEAD"), cancellable=true)
    private void tma$allConstructionMaterials(ServerLevel level, ItemStack stack, CallbackInfoReturnable<Boolean> cir){
        if(Supplies.current.get()!=null) cir.setReturnValue(true);
    }

    @Inject(method="matchesWanted", at=@At("HEAD"), cancellable=true)
    private void tma$ignoreOwnership(ServerLevel level, ItemStack stored, ItemStack wanted,
                                     CallbackInfoReturnable<Boolean> cir){
        if(Supplies.current.get()!=null && !stored.isEmpty() && !wanted.isEmpty()
            && stored.is(wanted.getItem())) cir.setReturnValue(true);
    }

    @Redirect(method={"chestContainsItem","peekItemFromChest","withdrawItemFromChest"},
        at=@At(value="INVOKE",target="Lcom/alex/test/village/building/StorageInventory;peek(I)Lnet/minecraft/world/item/ItemStack;"),require=3)
    private ItemStack tma$peek(StorageInventory inv,int slot){
        return Supplies.sample(inv.peek(slot));
    }

    @Redirect(method="withdrawItemFromChest",at=@At(value="INVOKE",target="Lcom/alex/test/village/building/StorageInventory;take(II)Lnet/minecraft/world/item/ItemStack;"))
    private ItemStack tma$take(StorageInventory inv,int slot,int count){
        return Supplies.sample(inv.take(slot,count));
    }

    // The shared index skips unbound items. Scan only this warehouse for builder trips.
    @Inject(method="exactItemCandidates",at=@At("HEAD"),cancellable=true)
    private void tma$find(ServerLevel level,ItemStack item,CallbackInfoReturnable<List<BlockPos>> result){
        var town=Supplies.current.get();
        var storage=(StorageBuilding)(Object)this;
        if(town==null || !VillageTokenBinding.of(town).equals(storage.owner(level))) return;
        var found=new ArrayList<BlockPos>();
        for(var pos:storage.getFunctionalBlocks())
            if(storage.chestContainsItem(level,pos,item)) found.add(storage.primaryContainerPos(level,pos));
        result.setReturnValue(new ArrayList<>(new LinkedHashSet<>(found)));
    }
}
