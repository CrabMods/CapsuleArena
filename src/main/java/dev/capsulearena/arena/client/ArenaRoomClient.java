package dev.capsulearena.arena.client;
import dev.capsulearena.arena.network.RoomActionPayload;
import dev.capsulearena.arena.network.RoomSnapshotPayload;

import dev.capsulearena.client.hud.*;
import dev.capsulearena.client.*;

import net.minecraft.client.Minecraft;
import net.neoforged.neoforge.network.PacketDistributor;
import dev.capsulearena.combat.SourceModelActionCatalog;
import dev.capsulearena.network.*;
import java.util.UUID;

/** Client cache; no client-side spawn or match authority. A delayed response may
 * not open a screen after disconnect, nor regress a newer room revision. */
public final class ArenaRoomClient {
    private static RoomSnapshotPayload current;
    private static dev.capsulearena.arena.network.RoomAssistsPayload assists;
    private static UUID pending;
    private static RoomActionPayload.Action action;
    private static int waiting;
    private static int mutationCooldown;
    private static final int TOO_SOON=8,MAX_RETRIES=5;
    private static RoomActionPayload sent;
    private static int retries;
    private static boolean resend;
    public static void open() {if(pending==null)send(RoomActionPayload.Action.OPEN,RoomActionPayload.NONE,0,0,1);}
    public static void send(RoomActionPayload.Action intent,UUID room,long revision,int value,int team) {
        if(resend && intent==RoomActionPayload.Action.LEAVE)resend=false;
        if(pending!=null || resend || intent!=RoomActionPayload.Action.OPEN && intent!=RoomActionPayload.Action.LEAVE && mutationCooldown>0)return;
        pending=UUID.randomUUID();action=intent;waiting=0;
        if(intent==RoomActionPayload.Action.SELECT || intent==RoomActionPayload.Action.SELECT_BANK) {
            SourceModelActionCatalog.preloadUnit(Integer.toString(value));
        }
        // The server retains a two-tick flood gate. Receiving a fast local
        // acknowledgement must not expose another mutation in the same tick.
        // Pace source controls instead of dropping a valid click at the server.
        if(intent!=RoomActionPayload.Action.OPEN && intent!=RoomActionPayload.Action.LEAVE)mutationCooldown=3;
        sent=new RoomActionPayload(pending,room,revision,intent,value,team);retries=0;
        PacketDistributor.sendToServer(sent);
    }
    public static boolean waiting() {return pending!=null || mutationCooldown>0 || resend;}
    public static RoomSnapshotPayload current() {return current;}
    public static void receiveAssists(dev.capsulearena.arena.network.RoomAssistsPayload p) {assists=p;}
    /** The pilot's assists in this room's finished round, or null when the server does not count them. */
    static Integer assists(UUID room,UUID pilot) {return assists==null || !assists.room().equals(room)?null:assists.assists().get(pilot);}
    public static void receive(RoomSnapshotPayload p) {
        var mc=Minecraft.getInstance();if(mc.player==null || mc.level==null)return;
        boolean reply=pending!=null && pending.equals(p.request());
        boolean inspect=reply && action==RoomActionPayload.Action.OPEN;
        boolean update=p.request().equals(RoomActionPayload.NONE) && current!=null && p.room().equals(current.room());
        if(!reply && !update)return;
        if(reply && p.status()==TOO_SOON && sent!=null && retries<MAX_RETRIES) {
            // A slow server tick can still be inside its quiet window after ours has passed. The input
            // was valid, so repeat it instead of losing it.
            pending=null;resend=true;mutationCooldown=3;
            return;
        }
        if(current!=null && p.room().equals(current.room()) && p.revision()<current.revision()) {
            if(reply)pending=null;return;
        }
        if(p.status()==0 && p.phase()==0) {
            for(var seat:p.seats()) if(seat.pilot().equals(mc.player.getUUID()))
                for(int unit:seat.banks()) SourceModelActionCatalog.preloadUnit(Integer.toString(unit));
        }
        if(update && current.view().sameCanvas(p.view())) {
            // Refresh authoritative cached values without replacing the user's
            // current panel/input state. Explicit replies still open/rebind.
            current=p;return;
        }
        if(reply){
            // Packet transit/render catch-up may consume all client ticks
            // BEFORE acknowledgement. Start the quiet window at the server
            // reply, not at send, to cross its post-mutation tick boundary.
            if(action!=RoomActionPayload.Action.OPEN && action!=RoomActionPayload.Action.LEAVE)mutationCooldown=3;
            pending=null;action=null;
        }current=p;
        if (!ArenaTheme.legacy()) {
            if(p.phase()==4 || p.status()==7 || p.phase()==2 && !inspect) {
                if(mc.screen instanceof SkyportScreen)mc.setScreen(null);
                return;
            }
            if(mc.screen instanceof SkyportScreen screen)screen.refresh(p);
            else if(mc.screen==null && (reply || p.phase()==3))mc.setScreen(new SkyportScreen(p));
            return;
        }
        if(p.phase()==4 || p.status()==7) {if(mc.screen instanceof ArenaRoomScreen || mc.screen instanceof ArenaRoomCatalogScreen || mc.screen instanceof ArenaRoomShipScreen)mc.setScreen(null);return;}
        // Opening the room during a match shows it, so the player can check the seats or leave.
        boolean watching=inspect || mc.screen instanceof ArenaRoomScreen open && open.snapshot().phase()==2;
        if(p.phase()==2 && !watching) {if(mc.screen instanceof ArenaRoomScreen || mc.screen instanceof ArenaRoomCatalogScreen || mc.screen instanceof ArenaRoomShipScreen)mc.setScreen(null);return;}
        if((mc.screen instanceof ArenaRoomCatalogScreen || mc.screen instanceof ArenaRoomShipScreen) && !reply)return;
        boolean allowed=mc.screen==null || mc.screen instanceof ArenaRoomScreen || mc.screen instanceof ArenaRoomSetupScreen || mc.screen instanceof ArenaRoomCatalogScreen || mc.screen instanceof ArenaRoomShipScreen;
        if(allowed && (reply || p.phase()==3 || mc.screen instanceof ArenaRoomScreen)) {
            if(p.room().equals(RoomActionPayload.NONE))mc.setScreen(new ArenaRoomSetupScreen(p));
            else mc.setScreen(new ArenaRoomScreen(p));
        }
    }
    public static void tick() {
        if(mutationCooldown>0)mutationCooldown--;
        if(resend && mutationCooldown==0) {
            resend=false;retries++;waiting=0;pending=UUID.randomUUID();mutationCooldown=3;
            sent=new RoomActionPayload(pending,sent.room(),sent.revision(),sent.action(),sent.value(),sent.team());
            PacketDistributor.sendToServer(sent);
        }
        if(pending!=null && ++waiting>100){pending=null;action=null;}
    }
    public static void reset() {current=null;assists=null;pending=null;action=null;sent=null;resend=false;waiting=mutationCooldown=retries=0;}
    private ArenaRoomClient() {}
}
