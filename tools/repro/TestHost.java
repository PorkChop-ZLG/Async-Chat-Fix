package probe;

import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.launch.platform.container.*;
import org.spongepowered.asm.mixin.MixinEnvironment;
import org.spongepowered.asm.mixin.transformer.IMixinTransformerFactory;
import org.spongepowered.asm.service.*;
import org.spongepowered.asm.logging.*;
import java.io.*;
import java.net.URL;
import java.util.*;

/** Minimal Mixin host for one isolated test JVM, never part of the mod. */
public final class TestHost extends MixinServiceAbstract implements IClassProvider,
        IClassBytecodeProvider, IMixinAuditTrail, IGlobalPropertyService {
    static final ClassLoader LOADER = TestHost.class.getClassLoader();
    public String getName(){ return "headless-test"; }
    public MixinEnvironment.Phase getInitialPhase(){ return MixinEnvironment.Phase.PREINIT; }
    public boolean isValid(){ return true; }
    public IClassProvider getClassProvider(){ return this; }
    public IClassBytecodeProvider getBytecodeProvider(){ return this; }
    public IClassTracker getClassTracker(){ return null; }
    public ITransformerProvider getTransformerProvider(){ return null; }
    public IMixinAuditTrail getAuditTrail(){ return this; }
    public Collection<String> getPlatformAgents(){ return List.of(); }
    public IContainerHandle getPrimaryContainer(){ return new ContainerHandleVirtual(getName()); }
    public InputStream getResourceAsStream(String name){ return LOADER.getResourceAsStream(name); }
    public URL[] getClassPath(){ return new URL[0]; }
    public Class<?> findClass(String n) throws ClassNotFoundException { return findClass(n,false); }
    public Class<?> findClass(String n,boolean init) throws ClassNotFoundException { return Class.forName(n,init,LOADER); }
    public Class<?> findAgentClass(String n,boolean init) throws ClassNotFoundException { return findClass(n,init); }
    public ClassNode getClassNode(String n) throws ClassNotFoundException,IOException { return getClassNode(n,true); }
    public ClassNode getClassNode(String n,boolean run) throws ClassNotFoundException,IOException { return getClassNode(n,run,0); }
    public ClassNode getClassNode(String n,boolean run,int flags) throws ClassNotFoundException,IOException {
        try(InputStream in=getResourceAsStream(n.replace('.','/')+".class")){
            if(in==null) throw new ClassNotFoundException(n);
            ClassNode node=new ClassNode();
            new ClassReader(in).accept(node,flags);
            return node;
        }
    }
    IMixinTransformerFactory factory(){ return getInternal(IMixinTransformerFactory.class); }
    protected ILogger createLogger(String name){ return new LoggerAdapterConsole(name); }
    public void onApply(String cls,String mixin){ System.out.println("Mixin "+mixin+" -> "+cls); }
    public void onPostProcess(String name){}
    public void onGenerate(String name,String generator){}

    private record Key(String name) implements IPropertyKey {}
    private static final Map<IPropertyKey,Object> PROPERTIES=new HashMap<>();
    public IPropertyKey resolveKey(String n){ return new Key(n); }
    public void setProperty(IPropertyKey k,Object v){ PROPERTIES.put(k,v); }
    @SuppressWarnings("unchecked")
    public <T> T getProperty(IPropertyKey k,T fallback){ return (T)PROPERTIES.getOrDefault(k,fallback); }
    public <T> T getProperty(IPropertyKey k){ return getProperty(k,null); }
    public String getPropertyString(IPropertyKey k,String fallback){ return Objects.toString(PROPERTIES.get(k),fallback); }
}

