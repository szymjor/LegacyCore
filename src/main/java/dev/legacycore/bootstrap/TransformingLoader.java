package dev.legacycore.bootstrap;
import dev.legacycore.api.ClassTransformer;
import java.io.*;
import java.net.*;
import java.security.CodeSource;
import java.security.SecureClassLoader;
import java.util.*;
import java.util.jar.Manifest;

final class TransformingLoader extends URLClassLoader {
    private final List<ClassTransformer> transformers = new ArrayList<>();
    private boolean frozen;
    TransformingLoader(URL[] urls) { super(urls, TransformingLoader.class.getClassLoader()); }
    synchronized void register(ClassTransformer t) {
        if (frozen) throw new IllegalStateException("Transformer registration closed");
        transformers.add(Objects.requireNonNull(t));
    }
    synchronized void freeze() { frozen = true; }
    private static boolean parentFirst(String name) {
        return name.startsWith("java.") || name.startsWith("jdk.") || name.startsWith("sun.")
            || name.startsWith("dev.legacycore.");
    }
    @Override protected synchronized Class<?> loadClass(String name, boolean resolve) throws ClassNotFoundException {
        Class<?> c = findLoadedClass(name);
        if (c == null) {
            if (parentFirst(name)) c = getParent().loadClass(name);
            else {
                try { c = findClass(name); }
                catch (ClassNotFoundException e) {
                    if (e.getCause() != null) throw e;
                    c = getParent().loadClass(name);
                }
            }
        }
        if (resolve) resolveClass(c);
        return c;
    }
    @Override protected Class<?> findClass(String name) throws ClassNotFoundException {
        if (!frozen) {
            if (name.startsWith("net.minecraft.") || name.indexOf('.') == -1)
                throw new ClassNotFoundException("Game classes cannot be loaded during mod initialization", new IllegalStateException(name));
            return super.findClass(name);
        }
        // Keep standard URLClassLoader handling for third-party libraries; transform only
        // legacy game classes (deobfuscated names or default-package obfuscated names).
        if (!(name.startsWith("net.minecraft.") || name.indexOf('.') == -1) || transformers.isEmpty())
            return super.findClass(name);
        String resource = name.replace('.', '/') + ".class";
        URL url = findResource(resource);
        if (url == null) throw new ClassNotFoundException(name);
        try {
            URLConnection connection = url.openConnection();
            byte[] data;
            try (InputStream in = connection.getInputStream()) {
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                byte[] buffer = new byte[8192]; int len;
                while ((len = in.read(buffer)) != -1) out.write(buffer, 0, len);
                data = out.toByteArray();
            }
            for (ClassTransformer t : transformers) {
                byte[] result = t.transform(name, data);
                if (result != null) data = result;
            }
            int dot = name.lastIndexOf('.');
            URL source = url;
            if (connection instanceof JarURLConnection) {
                JarURLConnection jar = (JarURLConnection)connection;
                source = jar.getJarFileURL();
                // Modified classes no longer claim the original signer identity.
                if (dot >= 0) {
                    String pkg = name.substring(0, dot);
                    if (getPackage(pkg) == null) {
                        Manifest manifest = jar.getManifest();
                        if (manifest == null) definePackage(pkg,null,null,null,null,null,null,null);
                        else definePackage(pkg,manifest,source);
                    } else if (getPackage(pkg).isSealed() && !getPackage(pkg).isSealed(source)) {
                        throw new SecurityException("Package seal mismatch: " + pkg);
                    }
                }
            }
            return defineClass(name, data, 0, data.length, new CodeSource(source, (java.security.cert.Certificate[])null));
        } catch (Exception e) { throw new ClassNotFoundException("Transformation failed for "+name,e); }
    }
}
