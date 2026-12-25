package townsmustarise;

import com.moulberry.axiomclientapi.CustomTool;
import com.moulberry.axiomclientapi.service.ToolService;
import com.moulberry.axiomclientapi.service.ToolRegistryService;
import imgui.moulberry92.ImGui;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.phys.Vec3;
import java.util.ServiceLoader;
import static townsmustarise.Editor.*;

/** No region commits: the tool shares the G-mode draft. */
final class SketchTool implements CustomTool {
    private final ToolService tools;
    private boolean erase;
    private SketchTool(ToolService tools){this.tools=tools;}

    static <T> T service(Class<T> type) throws ReflectiveOperationException {
        var loader=SketchTool.class.getClassLoader();
        try {
            var found=ServiceLoader.load(type,loader).findFirst();
            if(found.isPresent()) return found.get();
        } catch(java.util.ServiceConfigurationError unavailable) {
            // Some module layers cannot enumerate Connector providers.
        }
        // Connector can relocate service descriptors into another module.
        return type.cast(Class.forName("com.moulberry.axiom.services."+type.getSimpleName(),true,loader)
            .getConstructor().newInstance());
    }
    static void install(){
        try{service(ToolRegistryService.class).register(new SketchTool(service(ToolService.class)));}
        catch(ReflectiveOperationException e){throw new IllegalStateException(e);}
    }
    public String name(){return "Towns Must Arise";}
    private void start(){
        Editor.begin();
    }
    public void displayImguiOptions(){
        if(!active){
            if(waiting) ImGui.text(tr("tma.tool.checking"));
            else if(ImGui.button(tr("tma.tool.start"))) start();
            return;
        }
        ImGui.text(tr("tma.tool.count")+blocks.size());
        if(ImGui.button(erase?tr("tma.tool.eraser"):tr("tma.tool.brush"))) erase=!erase;
        if(ImGui.button(tr("tma.tool.diameter")+(2*radius+1))) radius=(radius+1)%4;
    }
    public boolean callConfirm(){
        // Enter in Axiom confirms tools. Only the explicit order button submits.
        return true;
    }
    public boolean callUseTool(){return paint(erase);}
    public boolean callDelete(){return paint(true);}
    private boolean paint(boolean remove){
        if(!active){start();return true;}
        var mc=Minecraft.getInstance();
        if(waiting || mc.level==null || world!=mc.level) return true;
        var hit=tools.raycastBlock();
        Vec3 origin=mc.gameRenderer.getMainCamera().getPosition();
        Vec3 step=tools.getLookDirection().normalize().scale(1.0/32);
        double range=hit==null?160:Math.min(160,origin.distanceTo(hit.getLocation()));
        BlockPos center=hit==null?null:remove?hit.getBlockPos():hit.getBlockPos().relative(hit.getDirection());
        BlockPos last=null, firstErased=null;
        for(int i=0;i<range*32;i++){
            var p=BlockPos.containing(origin.add(step.scale(i)));
            if(blocks.containsKey(p) && !blocks.get(p).isAir()){center=remove?p:last;break;}
            if(firstErased==null && blocks.containsKey(p) && blocks.get(p).isAir()) firstErased=p;
            last=p;
        }
        if(center==null && !remove) center=firstErased;
        if(center==null) return true;
        var state=tools.getActiveBlock();
        if(!remove && (state==null || !(state.getBlock().asItem() instanceof BlockItem) || state.hasBlockEntity())) return true;
        var next=new java.util.LinkedHashMap<>(blocks);
        for(var pos:BlockPos.betweenClosed(center.offset(-radius,-radius,-radius),center.offset(radius,radius,radius))){
            if(!inBrush(pos.subtract(center))) continue;
            if(mc.level.isOutsideBuildHeight(pos) || !mc.level.hasChunkAt(pos)) continue;
            var original=DraftTerrain.original(mc.level,pos);
            if(remove) previewRemoval(next,pos,original);
            else {
                var wanted=state.getBlock().defaultBlockState();
                if(wanted.equals(original)) next.remove(pos);
                else next.put(pos.immutable(),wanted);
            }
        }
        Editor.replace(next);
        return true;
    }
    private static boolean inBrush(BlockPos p){
        return com.moulberry.axiomclientapi.pathers.BallShape.SPHERE.distanceSq(p.getX(),p.getY(),p.getZ())<=radius*radius;
    }
}
