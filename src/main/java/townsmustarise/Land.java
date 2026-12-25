package townsmustarise;
import com.alex.test.village.*;
import com.alex.test.village.building.HouseBuilding;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;

public final class Land {
    static boolean inside(AABB b,int x,int z){
        return b!=null && x>=b.minX && x<=b.maxX && z>=b.minZ && z<=b.maxZ;
    }
    static boolean supported(VillageManager v,int x,int z){
        AABB b=v.borderBounds();
        if(b==null || inside(b,x,z) || !inside(b.inflate(32),x,z)) return false;
        for(var h:v.getBuildings()) if(h instanceof HouseBuilding && h.isValid()){
            var a=h.shellMin(); var c=h.shellMax();
            if(a==null || c==null) continue;
            int cx=x>>4, cz=z>>4;
            int l=a.getX()>>4,r=c.getX()>>4,t=a.getZ()>>4,d=c.getZ()>>4;
            if(cz>=t && cz<=d && ((x<b.minX && Math.abs(l-(int)Math.floor(b.minX/16))<=1)
                || (x>b.maxX && Math.abs(r-(int)Math.floor(b.maxX/16))<=1))) return true;
            if(cx>=l && cx<=r && ((z<b.minZ && Math.abs(t-(int)Math.floor(b.minZ/16))<=1)
                || (z>b.maxZ && Math.abs(d-(int)Math.floor(b.maxZ/16))<=1))) return true;
        }
        return false;
    }
    public static boolean extra(VillageManager v,BlockPos p){
        var level=v.getLevel(); int x=p.getX(),z=p.getZ();
        if(level==null || !level.getServer().isSameThread() || !supported(v,x,z)) return false;
        var registry=VillageManagerRegistry.get(level.getServer());
        for(var other:registry.all()) if(other!=v && other.getLevel()==level && !registry.isVillageInactive(other.getVillageId())){
            if(inside(other.borderBounds(),x,z) || supported(other,x,z)) return false;
        }
        return true;
    }
}
