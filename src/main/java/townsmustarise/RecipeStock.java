package townsmustarise.mixin;

import com.alex.test.village.building.StorageInventory;
import com.alex.test.village.villagers.builder.craft.RecipeBook;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import townsmustarise.Supplies;

@Mixin(value=RecipeBook.class,remap=false)
abstract class RecipeStock {
    @Redirect(method="villageLedger",at=@At(value="INVOKE",target="Lcom/alex/test/village/building/StorageInventory;peek(I)Lnet/minecraft/world/item/ItemStack;"))
    private static ItemStack tma$ingredients(StorageInventory inv,int slot){
        return Supplies.sample(inv.peek(slot));
    }
}
