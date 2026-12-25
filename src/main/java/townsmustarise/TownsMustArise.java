package townsmustarise;

import com.alex.test.block.PianoLock;
import com.alex.test.village.*;
import com.alex.test.village.villagers.builder.blueprint.*;
import com.alex.test.village.villagers.builder.project.*;
import com.alex.test.village.villagers.core.Profession;
import com.alex.test.entity.NpcEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import java.util.*;

@Mod(TownsMustArise.ID)
public final class TownsMustArise {
    static final String ID="towns_must_arise";
    static final int BATCH=2000;
    record Draft(int action, Map<BlockPos,BlockState> blocks, Map<Integer,String> builders) implements CustomPacketPayload {
        Draft(int action, Map<BlockPos,BlockState> blocks){this(action,blocks,Map.of());}
        static final Type<Draft> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath(ID,"draft"));
        public Type<Draft> type(){return TYPE;}
        void write(RegistryFriendlyByteBuf b){
            b.writeByte(action); b.writeVarInt(blocks.size());
            blocks.forEach((p,s)->{b.writeBlockPos(p); b.writeVarInt(Block.getId(s));});
            b.writeVarInt(builders.size());
            builders.forEach((id,name)->{b.writeVarInt(id); b.writeUtf(name,128);});
        }
        static Draft read(RegistryFriendlyByteBuf b){
            int action=b.readByte(), n=b.readVarInt();
            if(n<0 || n>BATCH || n>b.readableBytes()/9) throw new IllegalArgumentException("Draft size");
            Map<BlockPos,BlockState> data=new HashMap<>();
            for(int i=0;i<n;i++){
                var pos=b.readBlockPos();
                var state=Block.BLOCK_STATE_REGISTRY.byId(b.readVarInt());
                if(state==null) throw new IllegalArgumentException("Draft block state");
                data.put(pos,state);
            }
            int count=b.readVarInt();
            if(count<0 || count>4096) throw new IllegalArgumentException("Builder list");
            Map<Integer,String> builders=new LinkedHashMap<>();
            for(int i=0;i<count;i++) builders.put(b.readVarInt(),b.readUtf(128));
            return new Draft(action,data,builders);
        }
    }
    public TownsMustArise(IEventBus bus){bus.addListener(this::register);}
    private void register(RegisterPayloadHandlersEvent e){
        e.registrar("5").playBidirectional(Draft.TYPE,StreamCodec.of((b,d)->d.write(b),Draft::read), (d,c)->{
            if(c.player() instanceof ServerPlayer p) handle(p,d);
            else Editor.reply(d);
        });
    }
    private static void answer(ServerPlayer p,int code,String text,Object... args){
        PacketDistributor.sendToPlayer(p,new Draft(code,Map.of()));
        if(!text.isEmpty()) p.sendSystemMessage(Component.translatable(text,args));
    }
    private record Session(UUID town, ResourceKey<Level> dimension, Vec3 position, float yaw, float pitch, GameType mode) {
        // The entry position is used only to return the player.
    }
    private static final Map<ServerPlayer,Session> sessions=new WeakHashMap<>();
    private static final Map<ServerPlayer,Map<BlockPos,BlockState>> pending=new WeakHashMap<>();
    private static final Map<ServerPlayer,Integer> selectedBuilders=new WeakHashMap<>();
    private record Dispatch(int token,UUID town,UUID npc,int entityId,long expires) {}
    private static final Map<ServerPlayer,Map<Integer,Dispatch>> dispatches=new WeakHashMap<>();
    
    private static void end(ServerPlayer p){
        pending.remove(p);
        selectedBuilders.remove(p);
        var session=sessions.remove(p);
        if(session==null) return;
        var level=p.getServer().getLevel(session.dimension());
        var pos=session.position();
        if(level!=null && p.isAlive()){
            p.teleportTo(level,pos.x,pos.y,pos.z,session.yaw(),session.pitch());
            p.setDeltaMovement(Vec3.ZERO);
            p.resetFallDistance();
        }
        p.setGameMode(session.mode());
    }
    @EventBusSubscriber(modid=ID)
    public static final class SessionEvents {
        @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent e){
            if(e.getEntity() instanceof ServerPlayer p) end(p);
        }
        @SubscribeEvent public static void tick(PlayerTickEvent.Post e){
            if(!(e.getEntity() instanceof ServerPlayer p)) return;
            var session=sessions.get(p);
            if(session==null) return;
            var registry=VillageManagerRegistry.get(p.serverLevel().getServer());
            var town=registry.get(session.town());
            if(!p.isAlive() || !p.isSpectator() || !session.dimension().equals(p.level().dimension())
                || town==null || registry.isVillageInactive(session.town()) || !canEdit(town,p)){
                end(p);
                answer(p,0,"tma.server.closed");
            }
        }
    }
    private static void handle(ServerPlayer p,Draft draft){
        if(draft.action()==0){
            if(sessions.containsKey(p)){end(p);answer(p,0,"");}
            return;
        }
        var level=p.serverLevel();
        var registry=VillageManagerRegistry.get(level.getServer());
        if(draft.action()==1){
            if(sessions.containsKey(p)){answer(p,1,"");return;}
            var town=registry.findVillageAt(level,p.blockPosition());
            if(town==null){answer(p,0,"tma.server.missing");return;}
            if(!canEdit(town,p)){answer(p,0,"tma.server.owner");return;}
            if(!p.isAlive() || p.isPassenger() || p.isSleeping()){
                answer(p,0,"tma.server.dismount");return;
            }
            var session=new Session(town.getVillageId(),level.dimension(),p.position(),p.getYRot(),p.getXRot(),p.gameMode.getGameModeForPlayer());
            p.setGameMode(GameType.SPECTATOR);
            if(!p.isSpectator()){answer(p,0,"tma.server.mode");return;}
            sessions.put(p,session);
            sendBuilders(p,town,1);return;
        }
        if(draft.action()==5){
            var session=sessions.get(p); var town=session==null?null:registry.get(session.town());
            if(town!=null) sendBuilders(p,town,5);
            return;
        }
        if(draft.action()==6){
            var session=sessions.get(p); var town=session==null?null:registry.get(session.town());
            int id=draft.builders().keySet().stream().findFirst().orElse(-1);
            if(town!=null && builder(town,p,id)!=null) selectedBuilders.put(p,id);
            return;
        }
        if((draft.action()!=2 && draft.action()!=4) || draft.blocks().isEmpty()) return;
        // Axiom moves the camera in spectator mode. Validate the site against the
        // town at entry, never against the moving camera or its game mode.
        var session=sessions.get(p);
        var v=session==null?null:registry.get(session.town());
        if(v==null || v.getLevel()!=level || !session.dimension().equals(level.dimension()) || !p.isAlive() || !p.isSpectator()
            || registry.isVillageInactive(session.town()) || !canEdit(v,p)){
            end(p);answer(p,0,"tma.server.town");return;
        }
        if(draft.action()==4){
            pending.computeIfAbsent(p,k->new HashMap<>()).putAll(draft.blocks());
            return;
        }
        var blocks=pending.remove(p);
        if(blocks==null) blocks=draft.blocks();
        else blocks.putAll(draft.blocks());
        int builderId=selectedBuilders.getOrDefault(p,-1);
        var npc=builder(v,p,builderId);
        if(npc==null){sendBuilders(p,v,5);return;}

        BlockPos min=blocks.keySet().iterator().next(), max=min;
        for(var entry:blocks.entrySet()){
            var pos=entry.getKey(); var state=entry.getValue();
            if(!v.contains(pos)){answer(p,3,"tma.server.border",pos.toShortString());return;}
            if(level.isOutsideBuildHeight(pos) || !level.hasChunkAt(pos)
                || !level.getWorldBorder().isWithinBounds(pos)){
                answer(p,3,"tma.server.area",pos.toShortString()); return;
            }
            var current=level.getBlockState(pos);
            if(state.is(Blocks.AIR) || (!current.isAir() && !current.equals(state))){
                // The owner authorizes the order; the builder must not be rejected by
                // the player's interaction range/claim check when clearing its site.
                // Block entities remain protected because removing them would lose data.
                if(current.getDestroySpeed(level,pos)<0
                    || current.getBlock() instanceof GameMasterBlock
                    || PianoLock.isLocked(current)){
                    answer(p,3,"tma.server.remove",pos.toShortString()); return;
                }
            }
            // The blueprint palette preserves the full state, including orientation.
            if(!state.is(Blocks.AIR) && (state.isAir()
                || !(state.getBlock().asItem() instanceof BlockItem item) || item.getBlock()!=state.getBlock()
                || state.hasBlockEntity() || state.getBlock() instanceof GameMasterBlock)){
                answer(p,3,"tma.server.space",pos.toShortString()); return;
            }
            min=new BlockPos(Math.min(min.getX(),pos.getX()),Math.min(min.getY(),pos.getY()),Math.min(min.getZ(),pos.getZ()));
            max=new BlockPos(Math.max(max.getX(),pos.getX()),Math.max(max.getY(),pos.getY()),Math.max(max.getZ(),pos.getZ()));
        }
        int w=max.getX()-min.getX()+1,h=max.getY()-min.getY()+1,d=max.getZ()-min.getZ()+1;
        long volume=(long)w*h*d;
        if(volume>Integer.MAX_VALUE-8 || volume>Runtime.getRuntime().maxMemory()/16){
            answer(p,3,"tma.server.memory");return;
        }
        int[] cells=new int[(int)volume]; Arrays.fill(cells,Blueprint.VOID);
        Map<BlockState,Integer> palette=new LinkedHashMap<>();
        for(var entry:blocks.entrySet()){
            var a=entry.getKey().subtract(min);
            cells[(a.getY()*d+a.getZ())*w+a.getX()]=palette.computeIfAbsent(entry.getValue(),s->palette.size());
        }
        var bp=new Blueprint("Sketch",w,h,d,List.copyOf(palette.keySet()),cells,Map.of(),Map.of(),Blueprint.SourceFormat.STRUCTURE,3955,0);
        try{
            byte[] bytes=BlueprintWriter.toBytes(bp);
            int id=level.random.nextInt(1,Integer.MAX_VALUE);
            if(!BlueprintUploads.begin(p,id,bytes.length)){answer(p,3,"tma.server.size"); return;}
            int size=BlueprintUploads.CHUNK_BYTES;
            for(int i=0;i<bytes.length;i+=size) BlueprintUploads.chunk(p,id,Arrays.copyOfRange(bytes,i,Math.min(bytes.length,i+size)));
            var dispatch=new Dispatch(level.random.nextInt(Integer.MIN_VALUE,-1),session.town(),npc.getUUID(),builderId,level.getGameTime()+1200);
            var queue=dispatches.computeIfAbsent(p,ignored->new HashMap<>());
            queue.values().removeIf(entry->entry.expires()<level.getGameTime());
            if(queue.putIfAbsent(dispatch.token(),dispatch)!=null){answer(p,3,"tma.order.rejected");return;}
            BuildOrders.order(p,dispatch.token(),id,"Sketch.nbt",min,Rotation.NONE,Mirror.NONE,false);
            end(p);
            answer(p,2,"tma.server.sent");
        }catch(java.io.IOException ex){answer(p,3,"tma.server.io",ex.getMessage());}
    }

    private static boolean canEdit(VillageManager town, ServerPlayer p){
        return switch(town.claim().rankOf(p.getUUID())){
            case OWNER, OFFICER -> true;
            default -> false;
        };
    }

    private static NpcEntity builder(VillageManager town, ServerPlayer p, int id){
        if(town==null || id<0) return null;
        for(var model:town.getVillagers()){
            var npc=model.puppet();
            if(npc!=null && npc.getId()==id && npc.isAlive() && npc.getProfession()==Profession.BUILDER
                && npc.canPlayerAccessSettings(p)) return npc;
        }
        return null;
    }
    private static void sendBuilders(ServerPlayer p, VillageManager town, int action){
        Map<Integer,String> list=new LinkedHashMap<>();
        for(var model:town.getVillagers()){
            var npc=model.puppet();
            if(npc!=null && npc.isAlive() && npc.getProfession()==Profession.BUILDER && npc.canPlayerAccessSettings(p))
                {
                    String name=Objects.toString(npc.givenName(),"").replace('#',' ');
                    list.put(npc.getId(),name.substring(0,Math.min(128,name.length())));
                }
        }
        if(list.isEmpty()){if(action==1) end(p);answer(p,action==1?0:3,"tma.server.none");return;}
        if(list.size()==1) selectedBuilders.put(p,list.keySet().iterator().next());
        else selectedBuilders.remove(p);
        PacketDistributor.sendToPlayer(p,new Draft(action,Map.of(),list));
    }
    // Towntopia calls targetFor once on entry and again from finish on the server thread.
    public static BuildOrders.Target resolveOrder(ServerPlayer p,int id,boolean finish){
        var queue=dispatches.get(p);
        var dispatch=queue==null?null:(finish?queue.remove(id):queue.get(id));
        if(dispatch==null) return BuildOrders.targetFor(p,id);
        var registry=VillageManagerRegistry.get(p.serverLevel().getServer());
        var town=registry.get(dispatch.town());
        if(town==null || town.getLevel()!=p.serverLevel() || !p.isAlive() || registry.isVillageInactive(dispatch.town())
            || !canEdit(town,p) || dispatch.expires()<p.serverLevel().getGameTime()) return null;
        var npc=builder(town,p,dispatch.entityId());
        return npc!=null && npc.getUUID().equals(dispatch.npc())?new BuildOrders.Target(npc,town):null;
    }
}
