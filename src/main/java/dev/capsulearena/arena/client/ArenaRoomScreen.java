package dev.capsulearena.arena.client;
import dev.capsulearena.arena.network.RoomActionPayload;
import dev.capsulearena.arena.network.RoomSnapshotPayload;

import dev.capsulearena.client.hud.*;
import dev.capsulearena.client.*;
import dev.capsulearena.client.renderer.UnitPreview;

import net.minecraft.client.Minecraft;
import dev.capsulearena.arena.hud.*;
import dev.capsulearena.network.*;

/** Source prepare/start/cancel sprites; MC phase authority and result summary.
 * Not an original results/rewards dialog reproduction. Escape only closes UI;
 * explicit leave is available with Backspace, never a vanilla widget. */
public final class ArenaRoomScreen extends ArenaSourceDialogScreen {
    private final RoomSnapshotPayload snapshot;
    private final MatchPanels panels;
    private final MatchPanels.Canvas canvas;
    private final boolean results;
    public ArenaRoomScreen(RoomSnapshotPayload p) {super(SourceRoomPanel.lobby(p.view(),Minecraft.getInstance().player.getUUID()),ignored -> {});snapshot=p;
        var content=MatchPresentation.get();
        panels=content.panels()==null?null:new MatchPanels(content);
        results=panels!=null && p.phase()==3;
        canvas=panels==null?null:results?panels.results(p.view(),Minecraft.getInstance().player.getUUID(),ArenaRoomClient.assists(p.room(),Minecraft.getInstance().player.getUUID())):panels.hangar(p.view());
        if(results) {
            // The result panels fill the canvas; the room bar keeps only the replay button.
            panel().bindSprites(panel().dialog().root().name(),java.util.List.of());
            for(var w:panel().dialog().children())if(!w.name().equals("StartBtn"))panel().setVisible(w.name(),false);
        }
    }
    public RoomSnapshotPayload snapshot() {return snapshot;}
    @Override public boolean mouseClicked(double x,double y,int button) {
        if(ArenaRoomClient.waiting())return false;
        if(super.mouseClicked(x,y,button))return true;
        var self=self();
        if(button!=0 || panels==null || snapshot.phase()!=0 || snapshot.mode()==11 || self==null || self.team()==0)return false;
        var v=canvasViewport();
        int side=panels.emptySlotTeam(snapshot.view(),v.sourceX(x*v.width()/width),v.sourceY(y*v.height()/height));
        if(side==0 || side==self.team())return false;
        ArenaRoomClient.send(RoomActionPayload.Action.TEAM,snapshot.room(),snapshot.revision(),0,side);
        return true;
    }
    private RoomSnapshotPayload.Seat self() {
        var id=Minecraft.getInstance().player.getUUID();
        return snapshot.seats().stream().filter(s->s.pilot().equals(id)).findFirst().orElse(null);
    }
    private static dev.capsulearena.hud.SourceUiPanel.Viewport canvasViewport() {
        var window=Minecraft.getInstance().getWindow();
        return dev.capsulearena.hud.SourceUiPanel.fit(window.getWidth()/window.getGuiScale(),window.getHeight()/window.getGuiScale());
    }
    boolean hidesHud() { return panels!=null; }
    private String hint() {
        var parts=new java.util.ArrayList<String>();
        var self=self();
        if(snapshot.phase()==0 && self!=null) {
            if(panels!=null && self.team()!=0 && snapshot.mode()!=11)parts.add("switch");
            if(snapshot.mode()==11 && snapshot.host().equals(self.pilot()))parts.add("difficulty");
            if(dev.capsulearena.arena.battle.SourceRoomRoster.deckMode(snapshot.mode()))parts.add("deck");
        }
        parts.add("leave");parts.add("close");
        return parts.stream().map(k->net.minecraft.client.resources.language.I18n.get("arena.matches.hint."+k)).collect(java.util.stream.Collectors.joining("    "));
    }
    @Override public void render(net.minecraft.client.gui.GuiGraphics g,int mouseX,int mouseY,float partial) {
        super.render(g,mouseX,mouseY,partial);
        var v=canvasViewport();
        g.pose().pushPose();g.pose().translate(v.x(),v.y(),0);
        g.pose().scale((float)v.scale(),(float)v.scale(),1);
        if(canvas!=null)for(var name:canvas.names()) {
            text(g,name(name.pilot()),name.x(),name.y(),name.width(),0xffffffff);
        }
        if(canvas!=null)units(g);
        if(panels!=null && !results) {
            // The panel has eight slots; the room allows more pilots.
            var more=MatchPanels.unplaced(snapshot.view()).stream().map(s->name(s.pilot())).toList();
            if(!more.isEmpty())text(g,net.minecraft.client.resources.language.I18n.get("arena.matches.more",String.join(", ",more)),10,30,1004,0xffffffff);
        }
        String hint=hint();float scale=1.5f;
        g.fill(0,0,1024,24,0xa0061020);
        text(g,hint,(1024-font.width(hint)*scale)/2,6,1024,0xffc7e2f3);
        g.pose().popPose();
    }
    private String name(java.util.UUID pilot) {
        var info=minecraft.getConnection()==null?null:minecraft.getConnection().getPlayerInfo(pilot);
        return info==null?pilot.toString().substring(0,6):info.getProfile().getName();
    }
    /** Units standing in the canvas, all at one scale unless one would leave its rectangle. */
    private void units(net.minecraft.client.gui.GuiGraphics g) {
        float seconds=(net.minecraft.Util.getMillis()-opened)/1000f;
        boolean loaded=false;
        g.flush();
        com.mojang.blaze3d.platform.Lighting.setupForEntityInInventory();
        for(var unit:canvas.units()) {
            if(missing.contains(unit.id()))continue;
            String id=Integer.toString(unit.id());
            // One new model per frame keeps the screen responsive while a full room loads.
            if(!UnitPreview.loaded(id)) {if(loaded)continue;loaded=true;}
            var size=UnitPreview.bounds(id);
            if(size==null){missing.add(unit.id());continue;}
            float scale=Math.min(unit.height()/Math.max(STANDING_BLOCKS,size.top()-Math.min(0,size.bottom())),unit.width()*.75f/Math.max(.1f,size.reach()));
            g.pose().pushPose();
            g.pose().translate(unit.x()+unit.width()/2,unit.y()+unit.height()+Math.min(0,size.bottom())*scale,200);
            g.pose().scale(scale,-scale,scale);
            UnitPreview.draw(id,seconds,g.pose(),g.bufferSource(),net.minecraft.client.renderer.LightTexture.FULL_BRIGHT);
            g.pose().popPose();
        }
        g.flush();
        com.mojang.blaze3d.platform.Lighting.setupFor3DItems();
    }
    private static final float STANDING_BLOCKS=2.6f;
    private final long opened=net.minecraft.Util.getMillis();
    private final java.util.Set<Integer> missing=new java.util.HashSet<>();
    /** The game font at the 12 px line height of the imported panels. */
    private void text(net.minecraft.client.gui.GuiGraphics g,String value,float x,float y,int width,int color) {
        g.pose().pushPose();g.pose().translate(x,y,0);g.pose().scale(1.5f,1.5f,1);
        g.drawString(font,font.plainSubstrByWidth(value,(int)(width/1.5f)),0,0,color,false);
        g.pose().popPose();
    }
    @Override public boolean mouseReleased(double x,double y,int button) {
        if(ArenaRoomClient.waiting())return false;String name=panel().pressed();boolean yes=super.mouseReleased(x,y,button);if(!yes)return false;
        switch(name) {
            case "UnitChangeBtn" -> Minecraft.getInstance().setScreen(new ArenaRoomCatalogScreen(snapshot));
            case "ReadyBtn" -> send(RoomActionPayload.Action.READY,1);
            case "CancelBtn" -> send(RoomActionPayload.Action.READY,0);
            case "StartBtn" -> send(snapshot.phase()==3?RoomActionPayload.Action.REPLAY:RoomActionPayload.Action.START,0);
        }return true;
    }
    private void send(RoomActionPayload.Action action,int value) {ArenaRoomClient.send(action,snapshot.room(),snapshot.revision(),value,0);}
    /** In the results phase, the persona badges (HudPersona.Badge) of the viewer's unit over its unit frame. */
    @Override protected java.util.List<dev.capsulearena.hud.SourceUiPanel.Draw> overlayDraws() {
        var draws=new java.util.ArrayList<dev.capsulearena.hud.SourceUiPanel.Draw>();
        if(canvas!=null) {
            draws.addAll(canvas.draws());
            for(var unit:canvas.units())if(missing.contains(unit.id()) && unit.portrait()!=null)draws.add(unit.portrait());
        }
        // The result frame covers the bar, so its button is drawn again on top.
        if(results)draws.addAll(panel().draws());
        if(snapshot.phase()!=3)return java.util.List.copyOf(draws);
        var seat=snapshot.seats().stream().filter(s->s.pilot().equals(Minecraft.getInstance().player.getUUID())).findFirst().orElse(null);
        var unit=seat==null?null:dev.capsulearena.data.UnitRegistry.getUnit(Integer.toString(seat.unit()));
        var persona=unit==null?null:unit.getHudPersona();
        if(persona==null || persona.results().isEmpty())return java.util.List.copyOf(draws);
        var root=panel().dialog().root();
        var frame=panel().dialog().children().stream().filter(w->w.name().equals("UnitFrameIcon")).findFirst().orElseThrow();
        String texture=ArenaPersonaHudRenderer.texture(persona).toString();
        for(var badge:persona.results()) {
            int[] r=persona.sprite(badge.sprite());
            int w=(int)Math.round(r[2]*persona.scale()),h=(int)Math.round(r[3]*persona.scale());
            float x=root.x()+frame.x()+badge.x()-(badge.center()?w/2f:0),y=root.y()+frame.y()+badge.y();
            draws.add(new dev.capsulearena.hud.SourceUiPanel.Draw("persona:"+badge.sprite(),0,0,texture,x,y,w,h,
                    (float)r[0]/persona.width(),(float)r[1]/persona.height(),(float)(r[0]+r[2])/persona.width(),(float)(r[1]+r[3])/persona.height(),-1));
        }
        return java.util.List.copyOf(draws);
    }
    @Override public boolean keyPressed(int key,int scan,int modifiers) {
        if (key == org.lwjgl.glfw.GLFW.GLFW_KEY_D && snapshot.mode() == 11 && snapshot.phase() == 0
                && snapshot.host().equals(Minecraft.getInstance().player.getUUID()) && !ArenaRoomClient.waiting()) {
            send(RoomActionPayload.Action.AI_DIFFICULTY, (snapshot.aiDifficulty() + 1) % 3);
            return true;
        }
        if(key==org.lwjgl.glfw.GLFW.GLFW_KEY_BACKSPACE){send(RoomActionPayload.Action.LEAVE,0);return true;}
        if(snapshot.phase()==0 && dev.capsulearena.arena.battle.SourceRoomRoster.deckMode(snapshot.mode()) && !ArenaRoomClient.waiting()) {
            if(key==org.lwjgl.glfw.GLFW.GLFW_KEY_S){Minecraft.getInstance().setScreen(new ArenaRoomShipScreen(snapshot));return true;}
            if(key==org.lwjgl.glfw.GLFW.GLFW_KEY_DELETE){send(RoomActionPayload.Action.REMOVE_LAST_BANK,0);return true;}
            int slot=key-org.lwjgl.glfw.GLFW.GLFW_KEY_1;
            var seat=snapshot.seats().stream().filter(s->s.pilot().equals(Minecraft.getInstance().player.getUUID())).findFirst().orElse(null);
            if(slot>=0 && slot<4 && seat!=null && slot<=seat.banks().size()) {
                Minecraft.getInstance().setScreen(new ArenaRoomCatalogScreen(snapshot,slot));return true;
            }
        }
        return super.keyPressed(key,scan,modifiers);
    }
}
