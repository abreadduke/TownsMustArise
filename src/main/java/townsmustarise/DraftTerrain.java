package townsmustarise;

import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.levelgen.Heightmap;

/** A reversible client-only view shared by ray casts, tools, lighting and chunk meshes. */
final class DraftTerrain {
    private record Saved(LevelChunkSection section,BlockState original,BlockState shown) {}
    private static final Map<BlockPos,Saved> applied=new HashMap<>();
    private static ClientLevel owner;

    static BlockState original(Level level,BlockPos pos){
        var state=level.getBlockState(pos);
        var saved=applied.get(pos);
        return level==owner && saved!=null && state==saved.shown()
            && level.getChunkAt(pos).getSection(level.getSectionIndex(pos.getY()))==saved.section()?saved.original():state;
    }

    static void sync(Map<BlockPos,BlockState> draft){
        var level=Minecraft.getInstance().level;
        if(owner!=level){applied.clear();owner=level;}
        if(level==null || (!draft.isEmpty() && level!=Editor.world)) return;
        var dirty=new HashSet<SectionPos>();
        applied.entrySet().removeIf(entry->{
            var pos=entry.getKey();
            var saved=entry.getValue();
            if(!level.hasChunkAt(pos)) return true;
            var section=level.getChunkAt(pos).getSection(level.getSectionIndex(pos.getY()));
            // A replacement chunk or incoming world update supersedes our stored original.
            if(section!=saved.section() || section.getBlockState(pos.getX()&15,pos.getY()&15,pos.getZ()&15)!=saved.shown()) return true;
            var requested=draft.get(pos);
            if(requested==saved.shown()) return false;
            change(level,pos,section,requested==null?saved.original():requested,dirty);
            if(requested==null) return true;
            entry.setValue(new Saved(section,saved.original(),requested));
            return false;
        });
        draft.forEach((pos,state)->{
            if(applied.containsKey(pos) || level.isOutsideBuildHeight(pos) || !level.hasChunkAt(pos)) return;
            var section=level.getChunkAt(pos).getSection(level.getSectionIndex(pos.getY()));
            var old=section.getBlockState(pos.getX()&15,pos.getY()&15,pos.getZ()&15);
            applied.put(pos,new Saved(section,old,state));
            if(old!=state) change(level,pos,section,state,dirty);
        });
        var renderer=Minecraft.getInstance().levelRenderer;
        for(var section:dirty) renderer.setSectionDirtyWithNeighbors(section.x(),section.y(),section.z());
    }

    private static void change(ClientLevel level,BlockPos pos,LevelChunkSection section,BlockState state,Set<SectionPos> dirty){
        var chunk=level.getChunkAt(pos);
        int x=pos.getX()&15,y=pos.getY(),z=pos.getZ()&15;
        boolean empty=section.hasOnlyAir();
        // Avoid world callbacks, neighbour physics and destruction of block entities.
        section.setBlockState(x,y&15,z,state);
        for(var type:Heightmap.Types.values()) if(chunk.hasPrimedHeightmap(type))
            chunk.getOrCreateHeightmapUnprimed(type).update(x,y,z,state);
        chunk.getSkyLightSources().update(chunk,x,y,z);
        var light=level.getChunkSource().getLightEngine();
        if(empty!=section.hasOnlyAir()) light.updateSectionStatus(SectionPos.of(pos),section.hasOnlyAir());
        light.checkBlock(pos);
        dirty.add(SectionPos.of(pos));
    }
}
