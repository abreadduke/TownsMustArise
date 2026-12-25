package townsmustarise;

import com.moulberry.axiom.clipboard.Placement;
import com.moulberry.axiom.clipboard.Selection;
import com.moulberry.axiom.clipboard.SelectionHistoryElement;
import com.moulberry.axiom.editor.EditorUI;
import com.moulberry.axiom.restrictions.AxiomPermission;
import com.moulberry.axiom.collections.PositionConsumer;
import com.moulberry.axiom.collections.PositionSet;
import com.moulberry.axiom.world_modification.BlockBuffer;
import com.moulberry.axiom.render.ChunkRenderOverrider;
import com.moulberry.axiom.render.regions.ChunkedBlockRegion;
import com.moulberry.axiom.tools.ToolManager;
import imgui.moulberry92.ImGui;
import imgui.moulberry92.flag.ImGuiWindowFlags;
import java.util.*;
import net.minecraft.client.*;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.*;
import net.neoforged.neoforge.network.PacketDistributor;
import net.minecraft.client.resources.language.I18n;
import static townsmustarise.TownsMustArise.*;

@EventBusSubscriber(modid=ID,value=Dist.CLIENT)
public final class Editor {
    static final KeyMapping toggle=new KeyMapping("key.towns_must_arise.sketch",71,"key.categories.towns_must_arise");
    @EventBusSubscriber(modid=ID,value=Dist.CLIENT,bus=EventBusSubscriber.Bus.MOD)
    public static class Keys {
        @SubscribeEvent public static void register(RegisterKeyMappingsEvent e){e.register(toggle);}
    }
    static final Map<BlockPos,BlockState> blocks=new LinkedHashMap<>();
    private static final Map<BlockPos,BlockState> rendered=new HashMap<>();
    private static final Deque<Map<BlockPos,BlockState>> previous=new ArrayDeque<>();
    private static final Deque<Map<BlockPos,BlockState>> future=new ArrayDeque<>();
    private static final Set<String> draftTools=Set.of("PainterTool","NoisePainterTool","GradientPainterTool",
        "FreehandDraw","SculptDrawTool","RockTool","WeldTool","MeltTool","ShapeTool","PathTool",
        "ModellingTool","ElevationTool","SlopeTool","SmoothTool","DistortTool","RoughenTool",
        "BlendTool","ShatterTool","ExtrudeTool","ModifyTool","TextTool","FloodfillTool","FluidBall","StampTool",
        "BoxSelectTool","FreehandSelect","LassoSelect","MagicSelectTool","RulerTool");
    static volatile boolean active;
    static boolean waiting,registered,available;
    public static boolean ownsPreview;
    static int radius;
    static Object world;
    private static boolean exitRequested;
    private static int tool=-1,oldTool=-1;
    private static SelectionHistoryElement oldSelection;
    private static boolean oldSelectionVisible;
    private static String status="";
    private static final Map<Integer,String> builders=new LinkedHashMap<>();
    private static int selectedBuilder=-1;
    static String tr(String key){return I18n.get(key);}
    public static boolean isDrawing(){return active;}
    public static boolean sketchSession(){
        var mc=Minecraft.getInstance();
        return active && world==mc.level && mc.player!=null && mc.gameMode!=null
            && mc.gameMode.getPlayerMode()==GameType.SPECTATOR;
    }
    public static boolean sketchPermissions(EnumSet<AxiomPermission> permissions){
        if(!sketchSession()) return false;
        for(int i=0;i<ToolManager.getTools().size();i++){
            if(allowed(i) && permissions.equals(ToolManager.getToolByIndex(i).requiredPermissions())) return true;
        }
        return false;
    }
    public static boolean allowed(int index){
        var value=ToolManager.getToolByIndex(index);
        return index==tool || value!=null && draftTools.contains(value.getClass().getSimpleName());
    }
    private static void tell(String text){
        var player=Minecraft.getInstance().player;
        if(player!=null) player.displayClientMessage(Component.literal(text),false);
    }
    static void begin(){
        var mc=Minecraft.getInstance();
        if(active || waiting || mc.player==null || mc.level==null) return;
        if(!available){tell(tr("tma.sketch.requires_axiom"));return;}
        if(EditorUI.isEnabled()){tell(tr("tma.sketch.close_axiom"));return;}
        // The server checks the town rank and switches to spectator before replying.
        if(mc.gameMode==null) return;
        if(Placement.INSTANCE.isPlacing()){tell(tr("tma.sketch.finish_placement"));return;}
        world=mc.level;
        request(1);
    }
    private static void open(){
        var mc=Minecraft.getInstance();
        active=true;
        try{
            oldTool=ToolManager.getCurrentToolIndex();
            oldSelectionVisible=Selection.shouldRenderSelection();
            oldSelection=Selection.getSelectionBuffer().createHistoryElement();
            Selection.clearSelectionNoHistory();
            mc.gameMode.stopDestroyBlock();
            EditorUI.enable();
            if(!EditorUI.isEnabled()){
                tell(tr("tma.tool.spectator"));
                request(0);return;
            }
            ToolManager.setCurrentToolIndex(tool);
            ToolManager.setToolSelected(true);
            if(ToolManager.getCurrentToolIndex()!=tool) throw new IllegalStateException("Axiom tool not selected");
        }catch(RuntimeException | LinkageError err){
            request(0);
            System.getLogger(ID).log(System.Logger.Level.ERROR,"Opening sketch",err);
            tell(tr("tma.sketch.open_failed"));
        }
    }
    public static void discardSlots(){EditorUI.inventoryOverrides.clear();}
    public static void releasePreview(){
        if(!ownsPreview) return;
        ownsPreview=false;
        ChunkRenderOverrider.release(ID);
        rendered.clear();
    }
    private static void close(){
        var mc=Minecraft.getInstance();
        boolean same=mc.level!=null && mc.level==world && mc.player!=null;
        try{
            if(active){
                try{
                    releasePreview();
                    ToolManager.getCurrentTool().reset();
                    if(Placement.INSTANCE.isPlacing()) Placement.INSTANCE.stopPlacement();
                    if(same && oldSelection!=null){
                        oldSelection.applyToSelection();
                        Selection.setShouldRenderSelection(oldSelectionVisible);
                    }
                }finally{
                    EditorUI.disable();
                }
            }
        }catch(RuntimeException | LinkageError err){
            System.getLogger(ID).log(System.Logger.Level.WARNING,"Closing sketch",err);
        }finally{
            boolean restore=active && same;
            publishHidden(Map.of());
            active=false;waiting=false;exitRequested=false;world=null;oldSelection=null;
            blocks.clear();rendered.clear();previous.clear();future.clear();status="";
            if(restore && oldTool>=0) ToolManager.setCurrentToolIndex(oldTool);
            oldTool=-1;
        }
    }
    static void reply(Draft packet){
        int code=packet.action();
        if(!waiting && !(active && (code==0 || code==5))) return;
        if(world==null || world!=Minecraft.getInstance().level) return;
        waiting=false;
        if(code==0 || code==2){close();return;}
        if(code==1 && !active) open();
        if(code==1 || code==5){
            builders.clear(); builders.putAll(packet.builders());
            selectedBuilder=builders.size()==1?builders.keySet().iterator().next():-1;
        }
        if(code==3) status=tr("tma.order.rejected");
    }
    static void reply(int code){reply(new Draft(code,Map.of()));}
    static void request(int code){
        if(waiting || code==2 && blocks.isEmpty()) return;
        waiting=true;
        if(code!=2){PacketDistributor.sendToServer(new Draft(code,Map.of()));return;}
        var batch=new LinkedHashMap<BlockPos,BlockState>();
        for(var entry:blocks.entrySet()){
            if(batch.size()==BATCH){
                PacketDistributor.sendToServer(new Draft(4,batch));
                batch=new LinkedHashMap<>();
            }
            batch.put(entry.getKey(),entry.getValue());
        }
        PacketDistributor.sendToServer(new Draft(2,batch));
    }
    public static boolean deleteSelection(){
        var selection=Selection.getSelectionBuffer();
        return capture(BlockPos.ZERO,out->selection.forEach((x,y,z)->out.accept(x,y,z,Blocks.AIR.defaultBlockState())));
    }
    static void previewRemoval(Map<BlockPos,BlockState> next,BlockPos pos,BlockState original){
        if(original.isAir()) next.remove(pos);
        else next.put(pos.immutable(),Blocks.AIR.defaultBlockState());
    }
    static void replace(Map<BlockPos,BlockState> next){
        if(waiting || next.equals(blocks)) return;
        future.clear();
        if(previous.size()>=24) previous.removeFirst();
        previous.addLast(Map.copyOf(blocks));
        applySnapshot(next);
    }
    public static void history(boolean redo){
        if(!active || waiting || world!=Minecraft.getInstance().level) return;
        var from=redo?future:previous;
        var to=redo?previous:future;
        if(from.isEmpty()) return;
        to.addLast(Map.copyOf(blocks));
        applySnapshot(from.removeLast());
    }
    private static void applySnapshot(Map<BlockPos,BlockState> next){
        blocks.clear();blocks.putAll(next);status="";
        publishHidden(blocks);
    }
    public static boolean capture(ChunkedBlockRegion region,BlockPos offset){
        return capture(offset,region::forEachEntry);
    }
    public static boolean capture(PositionSet positions,BlockState state){
        return capture(BlockPos.ZERO,out->positions.forEach((x,y,z)->out.accept(x,y,z,state)));
    }
    public static boolean capture(BlockBuffer buffer){
        // Buffer coordinates are absolute; the history origin is only a marker.
        return capture(BlockPos.ZERO,buffer::forEach);
    }
    private static boolean capture(BlockPos offset,java.util.function.Consumer<PositionConsumer<BlockState>> read){
        var mc=Minecraft.getInstance();
        if(!active || waiting || !mc.isSameThread() || mc.level==null || mc.level!=world) return false;
        var next=new LinkedHashMap<>(blocks);
        read.accept((x,y,z,state)->{
            if(state==null || state==BlockBuffer.EMPTY_STATE || state.hasBlockEntity()) return;
            BlockPos p=offset.offset(x,y,z);
            if(mc.level.isOutsideBuildHeight(p) || !mc.level.hasChunkAt(p)) return;
            var original=DraftTerrain.original(mc.level,p);
            if(state.isAir()) previewRemoval(next,p,original);
            else if(original.equals(state)) next.remove(p);
            else next.put(p,state);
        });
        replace(next);
        return true;
    }
    public static void panel(){
        if(!EditorUI.isEnabled()) return;
        if(ImGui.begin(tr("tma.panel.title"),ImGuiWindowFlags.AlwaysAutoResize)){
            ImGui.text(tr("tma.tool.preview")+blocks.size());
            if(!status.isEmpty()) ImGui.text(status);
            if(builders.size()>1 && selectedBuilder<0){
                ImGui.text(tr("tma.builder.choose"));
                for(var b:builders.entrySet()) if(ImGui.button(b.getValue()+" ("+b.getKey()+")##builder"+b.getKey())){
                    selectedBuilder=b.getKey();
                    PacketDistributor.sendToServer(new Draft(6,Map.of(),Map.of(selectedBuilder,"")));
                }
            }
            else if(waiting) ImGui.text(tr("tma.order.checking"));
            else {
                if(ImGui.button(tr("tma.sketch.brush"))){ToolManager.setCurrentToolIndex(tool);ToolManager.setToolSelected(true);}
                if(!previous.isEmpty() && ImGui.button(tr("tma.tool.undo"))) history(false);
                if(!future.isEmpty() && ImGui.button(tr("tma.tool.redo"))) history(true);
                if(Selection.selectedBlockCount()>0 && ImGui.button(tr("tma.selection.hide"))) deleteSelection();
                if(!blocks.isEmpty() && ImGui.button(tr("tma.order.send"))) request(2);
                if(ImGui.button(tr("tma.exit"))) exitRequested=true;
            }
        }
        ImGui.end();
    }
    @SubscribeEvent public static void tick(ClientTickEvent.Post event){
        var mc=Minecraft.getInstance();
        if(world!=null && (world!=mc.level || mc.player==null)) close();
        if(mc.player==null) return;
        if(!registered){
            registered=true;
            try{
                SketchTool.install();
                tool=ToolManager.getTools().size()-1;
                available=tool>=0 && "Towns Must Arise".equals(ToolManager.getToolByIndex(tool).name());
            }catch(LinkageError | RuntimeException | ServiceConfigurationError error){
                System.getLogger(ID).log(System.Logger.Level.WARNING,"Axiom tool unavailable",error);
            }
        }
        while(toggle.consumeClick()) if(!waiting && mc.screen==null){
            if(active) exitRequested=true; else begin();
        }
        if(!active) return;
        if(exitRequested || !EditorUI.isEnabled() || mc.gameMode==null || mc.gameMode.getPlayerMode()!=GameType.SPECTATOR){request(0);return;}
        DraftTerrain.sync(blocks);
    }
    @SubscribeEvent public static void interact(InputEvent.InteractionKeyMappingTriggered e){
        if(active){e.setCanceled(true);e.setSwingHand(false);}
    }
    public static boolean hidesBlockEntity(BlockEntity entity){
        return entity.getLevel()==world && hidesBlock(entity.getBlockPos());
    }
    // All cells, including new solids, are meshed once by the normal chunk renderer.
    private static volatile Map<BlockPos,BlockState> preview=Map.of();
    public static BlockState previewState(BlockPos pos){return preview.get(pos);}
    public static BlockState previewState(int x,int y,int z){return preview.isEmpty()?null:preview.get(new BlockPos(x,y,z));}
    public static boolean hidesBlock(BlockPos pos){return preview.containsKey(pos);}
    public static boolean hidesBlock(int x,int y,int z){return previewState(x,y,z)!=null;}
    private static void publishHidden(Map<BlockPos,BlockState> draft){
        preview=Map.copyOf(draft);
        DraftTerrain.sync(draft);
    }
}
