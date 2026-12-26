package dev.legacycore.bootstrap;
import java.io.*;
import java.nio.file.Path;
import java.util.*;
import java.util.jar.*;
final class ModDescriptor {
    final Path file;
    final String id, version, entry;
    final List<String> depends;
    private ModDescriptor(Path file, Properties p) {
        this.file = file; id = required(p,"id"); version = required(p,"version"); entry = required(p,"entrypoint");
        if (!id.matches("[a-z][a-z0-9_-]{1,63}")) throw new IllegalArgumentException("Invalid mod id: "+id);
        String api = required(p,"api");
        if (!"1".equals(api) && !"2".equals(api)) throw new IllegalArgumentException("Unsupported API for "+id);
        depends = new ArrayList<>();
        for (String dep : p.getProperty("depends","").split(",")) if (!dep.trim().isEmpty()) depends.add(dep.trim());
    }
    static String required(Properties p, String key) {
        String s=p.getProperty(key,"").trim();
        if(s.isEmpty()) throw new IllegalArgumentException("Missing metadata: "+key);
        return s;
    }
    static ModDescriptor read(Path path) throws IOException {
        try(JarFile jar=new JarFile(path.toFile())) {
            JarEntry e=jar.getJarEntry("legacycore.properties");
            if(e==null) throw new IOException("Missing legacycore.properties: "+path);
            Properties p=new Properties();
            try(InputStream in=jar.getInputStream(e)){p.load(in);}
            return new ModDescriptor(path,p);
        }
    }
}
