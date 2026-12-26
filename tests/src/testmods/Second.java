package testmods;
import dev.legacycore.api.*;
import java.nio.charset.StandardCharsets;
public final class Second implements Mod {
    public void initialize(ModContext c) {
        if(!"ok".equals(System.getProperty("legacycore.test.first"))) throw new AssertionError("Wrong order");
        System.setProperty("legacycore.test.second","ok");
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
