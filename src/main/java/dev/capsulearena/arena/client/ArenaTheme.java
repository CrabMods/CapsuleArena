package dev.capsulearena.arena.client;

import com.google.gson.JsonParser;
import dev.capsulearena.CapsuleArena;
import dev.capsulearena.hud.SourceUnitCatalog;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import java.util.*;
import com.mojang.blaze3d.systems.RenderSystem;

/** Each resource pack can override just one palette key, layer or texture. */
final class ArenaTheme {
    private static final ResourceLocation CONFIG=ResourceLocation.parse("capsulearena_matches:arena/theme.json");
    private record Layer(ResourceLocation texture,int x,int y,int w,int h) {}
    private final Map<String,Integer> palette=new HashMap<>();
    private final Map<String,Layer> layers=new HashMap<>();
    private static ArenaTheme current;
    private String name="Skyport";
    /** Imported room panels replace the built-in screen when the content declares them; the property forces either. */
    static boolean legacy() {
        String forced=System.getProperty("capsulearena.matches.legacyCanvas");
        return forced==null ? dev.capsulearena.arena.hud.MatchPresentation.get().roomPanels() : Boolean.parseBoolean(forced);
    }
    static void reload(ResourceManager resources) { current=null; }
    static ArenaTheme get(){
        if(current==null)current=new ArenaTheme(Minecraft.getInstance().getResourceManager());
        return current;
    }
    private ArenaTheme(ResourceManager rm){
        for(var resource:rm.getResourceStack(CONFIG)){
            try(var reader=resource.openAsReader()){
                var root=JsonParser.parseReader(reader).getAsJsonObject();
                var colors=new HashMap<>(palette);var draws=new HashMap<>(layers);
                if(root.has("colors"))root.getAsJsonObject("colors").entrySet().forEach(e->{
                    String rgb=e.getValue().getAsString();
                    if(!rgb.matches("[0-9a-fA-F]{6}"))throw new IllegalArgumentException("RGB "+rgb);
                    colors.put(e.getKey(),0xff000000|Integer.parseInt(rgb,16));
                });
                if(root.has("components"))root.getAsJsonObject("components").entrySet().forEach(e->{
                    var component=e.getValue().getAsJsonObject();var previous=draws.get(e.getKey());
                    var id=component.has("texture")?ResourceLocation.parse(component.get("texture").getAsString()):previous.texture;
                    if(rm.getResource(id).isEmpty()) throw new IllegalArgumentException("Missing "+id);
                    var a=component.getAsJsonArray("layout");
                    var layer=a==null ? new Layer(id,previous.x,previous.y,previous.w,previous.h)
                        :new Layer(id,a.get(0).getAsInt(),a.get(1).getAsInt(),a.get(2).getAsInt(),a.get(3).getAsInt());
                    if(layer.w<1 || layer.h<1 || layer.w>1024 || layer.h>1024)throw new IllegalArgumentException("Invalid layer bounds");
                    draws.put(e.getKey(),layer);
                });
                if(root.has("name"))name=root.get("name").getAsString();
                palette.putAll(colors);layers.putAll(draws);
            }catch(Exception bad){CapsuleArena.LOGGER.warn("Rejected Arena theme layer from {}",resource.sourcePackId(),bad);}
        }
        CapsuleArena.LOGGER.info("Arena theme {} loaded with {} layers",name,layers.size());
    }
    int color(String key){return palette.getOrDefault(key,0xffc7e2f3);}
    void paint(GuiGraphics g,String key,int x,int y){
        var l=layers.get(key);if(l==null)return;
        RenderSystem.enableBlend();
        g.blit(l.texture,x+l.x,y+l.y,0,0,l.w,l.h,l.w,l.h);
    }
    static void portrait(GuiGraphics g,int unit,int x,int y,int size){
        var catalog=SourceUnitCatalog.bundled();var entry=catalog.entry(unit);
        if(entry==null)return;
        var sprite=catalog.library().sprite(entry.sprite(1));
        if(sprite==null || sprite.frames().isEmpty())return;
        var frame=sprite.frames().getFirst();var tex=catalog.library().texture(frame.texturePath());
        if(tex==null)return;
        RenderSystem.enableBlend();
        g.blit(ResourceLocation.parse(tex.resource()),x,y,size,size,frame.u0()*tex.width(),frame.v0()*tex.height(),
                Math.round((frame.u1()-frame.u0())*tex.width()),Math.round((frame.v1()-frame.v0())*tex.height()),tex.width(),tex.height());
    }
    static void deck(GuiGraphics g){
        var grid=ArenaGridClient.view();var tag=ArenaTagClient.view();
        boolean gridOpen=grid!=null && grid.running() && grid.destroyed();
        boolean tagOpen=tag!=null && tag.running() && ArenaTagClient.modal();
        if(!tagOpen && !gridOpen)return;
        var theme=get();
        int n=gridOpen?grid.banks().size():tag.banks().size();
        int x=(g.guiWidth()-n*48)/2,y=g.guiHeight()/2-28;
        for(int j=0;j<n;j++,x+=48){
            var hp=gridOpen?grid.banks().get(j).hp():tag.banks().get(j).hp();
            var max=gridOpen?grid.banks().get(j).fullHp():tag.banks().get(j).fullHp();
            var id=gridOpen?grid.banks().get(j).unitId():tag.banks().get(j).unitId();
            int color=theme.color((gridOpen?grid.active():tag.active())==j?"amber":"focus");
            g.fill(x,y,x+46,y+59,theme.color("canvas"));portrait(g,id,x+3,y+3,40);
            g.fill(x+3,y+44,x+3+(int)(40*hp/max),y+46,color);
            g.drawCenteredString(Minecraft.getInstance().font,Integer.toString(j+1),x+23,y+48,color);
        }
    }
}
