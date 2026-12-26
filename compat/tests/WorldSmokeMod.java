package dev.legacycore.test;
import dev.legacycore.api.*;
import java.lang.reflect.*;
/** Local-only integration probe. Never package with the production loader. */
public final class WorldSmokeMod implements Mod {
    private int frames,worldFrames,menuFrames;
    private boolean started,done,paused,saved,lanStarted;
    private volatile boolean unloaded;
    private final boolean benchmark=Boolean.getBoolean("legacycore.test.benchmark");
    private final long warmupNanos=Long.getLong("legacycore.test.warmupSeconds",5L)*1_000_000_000L;
    private final long measureNanos=Long.getLong("legacycore.test.measureSeconds",8L)*1_000_000_000L;
    private long readyAt,measureStart;
    private long[] samples=new long[131072];
    private int sampleCount;
    private boolean measured;
    private Object savedServer;
    private boolean guardChecked;

    private void verifyShutdownGuard(ModContext ctx)throws ReflectiveOperationException {
        if(savedServer==null)throw new IllegalStateException("No integrated server retained for guard probe");
        Class<?> base=savedServer.getClass().getSuperclass();
        Field thread=base.getDeclaredField("aa"),pending=base.getDeclaredField("j");
        thread.setAccessible(true);pending.setAccessible(true);
        Thread worker=(Thread)thread.get(savedServer);
        if(worker.isAlive())return;
        @SuppressWarnings("unchecked") java.util.Queue<java.util.concurrent.FutureTask<?>> queue=(java.util.Queue<java.util.concurrent.FutureTask<?>>)pending.get(savedServer);
        java.util.concurrent.FutureTask<?> stranded=new java.util.concurrent.FutureTask<Object>(()->{throw new AssertionError("Dead server executed probe task");});
        synchronized(queue){queue.add(stranded);}
        Object result=Class.forName("dev.legacycore.bootstrap.IntegratedShutdownGuard").getMethod("await",java.util.concurrent.Future.class,Object.class).invoke(null,stranded,savedServer);
        if(result==stranded||!stranded.isCancelled()||queue.contains(stranded)||!((java.util.concurrent.Future<?>)result).isDone())throw new IllegalStateException("Real terminated-server queue guard failed");
        guardChecked=true;ctx.logger().info("PASS: real terminated integrated-server queue guard");
    }

    private boolean benchmarkFrame(FrameEvent event,ModContext ctx) throws java.io.IOException {
        long now=System.nanoTime();
        if(readyAt==0){readyAt=now;ctx.logger().info("BENCHMARK: warmup started");}
        if(now-readyAt<warmupNanos)return false;
        if(measureStart==0){measureStart=now;ctx.logger().info("BENCHMARK: measurement started");return false;}
        if(sampleCount==samples.length)samples=java.util.Arrays.copyOf(samples,samples.length*2);
        samples[sampleCount++]=event.intervalNanos();
        if(now-measureStart<measureNanos)return false;
        try(java.io.BufferedWriter writer=java.nio.file.Files.newBufferedWriter(java.nio.file.Paths.get("frame-intervals-ns.csv"),java.nio.charset.StandardCharsets.UTF_8)){
            writer.write("interval_ns\n");
            for(int i=0;i<sampleCount;i++){writer.write(Long.toString(samples[i]));writer.newLine();}
        }
        ctx.logger().info("BENCHMARK: measurement complete ("+sampleCount+" intervals)");
        measured=true;return true;
    }
    @Override public void initialize(ModContext ctx){ctx.events().subscribe(FrameEvent.class,event->{
        if(done)return;
        try{
            Class<?> mc=Class.forName("ave");Object client=mc.getMethod("A").invoke(null);
            if(!started&&++frames>=20){started=true;Class<?> settings=Class.forName("adp"),mode=Class.forName("adp$a"),type=Class.forName("adr");Object creative=mode.getMethod("a",int.class).invoke(null,1),flat=type.getMethod("a",String.class).invoke(null,"flat");Object config=settings.getConstructor(long.class,mode,boolean.class,boolean.class,type).newInstance(42L,creative,true,false,flat);ctx.logger().info("WORLD SMOKE: starting isolated local test world");mc.getMethod("a",String.class,String.class,settings).invoke(client,"LegacyCoreSmoke","LegacyCoreSmoke",config);}
            if(started&&!paused&&mc.getField("f").get(client)!=null&&mc.getField("h").get(client)!=null){
                ++worldFrames;
                if(benchmark&&!measured&&!benchmarkFrame(event,ctx))return;
                if(Boolean.getBoolean("legacycore.test.lan")&&!lanStarted&&worldFrames>=240){
                    Class<?> mode=Class.forName("adp$a");Object creative=mode.getMethod("a",int.class).invoke(null,1);
                    Object server=mc.getMethod("G").invoke(client);
                    Object port=server.getClass().getMethod("a",mode,boolean.class).invoke(server,creative,false);
                    if(port==null)throw new IllegalStateException("Could not start LAN test server");
                    lanStarted=true;ctx.logger().info("WORLD SMOKE: temporary LAN world started");
                }
            }
            if(started&&!paused&&(benchmark?measured:worldFrames>=(lanStarted?1200:240))){
                paused=true;ctx.logger().info("PASS: 240 frames in a local test world");mc.getMethod("p").invoke(client);
            }
            if(paused&&!saved&&++menuFrames>=(benchmark?30:120)){
                saved=true;menuFrames=0;Class<?> pause=Class.forName("axp"),button=Class.forName("avs");
                Object screen=mc.getField("m").get(client);
                if(!pause.isInstance(screen))throw new IllegalStateException("Expected pause menu");
                Method action=pause.getDeclaredMethod("a",button);action.setAccessible(true);
                ctx.logger().info("WORLD SMOKE: Save and Quit");
                if(Boolean.getBoolean("legacycore.test.shutdownGuard"))savedServer=mc.getMethod("G").invoke(client);
                Thread watchdog=new Thread(()->{
                    try{Thread.sleep(5000);}catch(InterruptedException ignored){return;}
                    if(unloaded)return;
                    ctx.logger().warning("WORLD SMOKE: world unload still blocked after 5 seconds");
                    Thread.getAllStackTraces().forEach((thread,stack)->{
                        StringBuilder dump=new StringBuilder("THREAD ").append(thread.getName()).append(" ").append(thread.getState());
                        for(StackTraceElement element:stack)dump.append("\n  at ").append(element);
                        ctx.logger().warning(dump.toString());
                    });
                },"World save watchdog");watchdog.setDaemon(true);watchdog.start();
                action.invoke(screen,button.getConstructor(int.class,int.class,int.class,String.class).newInstance(1,0,0,"Save and Quit"));
                if(mc.getField("f").get(client)!=null)throw new IllegalStateException("World still loaded");
                unloaded=true;ctx.logger().info("WORLD SMOKE: world unload completed");
            }
            if(saved&&Boolean.getBoolean("legacycore.test.shutdownGuard")&&!guardChecked)verifyShutdownGuard(ctx);
            if(saved&&++menuFrames>=(benchmark?30:240)){if(Boolean.getBoolean("legacycore.test.shutdownGuard")&&!guardChecked)throw new IllegalStateException("Server did not terminate for guard probe");done=true;ctx.logger().info("PASS: saved world and rendered main menu");mc.getMethod("m").invoke(client);}
        }catch(ReflectiveOperationException | java.io.IOException e){done=true;throw new IllegalStateException("World smoke failed",e);}
    });}
}




