package dev.legacycore.bootstrap;

import java.io.InputStream;
import java.lang.reflect.Field;
import java.util.Queue;
import java.util.concurrent.*;
import java.util.function.BooleanSupplier;
import java.util.logging.Logger;

/** Keep vanilla's wait unless the exact queued logout task is stranded after server termination. */
public final class IntegratedShutdownGuard {
    private static final Logger LOG=Logger.getLogger("LegacyCore.IntegratedShutdown");
    private static final String SERVER_HASH="63b4c32e947e2f83ea6db33ab685518603350455ee598a4efff180fc43045283";
    private IntegratedShutdownGuard(){}

    public static Future<?> await(Future<?> future,Object server){
        if(future.isDone()||server==null||!server.getClass().getName().equals("bpo"))return future;
        Class<?> base=server.getClass().getSuperclass();
        if(!base.getName().equals("net.minecraft.server.MinecraftServer"))return future;
        try(InputStream in=base.getResourceAsStream("/net/minecraft/server/MinecraftServer.class")){
            if(in==null||!VanillaFingerprint.matches(in.readAllBytes(),SERVER_HASH))return future;
            Field thread=base.getDeclaredField("aa"),stopped=base.getDeclaredField("x"),tasks=base.getDeclaredField("j");
            if(thread.getType()!=Thread.class||stopped.getType()!=boolean.class||tasks.getType()!=Queue.class||
                    !thread.trySetAccessible()||!stopped.trySetAccessible()||!tasks.trySetAccessible())return future;
            Thread worker=(Thread)thread.get(server);
            Queue<?> queue=(Queue<?>)tasks.get(server);
            return awaitQueued(future,worker,queue,()->{
                try{return stopped.getBoolean(server);}catch(IllegalAccessException failure){return false;}
            });
        }catch(Exception failure){LOG.warning("Integrated shutdown guard unavailable: "+failure);return future;}
    }

    static Future<?> awaitQueued(Future<?> future,Thread worker,Queue<?> queue,BooleanSupplier stopped){
        if(worker==null||queue==null||worker==Thread.currentThread()||worker.getState()==Thread.State.NEW)return future;
        boolean interrupted=false;
        try {
            while(!future.isDone()){
                if(worker.getState()==Thread.State.TERMINATED&&!worker.isAlive()){
                    // A terminated thread cannot drain its queue. Leave other tasks and all saves untouched.
                    synchronized(queue){
                        if(!future.isDone()&&stopped.getAsBoolean()&&queue.remove(future)&&future.cancel(false)){
                            LOG.warning("Retired stranded integrated-server logout task after server termination");
                            return CompletableFuture.completedFuture(null);
                        }
                    }
                    return future; // unexpected state: do not infer completion
                }
                try{future.get(50,TimeUnit.MILLISECONDS);return future;}
                catch(TimeoutException retry){/* Recheck worker state; never impose a live-server timeout. */}
                catch(InterruptedException retry){interrupted=true;}
                catch(ExecutionException|CancellationException complete){return future;}
            }
            return future;
        }finally{if(interrupted)Thread.currentThread().interrupt();}
    }
}
