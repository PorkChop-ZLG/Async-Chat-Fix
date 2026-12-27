package probe;

import java.lang.instrument.*;
import java.security.ProtectionDomain;
import java.util.*;
import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;
import org.spongepowered.asm.launch.MixinBootstrap;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.transformer.IMixinTransformer;
import org.spongepowered.asm.service.MixinService;
import static org.objectweb.asm.Opcodes.*;

/** Loads the mod's real Sponge Mixin config. Stub only GUI/connection boundaries. */
public final class Harness implements ClassFileTransformer {
    private static IMixinTransformer mixin;
    public static void premain(String arg, Instrumentation inst) throws Exception {
        if(Boolean.getBoolean("fixed")){
            MixinBootstrap.init();
            var advance=MixinEnvironment.class.getDeclaredMethod("gotoPhase",MixinEnvironment.Phase.class);
            advance.setAccessible(true);
            advance.invoke(null,MixinEnvironment.Phase.DEFAULT);
            MixinEnvironment.getDefaultEnvironment().setSide(MixinEnvironment.Side.CLIENT);
            mixin=((TestHost)MixinService.getService()).factory().createTransformer();
            Mixins.addConfiguration("async_chat_fix.mixins.json");
        }
        inst.addTransformer(new Harness());
    }
    @Override public byte[] transform(ClassLoader loader,String name,Class<?> ignored,ProtectionDomain pd,byte[] data){
        if(name==null || !name.startsWith("net/minecraft/")) return null;
        try {
            String cls=name.replace('/','.');
            if(mixin!=null) data=mixin.transformClassBytes(cls,cls,data);
            if(!name.startsWith("net/minecraft/client/")&&!name.startsWith("net/minecraft/network/chat/")) return data;
            switch(name) {
                case "net/minecraft/network/chat/HoverEvent$TypedHoverEvent","net/minecraft/network/chat/HoverEvent$Action","net/minecraft/network/chat/HoverEvent","net/minecraft/network/chat/ChatType","net/minecraft/network/chat/ChatTypeDecoration","net/minecraft/network/chat/ChatType$Bound","net/minecraft/client/Minecraft", "net/minecraft/client/Options",
                     "net/minecraft/client/multiplayer/ClientPacketListener",
                     "net/minecraft/client/multiplayer/chat/ChatListener" -> {}
                default -> {return data;}
            }
            ClassNode node=new ClassNode();
            new ClassReader(data).accept(node,0);
            for(MethodNode method:node.methods){
                if(method.name.equals("<clinit>")&&!name.endsWith("ChatListener")){
                    replace(method,new InsnNode(RETURN));
                }
                if(name.endsWith("/Minecraft")&&method.name.equals("getConnection")){
                    replace(method,new FieldInsnNode(GETSTATIC,"probe/Run","connection","Lnet/minecraft/client/multiplayer/ClientPacketListener;"),new InsnNode(ARETURN));
                }
                if(name.endsWith("/ClientPacketListener")&&method.name.equals("markMessageAsProcessed")){
                    replace(method,new VarInsnNode(ALOAD,1),new VarInsnNode(ILOAD,2),new MethodInsnNode(INVOKESTATIC,"probe/Run","processed","(Lnet/minecraft/network/chat/PlayerChatMessage;Z)V",false),new InsnNode(RETURN));
                }
                if(name.endsWith("/ChatListener")){
                    for(AbstractInsnNode ins:method.instructions) if(ins instanceof MethodInsnNode call && (call.name.equals("onClientPlayerChat")||call.name.equals("onClientSystemChat"))){
                        call.owner="probe/Run"; // record and cancel exactly as a NeoForge event listener could
                    }
                }
            }
            ClassWriter writer=new ClassWriter(ClassWriter.COMPUTE_MAXS);
            node.accept(writer);
            return writer.toByteArray();
        } catch(Throwable e){
            e.printStackTrace();
            Runtime.getRuntime().halt(3);
            return null;
        }
    }
    private static void replace(MethodNode method,AbstractInsnNode... body){
        method.instructions.clear();
        method.tryCatchBlocks.clear();
        if(method.localVariables!=null)method.localVariables.clear();
        for(AbstractInsnNode ins:body)method.instructions.add(ins);
    }
}





