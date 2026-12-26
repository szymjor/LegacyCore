package testmods;
import dev.legacycore.api.*;
import java.nio.charset.StandardCharsets;
public final class Second implements Mod {
    public void initialize(ModContext c) {
        if(!"ok".equals(System.getProperty("legacycore.test.first"))) throw new AssertionError("Wrong order");
        System.setProperty("legacycore.test.second","ok");
        int[] ticks={0}, frames={0}, errors={0};
        c.events().subscribe(ClientTickEvent.class, event -> {
            System.setProperty("legacycore.test.ticks", Integer.toString(++ticks[0]));
        });
        c.events().subscribe(ClientTickEvent.class, event -> {
            System.setProperty("legacycore.test.errors", Integer.toString(++errors[0]));
            throw new IllegalStateException("Intentional listener test");
        });
        c.events().subscribe(FrameEvent.class, event -> {
            if (event.intervalNanos() <= 0) throw new AssertionError("Invalid frame interval");
            System.setProperty("legacycore.test.frames", Integer.toString(++frames[0]));
        });
        EventBus.Subscription removed=c.events().subscribe(ClientTickEvent.class, event -> {throw new AssertionError("Unsubscribed listener called");});
        removed.close();
        c.registerTransformer((name, bytes)->{
            if(!name.equals("net.minecraft.test.Fixture")) return null;
            byte[] from="VANILLA".getBytes(StandardCharsets.US_ASCII), to="PATCHED".getBytes(StandardCharsets.US_ASCII);
            byte[] result=bytes.clone();
            for(int i=0;i<=result.length-from.length;i++){
                boolean match=true;
                for(int j=0;j<from.length;j++) if(result[i+j]!=from[j]){match=false;break;}
                if(match){System.arraycopy(to,0,result,i,to.length);return result;}
            }
            throw new AssertionError("Fixture constant missing");
        });
    }
}
