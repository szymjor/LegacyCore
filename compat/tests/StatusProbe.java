package dev.legacycore.test;
import java.lang.reflect.*;

/** Uses the actual vanilla 1.8.9 server-list pinger; never sends a login packet. */
public final class StatusProbe {
    public static void main(String[] args) throws Exception {
        if(args.length!=1)throw new IllegalArgumentException("Expected server address");
        try{
            Class<?> dataType=Class.forName("bde"), pingerType=Class.forName("bdg");
            Object data=dataType.getConstructor(String.class,String.class,boolean.class).newInstance("Status probe",args[0],false);
            Object pinger=pingerType.getConstructor().newInstance();
            pingerType.getMethod("a",dataType).invoke(pinger,data);
            long deadline=System.nanoTime()+12_000_000_000L;
            Field latency=dataType.getField("e");
            while(System.nanoTime()<deadline){
                pingerType.getMethod("a").invoke(pinger);
                long ms=latency.getLong(data);
                if(ms>=0){
                    System.out.println("PASS: vanilla status handshake/pong | protocol="+dataType.getField("f").getInt(data)+" | RTT="+ms+"ms");
                    pingerType.getMethod("b").invoke(pinger);
                    System.exit(0);
                }
                Thread.sleep(25);
            }
            pingerType.getMethod("b").invoke(pinger);
            System.err.println("Status ping timed out");
            System.exit(2);
        }catch(Throwable failure){failure.printStackTrace();System.exit(1);}
    }
}

