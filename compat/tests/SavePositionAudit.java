import java.io.*;
import java.util.*;
import java.util.zip.GZIPInputStream;

/** Read the test-world NBT snapshot without loading Minecraft classes. */
public final class SavePositionAudit {
    static Object tag(DataInputStream in,int type)throws IOException{
        return switch(type){
            case 1->in.readByte();case 2->in.readShort();case 3->in.readInt();case 4->in.readLong();
            case 5->in.readFloat();case 6->in.readDouble();case 7->{int n=in.readInt();in.skipNBytes(n);yield null;}
            case 8->in.readUTF();
            case 9->{int subtype=in.readUnsignedByte(),n=in.readInt();List<Object> list=new ArrayList<>(n);for(int i=0;i<n;i++)list.add(tag(in,subtype));yield list;}
            case 10->{Map<String,Object> map=new LinkedHashMap<>();int t;while((t=in.readUnsignedByte())!=0){String name=in.readUTF();map.put(name,tag(in,t));}yield map;}
            case 11->{int n=in.readInt();in.skipNBytes((long)n*4);yield null;}
            case 12->{int n=in.readInt();in.skipNBytes((long)n*8);yield null;}
            default->throw new IOException("Unknown NBT tag "+type);
        };
    }
    public static void main(String[] args)throws Exception{
        for(String path:args)try(DataInputStream in=new DataInputStream(new GZIPInputStream(new FileInputStream(path)))){
            int type=in.readUnsignedByte();in.readUTF();
            Map<?,?> root=(Map<?,?>)tag(in,type),data=(Map<?,?>)root.get("Data"),player=(Map<?,?>)data.get("Player");
            System.out.printf("%s | pos=%s | rotation=%s | time=%s%n",path,player.get("Pos"),player.get("Rotation"),data.get("Time"));
        }
    }
}
