package townsmustarise;

import com.alex.test.village.VillageManager;
import com.alex.test.village.tokens.VillageTokenBinding;
import net.minecraft.world.item.ItemStack;

public final class Supplies {
    public static final ThreadLocal<VillageManager> current=new ThreadLocal<>();

    // Only give plain, unclaimed stock a town marker. Never mutate a peeked stack.
    public static ItemStack sample(ItemStack stack){
        var town=current.get();
        if(town==null || stack.isEmpty() || !stack.getComponentsPatch().isEmpty()
            || VillageTokenBinding.isBound(stack)) return stack;
        var copy=stack.copy();
        return VillageTokenBinding.bind(copy,town)?copy:stack;
    }
}
