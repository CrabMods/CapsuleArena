package dev.capsulearena.arena.client;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.capsulearena.api.PracticeMatch;
import dev.capsulearena.arena.battle.SourceRoomRoster;
import dev.capsulearena.arena.battle.SourceTagShipData;
import dev.capsulearena.arena.network.*;
import dev.capsulearena.arena.network.RoomActionPayload.Action;
import dev.capsulearena.battle.SourceRoomUnitBanks;
import dev.capsulearena.hud.SourceUnitCatalog;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;
import java.util.*;
import java.util.List;

/** Render-only lobby. All operations use the server-owned roster and revision. */
public final class SkyportScreen extends Screen {
    private static final int W=412,H=274;
    private record Option(String id,int mode,int team){}
    private static final List<Option> MODES=List.of(new Option("practice",11,1),new Option("time",1,1),
        new Option("death",3,1),new Option("personal",1,0),new Option("leader",9,1),
        new Option("tag",7,1),new Option("grid",6,1));
    private record Hit(int x,int y,int w,int h,Runnable click){
        boolean has(int u,int v){return u>=x && v>=y && u<x+w && v<y+h;}
    }
    private final List<Hit> clicks=new ArrayList<>();
    private RoomSnapshotPayload state;
    private List<SourceUnitCatalog.Entry> choices=List.of();
    private int page,bank,team=2,mx,my,ox,oy;
    private float scale=1;
    private boolean joining,expanded;
    private ArenaTheme theme;
    public SkyportScreen(RoomSnapshotPayload snapshot){
        super(Component.translatable("key.capsulearena_matches.open"));refresh(snapshot);
    }
    void refresh(RoomSnapshotPayload next){
        boolean changed=state==null || !state.room().equals(next.room()) || state.mode()!=next.mode();
        state=next;clicks.clear();
        if(changed){
            joining=false;page=bank=0;expanded=false;
            choices=state.mode()==0 ? List.of() : SourceUnitCatalog.bundled().entries().stream()
                    .filter(e->e.catalogEnabled() && !SourceRoomUnitBanks.forms(e.unitId(),state.mode()).isEmpty()).toList();
        }
    }
    @Override public boolean isPauseScreen(){return false;}
    private static String tr(String id){return I18n.get("arena.matches."+id);}
    private String name(SourceUnitCatalog.Entry e){
        String k="arena.matches."+e.unitId();return I18n.exists(k)?I18n.get(k):e.name();
    }
    private String label(int mode,boolean personal){
        return tr(MODES.stream().filter(x->x.mode()==mode && (x.team()==0)==personal).findFirst().orElse(MODES.getFirst()).id);
    }
    private void box(GuiGraphics g,int x,int y,int w,int h,String key){
        g.fill(x+2,y,x+w-2,y+h,theme.color(key));g.fill(x,y+2,x+w,y+h-2,theme.color(key));
        g.fill(x+1,y+1,x+w-1,y+h-1,theme.color(key));
    }
    private void text(GuiGraphics g,String v,int x,int y,int w,String color){
        g.drawString(font,font.plainSubstrByWidth(v,w),x,y,theme.color(color),false);
    }
    private boolean button(GuiGraphics g,int x,int y,int w,int h,String label,String icon,boolean accent,Runnable action){
        var hit=new Hit(x,y,w,h,action);clicks.add(hit);boolean hover=hit.has(mx,my);
        box(g,x,y,w,h,hover?"focus":accent?"amber":"light");
        box(g,x+1,y+1,w-2,h-3,hover?"light":accent?"amber":"card");
        int shift=icon==null?(w<25?Math.max(2,(w-font.width(label))/2):7):32;
        if(icon!=null)theme.paint(g,icon,x,y+(h-26)/2);
        text(g,label,x+shift,y+(h-8)/2,w-shift-2,hover?"focus":accent?"ink":"text");
        return hover;
    }
    private void send(Action action,int value,int side){
        ArenaRoomClient.send(action,state.room(),state.revision(),value,side);
    }
    private void modes(GuiGraphics g){
        text(g,tr(joining?"stage":"mode"),13,122,215,"focus");
        if(joining){
            button(g,328,118,70,16,tr("back"),null,false,()->{joining=false;page=0;});
            if(state.offers().isEmpty())text(g,tr("empty"),14,161,380,"text");
            for(int k=0;k<state.offers().size();k++){
                var o=state.offers().get(k);
                int side=o.roomType()==1?0:o.mode()==11?1:team;
                button(g,13+k%3*130,139+k/3*27,126,24,"#"+(k+1)+"  "+label(o.mode(),side==0)+"  ×"+o.count(),null,false,
                        ()->ArenaRoomClient.send(Action.JOIN,o.room(),o.revision(),0,side));
            }
            button(g,222,118,100,16,tr(team==1?"blue":"orange")+"  ⇄",null,false,()->team=3-team);
        }else{
            text(g,"03:00",361,122,42,"sub");
            var menu=new ArrayList<>(MODES);
            if(!PracticeMatch.available())menu.removeIf(x->x.mode==11);
            menu.add(new Option("join",0,0));
            for(int k=0;k<menu.size();k++){
                var o=menu.get(k);int x=13+k%2*195,y=137+k/2*29;
                boolean hover=button(g,x,y,190,26,tr(o.id),o.id,false,()->{
                    if(o.mode==0)joining=true;
                    else ArenaRoomClient.send(Action.CREATE,RoomActionPayload.NONE,0,o.mode,o.team);
                });
                if(o.mode!=0){
                    String detail=tr(o.mode==11?"solo":"two");
                    text(g,detail,x+181-font.width(detail),y+9,75,o.mode==11?"amber":hover?"text":"sub");
                }
            }
        }
    }
    private void lobby(GuiGraphics g){
        var player=minecraft.player;if(player==null)return;
        var self=state.seats().stream().filter(x->x.pilot().equals(player.getUUID())).findFirst().orElse(null);
        if(self==null)return;
        boolean host=player.getUUID().equals(state.host()), deck=SourceRoomRoster.deckMode(state.mode());
        int count=state.seats().size();
        text(g,label(state.mode(),self.team()==0)+"   /   "+tr("roster"),13,121,236,"focus");
        if(state.mode()==11){
            String level=tr("difficulty")+"   "+tr(List.of("easy","medium","hard").get(state.aiDifficulty()));
            if(host)button(g,266,116,132,18,level,null,false,()->send(Action.AI_DIFFICULTY,(state.aiDifficulty()+1)%3,0));
            else text(g,level,268,121,130,"amber");
        }else if(self.team()!=0)button(g,266,116,132,18,tr(self.team()==1?"blue":"orange")+"  /  "+tr("team"),null,false,()->send(Action.TEAM,0,3-self.team()));
        bank=Math.min(bank,Math.min(3,self.banks().size()));
        int pages=Math.max(1,(choices.size()+3)/4);
        int selected=bank<self.banks().size()?self.banks().get(bank):-1;
        if(choices.isEmpty())text(g,tr("none"),16,160,380,"danger");
        for(int j=0;j<4 && page*4+j<choices.size();j++){
            var e=choices.get(page*4+j);int x=15+j*97;
            var hit=new Hit(x,137,91,66,()->send(deck?Action.SELECT_BANK:Action.SELECT,e.unitId(),bank));
            clicks.add(hit);boolean pick=e.unitId()==selected;
            String col=pick?"amber":hit.has(mx,my)?"focus":"light";
            box(g,x,137,91,66,col);box(g,x+1,138,89,64,"inset");
            ArenaTheme.portrait(g,e.unitId(),x+21,140,48);
            if(pick)g.fill(x+3,140,x+10,147,theme.color("amber"));
            var n=font.plainSubstrByWidth(name(e),84);
            text(g,n,x+(91-font.width(n))/2,191,84,pick?"amber":"text");
        }
        if(pages>1){
            button(g,14,206,17,16,"<",null,false,()->page=Math.floorMod(page-1,pages));
            text(g,(page+1)+"/"+pages,34,210,45,"sub");button(g,78,206,17,16,">",null,false,()->page=(page+1)%pages);
        }
        if(deck){
            for(int k=0;k<4 && k<=self.banks().size();k++){
                int slot=k;
                button(g,100+k*22,206,21,16,k==self.banks().size()?"+":String.valueOf(k+1),null,k==bank,()->bank=slot);
            }
            if(self.banks().size()>1)button(g,189,206,82,16,tr("clear"),null,false,()->send(Action.REMOVE_LAST_BANK,0,0));
            var ships=SourceTagShipData.profiles().keySet().stream().sorted().toList();
            if(!ships.isEmpty())button(g,274,206,124,16,self.shipId()==0?tr("load"):tr("ship")+" "+self.shipId(),null,self.shipId()==0,
                    ()->send(Action.SELECT_SHIP,ships.get((ships.indexOf(self.shipId())+1)%ships.size()),0));
        }else text(g,tr(state.mode()==11?"flat":"twoTeam"),pages>1?104:14,210,pages>1?290:380,"sub");
        button(g,13,227,91,23,tr("leave"),null,false,()->send(Action.LEAVE,0,0));
        button(g,109,227,145,23,tr("players")+"   "+count+"   "+(expanded?"−":"+"),null,false,()->expanded=!expanded);
        button(g,259,227,139,23,tr(host?"start":self.ready()?"unready":"ready"),null,true,
                ()->send(host?Action.START:Action.READY,self.ready()?0:1,0));
        if(expanded){
            box(g,9,10,394,96,"canvas");
            for(int j=0;j<count;j++){
                var seat=state.seats().get(j);var info=minecraft.getConnection().getPlayerInfo(seat.pilot());
                String name=info==null?seat.pilot().toString().substring(0,6):info.getProfile().getName();
                int x=16+j%2*192,y=16+j/2*14;
                text(g,name,x,y,103,seat.team()==1?"focus":seat.team()==2?"amber":"text");
                text(g,tr(seat.pilot().equals(state.host())?"host":seat.ready()?"ready":"waiting"),x+105,y,80,"sub");
            }
        }
    }
    private void results(GuiGraphics g){
        var id=minecraft.player.getUUID();
        var seat=state.seats().stream().filter(x->x.pilot().equals(id)).findFirst().orElse(null);
        if(seat==null)return;
        boolean personal=state.roomType()==1;
        String title=state.phase()==2?"ongoing":personal?(seat.rank()==1?"win":"loss"):state.winner()==0?"tie":state.winner()==seat.team()?"win":"loss";
        String score=personal?"#"+seat.rank()+"   "+seat.kills()+" / "+seat.deaths():state.stars1()+"   :   "+state.stars2();
        g.pose().pushPose();g.pose().scale(2,2,1);
        g.drawCenteredString(font,tr(title),W/4,67,theme.color("amber"));
        g.drawCenteredString(font,score,W/4,85,theme.color("text"));g.pose().popPose();
        button(g,75,211,128,26,tr("leave"),null,false,()->send(Action.LEAVE,0,0));
        if(state.phase()==3 && state.host().equals(id))button(g,209,211,128,26,tr("replay"),null,true,()->send(Action.REPLAY,0,0));
        else button(g,209,211,128,26,tr("close"),null,true,this::onClose);
    }
    @Override public void render(GuiGraphics g,int x,int y,float partial){
        theme=ArenaTheme.get();clicks.clear();
        scale=Math.min((width-8f)/W,(height-8f)/H);
        if(scale>=1)scale=Math.max(1,(float)Math.floor(scale*2)/2);
        ox=Math.round((width-W*scale)/2);oy=Math.round((height-H*scale)/2);
        mx=(int)Math.floor((x-ox)/scale);my=(int)Math.floor((y-oy)/scale);
        g.fill(0,0,width,height,0xaf020812);
        g.pose().pushPose();g.pose().translate(ox,oy,0);g.pose().scale(scale,scale,1);
        box(g,0,0,W,H,"edge");box(g,1,1,W-2,H-2,"canvas");
        theme.paint(g,"skyport",0,0);theme.paint(g,"wordmark",0,0);
        theme.paint(g,"courier",0,(int)Math.round(Math.sin(net.minecraft.Util.getMillis()*.0026)*2));
        g.fill(3,112,409,114,theme.color("focus"));
        if(state.mode()==0)modes(g);else if(state.phase()==0)lobby(g);else results(g);
        boolean error=state.status()>=1 && state.status()<=8 && state.status()!=7;
        text(g,error?tr("err"+state.status()):openHint()+"ESC  /  "+tr("close"),14,257,373,error?"danger":"sub");
        button(g,385,9,16,16,"x",null,false,this::onClose);
        g.pose().popPose();RenderSystem.disableBlend();
    }
    @Override public boolean mouseClicked(double x,double y,int key){
        if(key!=0 || ArenaRoomClient.waiting())return false;
        for(int j=clicks.size()-1;j>=0;j--){
            Hit h=clicks.get(j);
            if(h.has((int)Math.floor((x-ox)/scale),(int)Math.floor((y-oy)/scale))){h.click.run();return true;}
        }
        return false;
    }
    @Override public boolean mouseScrolled(double x,double y,double dx,double dy){
        int pages=(choices.size()+3)/4;
        if(pages<=1 || dy==0)return false;
        page=Math.floorMod(page+(dy<0?1:-1),pages);
        return true;
    }
    private String openHint(){
        var key=ArenaClient.ROOM_KEY;
        return key.isUnbound()?"":key.getTranslatedKeyMessage().getString()+"  /  "+tr("open")+"     ";
    }
    @Override public boolean keyPressed(int key,int scan,int modifiers){
        if(key==GLFW.GLFW_KEY_ESCAPE && joining){joining=false;return true;}
        return super.keyPressed(key,scan,modifiers);
    }
}
