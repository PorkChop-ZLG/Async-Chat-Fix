import com.sun.net.httpserver.HttpServer;
import java.net.*;
import java.util.*;
import com.mojang.authlib.yggdrasil.YggdrasilUserApiService;
import com.mojang.authlib.Environment;
import net.minecraft.client.gui.screens.social.PlayerSocialManager;
public class ChatGate {
 static volatile boolean fail=true;
 static volatile int count;
 static void check(String phase,Runnable r) {
  var start=System.nanoTime(); int before=count;
  r.run();
  System.out.printf("%s %.1f ms, requests %d%n",phase,(System.nanoTime()-start)/1e6,count-before);
 }
 public static void main(String[] args)throws Exception {
  var srv=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
  srv.createContext("/privacy/blocklist", exchange -> {
   try(exchange){
    count++; System.out.println("GET " + exchange.getRequestURI().getPath()+" -> "+(fail?"401":"200"));
    try{Thread.sleep(900);}catch(InterruptedException ignored){}
    byte[] data=(fail?"{}":"{\"blockedProfiles\":[]}").getBytes();
    exchange.sendResponseHeaders(fail?401:200,data.length);
    exchange.getResponseBody().write(data);
   }
  });
  srv.start();
  try {
   String base="http://127.0.0.1:"+srv.getAddress().getPort();
   Environment env=new Environment(base,base,"LOCAL_TEST");
   var service=new YggdrasilUserApiService("local-test",Proxy.NO_PROXY,env);
   var a=UUID.randomUUID(); var b=UUID.randomUUID(); var nil=new UUID(0,0);
   var social=new PlayerSocialManager(null,service);
   check("pre-connect",()->social.shouldHideMessageFrom(a));
   social.startOnlineMode();
   check("join-background-refresh",()->social.shouldHideMessageFrom(nil));
   check("immediate-player",()->social.shouldHideMessageFrom(a));
   if(count!=1)throw new AssertionError(count);
   check("system-NIL-early",()->social.shouldHideMessageFrom(nil));
   Thread.sleep(120100);
   var caller=Thread.currentThread();
   var sampler=new Thread(()->{try{Thread.sleep(450);}catch(InterruptedException e){}for(var sf:caller.getStackTrace()) if(sf.getClassName().contains("mojang")||sf.getClassName().contains("minecraft")||sf.getClassName().contains("ChatGate"))System.out.println(sf);}); sampler.start();
   check("system-NIL",()->social.shouldHideMessageFrom(nil));
   check("first-player",()->social.shouldHideMessageFrom(a));
   check("next-player",()->social.shouldHideMessageFrom(b));
   sampler.join();
   if(count!=2)throw new AssertionError(count);
   fail=false;
   var ok=new YggdrasilUserApiService("local-test",Proxy.NO_PROXY,env);
   check("initial-success",ok::refreshBlockList);
   check("cached-players-1000",()->{for(int i=0;i<1000;i++) ok.isBlockedPlayer(b);});
  }finally{srv.stop(0);net.minecraft.Util.shutdownExecutors();}
 }
}
