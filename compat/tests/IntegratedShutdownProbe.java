package dev.legacycore.bootstrap;

import java.util.ArrayDeque;
import java.util.concurrent.*;

/** Deterministic tests of the exact queue/thread boundary, independent of graphics. */
public final class IntegratedShutdownProbe {
    private static void check(boolean value,String message){if(!value)throw new AssertionError(message);}
    public static void main(String[] args)throws Exception{
        Thread dead=new Thread(()->{});dead.start();dead.join();
        var queue=new ArrayDeque<Future<?>>();
        var stranded=new FutureTask<>(()->{throw new AssertionError("stranded task ran");});
        var unrelated=new FutureTask<>(()->null);queue.add(stranded);queue.add(unrelated);
        Future<?> retired=IntegratedShutdownGuard.awaitQueued(stranded,dead,queue,()->true);
        check(retired!=stranded&&retired.get()==null&&stranded.isCancelled(),"stranded task not retired");
        check(queue.size()==1&&queue.peek()==unrelated&&!unrelated.isCancelled(),"unrelated tasks changed");
        var unknown=new FutureTask<>(()->null);queue.add(unknown);
        check(IntegratedShutdownGuard.awaitQueued(unknown,dead,queue,()->false)==unknown&&queue.contains(unknown)&&!unknown.isDone(),"non-stopped server was treated as stopped");
        var absent=new FutureTask<>(()->null);
        check(IntegratedShutdownGuard.awaitQueued(absent,dead,queue,()->true)==absent&&!absent.isDone(),"nonqueued task was retired");
        var complete=new FutureTask<>(()->42);complete.run();
        check(IntegratedShutdownGuard.awaitQueued(complete,dead,queue,()->true)==complete&&complete.get()==42,"completed result changed");
        var failure=new FutureTask<>(()->{throw new IllegalStateException("expected");});failure.run();
        check(IntegratedShutdownGuard.awaitQueued(failure,dead,queue,()->true)==failure,"failed task was replaced");
        var liveTask=new FutureTask<>(()->7);queue.add(liveTask);
        Thread worker=new Thread(()->{try{Thread.sleep(150);}catch(InterruptedException e){throw new AssertionError(e);}synchronized(queue){queue.remove(liveTask);}liveTask.run();});
        worker.start();Thread.currentThread().interrupt();
        check(IntegratedShutdownGuard.awaitQueued(liveTask,worker,queue,()->false)==liveTask&&liveTask.get()==7,"live worker did not finish normally");
        check(Thread.interrupted(),"interrupt flag not restored");worker.join();
        System.out.println("PASS: terminated queued task only; unrelated tasks, live task, completed/failed results and interrupt semantics preserved");
    }
}
