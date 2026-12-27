package probe;

import com.sun.net.httpserver.HttpServer;
import com.mojang.authlib.Environment;
import com.mojang.authlib.GameProfile;
import com.mojang.authlib.minecraft.UserApiService;
import com.mojang.authlib.yggdrasil.YggdrasilUserApiService;
import java.lang.reflect.Field;
import java.net.*;
import java.util.*;
import java.util.concurrent.*;
import net.minecraft.client.*;
import net.minecraft.client.gui.screens.social.PlayerSocialManager;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.chat.ChatListener;
import net.minecraft.network.chat.*;
import net.minecraft.core.Holder;
import net.minecraft.world.entity.player.ChatVisiblity;
import sun.misc.Unsafe;

public final class Run {
    static final boolean FIXED=Boolean.getBoolean("fixed");
    static final boolean FULL=Boolean.getBoolean("full");
    static final Thread MAIN=Thread.currentThread();
    static final UUID A=UUID.randomUUID(), B=UUID.randomUUID();
    static final List<String> events=new ArrayList<>(),processed=new ArrayList<>();
    static volatile int count;
    static volatile boolean fail=true;
    static ChatListener listener;
    static ChatType.Bound type;
    public static ClientPacketListener connection;
    static Unsafe unsafe;
    static <T> T blank(Class<T> cls) throws Exception {
        return cls.cast(unsafe.allocateInstance(cls));
    }
    static void set(Object obj,String name,Object value) throws Exception {
        Field f=obj.getClass().getDeclaredField(name);
        f.setAccessible(true); f.set(obj,value);
    }
    static OptionInstance<?> option(Object value) throws Exception {
        var o=blank(OptionInstance.class);
        set(o,"value",value); return o;
    }
    static final List<String> systems=new ArrayList<>();
    public static Component onClientSystemChat(Component msg,boolean overlay){
        systems.add(msg.getString());
        return null;
    }
    public static Component onClientPlayerChat(ChatType.Bound t,Component c,PlayerChatMessage msg,UUID sender){
        check(Thread.currentThread()==MAIN,"event off thread");
        events.add(msg.signedContent());
        return null;
    }
    public static void processed(PlayerChatMessage msg,boolean shown){
        check(Thread.currentThread()==MAIN&&!shown,"invalid ack");
        processed.add(msg.signedContent());
    }
    static void check(boolean ok,String msg){
        if(!ok) throw new AssertionError(msg);
    }
    static long send(UUID who,String label) {
        var chat=PlayerChatMessage.unsigned(who,label);
        var profile=new GameProfile(who,"local");
        long start=System.nanoTime();
        listener.handlePlayerChatMessage(chat,profile,type);
        long cost=System.nanoTime()-start;
        System.out.printf("receive %s %.3fms%n",label,cost/1e6);
        return cost;
    }
    static void extensions(PlayerSocialManager social) throws Exception {
        social.showPlayer(B);
        set(social,"discoveredNamesToUUID",Map.of("alpha",A,"beta",B));
        listener.handleSystemMessage(Component.literal("<alpha> blocked"),false);
        listener.handleSystemMessage(Component.literal("<beta> accepted"),false);
        listener.handleSystemMessage(Component.literal("<beta> old"),true);
        listener.handleSystemMessage(Component.literal("new"),true);
        check(systems.equals(List.of("new")),"NIL message was delayed");
        for(int i=0;i<30;i++){listener.tick();Thread.sleep(10);}
        check(systems.equals(List.of("new","<beta> accepted")),"system filtering or supersession "+systems);

        processed.clear();events.clear();
        send(B,"clear");
        listener.clearQueue();
        send(B,"after-clear");
        drain(2);
        check(events.equals(List.of("after-clear")),"F3+D");
        listener.setMessageDelay(6);
        set(listener,"previousMessageTime",net.minecraft.Util.getMillis());
        send(B,"delayed1");
        send(B,"delayed2");
        for(int i=0;i<30;i++){listener.tick();Thread.sleep(10);}
        check(listener.queueSize()==2,"delayed queue count "+listener.queueSize());
        listener.acceptNextDelayedMessage();
        listener.setMessageDelay(0);
        check(events.equals(List.of("after-clear","delayed1","delayed2")),"delay handling "+events);

        processed.clear();events.clear();
        var message=PlayerChatMessage.unsigned(B,"revoked");
        var signature=new MessageSignature(new byte[256]);
        var revocable=new PlayerChatMessage(message.link(),signature,message.signedBody(),null,message.filterMask());
        listener.handlePlayerChatMessage(revocable,new GameProfile(B,"local"),type);
        check(listener.removeFromDelayedMessageQueue(signature),"pending revocation missed");
        send(B,"after-delete");drain(2);
        check(events.equals(List.of("after-delete")),"revocation");

        processed.clear();events.clear();
        var profile=new GameProfile(B,"local");
        for(int i=0;i<257;i++)listener.handlePlayerChatMessage(PlayerChatMessage.unsigned(B,"n"+i),profile,type);
        int ticks=0,peak=0;
        while(processed.size()<257&&ticks++<100){
            int before=processed.size();
            listener.tick();
            peak=Math.max(peak,processed.size()-before);
            Thread.sleep(10);
        }
        check(processed.size()==257&&events.equals(processed.subList(1,257)),"queue overflow");
        for(int i=0;i<257;i++)check(processed.get(i).equals("n"+i),"wrong order");
        System.out.printf("PASS system, F3+D, delay, revocation, 257 queued (ticks=%d, maxCallbacksPerTick=%d)%n",ticks,peak);

        processed.clear();events.clear();
        send(B,"hide-in-flight");
        social.hidePlayer(B);
        drain(1);
        send(B,"show-in-flight");
        social.showPlayer(B);
        drain(2);
        var opts=Minecraft.getInstance().options;
        set(opts,"onlyShowSecureChat",option(true));
        send(B,"insecure");
        set(opts,"onlyShowSecureChat",option(false));
        listener.handlePlayerChatMessage(PlayerChatMessage.unsigned(B,"filtered").filter(FilterMask.FULLY_FILTERED),profile,type);
        var partial=new FilterMask(7);
        partial.setFiltered(1);
        listener.handlePlayerChatMessage(PlayerChatMessage.unsigned(B,"partial").filter(partial),profile,type);
        drain(5);
        check(events.equals(List.of("show-in-flight","partial")),"filtering "+events);
        listener.handleChatMessageError(A,type);
        for(int i=0;i<20;i++){listener.tick();Thread.sleep(10);}
        check(processed.size()==5,"validation error changed tracking");
        System.out.println("PASS hide/show while pending, secure only, full/partial filter, blocked validation error");

        processed.clear();events.clear();
        long started=System.nanoTime();
        for(int i=0;i<256;i++){
            UUID id=new UUID(5,i);
            listener.handlePlayerChatMessage(PlayerChatMessage.unsigned(id,"p"+i),new GameProfile(id,"fixture"),type);
        }
        drain(256);
        for(int i=0;i<256;i++)check(events.get(i).equals("p"+i),"sender order");
        System.out.printf("PASS 256 senders in %.3fms%n",(System.nanoTime()-started)/1e6);
    }
    static void drain(int n) throws Exception {
        int ticks=0;
        long start=System.nanoTime(),max=0;
        while(processed.size()<n){
            check(System.nanoTime()-start<5_000_000_000L,"timeout "+processed+" events="+events);
            long before=System.nanoTime();
            listener.tick();
            max=Math.max(max,System.nanoTime()-before);
            ticks++;Thread.sleep(10);
        }
        System.out.printf("callbacks=%s events=%s ticks=%d longestTick=%.3fms elapsed=%.3fms%n",processed,events,ticks,max/1e6,(System.nanoTime()-start)/1e6);
        check(max<300_000_000L,"query blocked a tick");
    }
    public static void main(String[] args)throws Exception {
        var field=Unsafe.class.getDeclaredField("theUnsafe"); field.setAccessible(true); unsafe=(Unsafe)field.get(null);
        for(String name:List.of("SocialInteractionsScreen","SocialInteractionsPlayerList","PlayerEntry")){
            Class.forName("net.minecraft.client.gui.screens.social."+name,false,Run.class.getClassLoader());
        }
        Minecraft mc=blank(Minecraft.class);
        set(mc,"instance",mc);set(mc,"gameThread",MAIN);
        Options opts=blank(Options.class);
        set(opts,"chatVisibility",option(ChatVisiblity.FULL));
        set(opts,"onlyShowSecureChat",option(false));
        set(opts,"hideMatchedNames",option(true));
        var key=blank(KeyMapping.class);set(key,"name","key.chat");set(opts,"keyChat",key); set(mc,"options",opts);
        set(mc,"allowsChat",true);
        set(mc,"userPropertiesFuture",CompletableFuture.completedFuture(UserApiService.OFFLINE_PROPERTIES));
        connection=blank(ClientPacketListener.class);
        listener=new ChatListener(mc); set(mc,"chatListener",listener);
        var deco=ChatTypeDecoration.withSender("chat.type.text");
        type=new ChatType.Bound(Holder.direct(new ChatType(deco,deco)), Component.literal("local"),Optional.empty());
        var srv=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
        srv.createContext("/privacy/blocklist", exchange -> {
            try(exchange){
                count++;
                try{Thread.sleep(450);}catch(InterruptedException ignored){}
                Thread.getAllStackTraces().forEach((thread,stack)->{
                    if(Arrays.stream(stack).anyMatch(f->f.getMethodName().equals("forceFetchBlockList"))){
                        System.out.println("request #"+count+" thread="+thread.getName());
                        for(var f:stack)if(f.getClassName().startsWith("net.minecraft")||f.getClassName().startsWith("com.mojang")||f.getClassName().startsWith("com.zonlong"))System.out.println(f);
                    }
                });
                try{Thread.sleep(450);}catch(InterruptedException ignored){}
                byte[] response=(fail?"{}":"{\"blockedProfiles\":[\""+A+"\"]}").getBytes();
                exchange.sendResponseHeaders(fail?401:200,response.length);
                exchange.getResponseBody().write(response);
            }
        });
        srv.start();
        try{
            String base="http://127.0.0.1:"+srv.getAddress().getPort();
            var env=new Environment(base,base,"LOCAL");
            var service=new YggdrasilUserApiService("local-test",Proxy.NO_PROXY,env);
            var social=new PlayerSocialManager(mc,service);set(mc,"playerSocialManager",social);
            // The game loads language resources before connecting. Match that order
            // so the signed chat trust check does not time the entire language bootstrap.
            net.minecraft.locale.Language.getInstance();
            send(A,"warmup");drain(1);events.clear();processed.clear();
            social.startOnlineMode();
            long first=send(A,"prefetch");
            drain(1);
            check((first<300_000_000L)==FIXED,"prefetch timing");
            check(count==1,"preload count");
            send(B,"cooldown");drain(2);
            check(count==1,"cooldown");
            if(FULL){
                Thread.sleep(120100);
                long retry=send(A,"retry");
                send(B,"next");
                drain(4);
                check((retry<300_000_000L)==FIXED,"retry timing");
                check(count==2,"retry count");
            }
            check(processed.equals(events),"incorrect filtering");
            social.stopOnlineMode();
            processed.clear();events.clear();
            fail=false;
            var ok=new YggdrasilUserApiService("local-test",Proxy.NO_PROXY,env);
            social=new PlayerSocialManager(mc,ok); set(mc,"playerSocialManager",social);
            social.startOnlineMode();
            send(A,"blocked");
            send(B,"allowed");
            drain(2);
            check(events.equals(List.of("allowed")),"blocked message visible");
            social.hidePlayer(B);
            send(B,"hidden");drain(3);
            check(events.equals(List.of("allowed")),"hidden message visible");
            if(FIXED)extensions(social);
            social.stopOnlineMode();
            System.out.println("PASS fixed="+FIXED+" full="+FULL);
        }finally{srv.stop(0);net.minecraft.Util.shutdownExecutors();}
    }
}



