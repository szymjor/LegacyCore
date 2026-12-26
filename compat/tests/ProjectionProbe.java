import java.nio.FloatBuffer;
import java.lang.reflect.Method;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.Display;
import org.lwjgl.opengl.DisplayMode;
import org.lwjgl.util.glu.Project;

/** Compare actual GL projection matrices and GL errors against the legacy backend. */
public final class ProjectionProbe {
    public static void main(String[] args) throws Exception {
        Display.setDisplayMode(new DisplayMode(320,240));
        Display.create();
        try {
            Method read;
            try { read=GL11.class.getMethod("glGetFloatv",int.class,FloatBuffer.class); }
            catch(NoSuchMethodException absent) { read=GL11.class.getMethod("glGetFloat",int.class,FloatBuffer.class); }
            FloatBuffer matrix=BufferUtils.createFloatBuffer(16);
            float[][] cases={
                {70f,16f/9f,0.05f,256f},
                {90f,4f/3f,0.05f,512f},
                {45f,1f,0.05f,16f},
                {70f,1f,0.05f,0f},
                {70f,1f,0f,256f},
                {70f,1f,0.05f,0.05f},
                {70f,0f,0.05f,256f},
                {0f,1f,0.05f,256f},
                {70f,1f,0.05f,-16f}
            };
            for(int i=0;i<cases.length;i++){
                while(GL11.glGetError()!=GL11.GL_NO_ERROR){}
                GL11.glMatrixMode(GL11.GL_PROJECTION);
                GL11.glLoadIdentity();
                // Nonidentity input tests post-multiplication instead of replacing existing state.
                GL11.glTranslatef(0.125f,-0.25f,0.5f);
                var p=cases[i];
                Project.gluPerspective(p[0],p[1],p[2],p[3]);
                int error=GL11.glGetError();
                matrix.clear();read.invoke(null,GL11.GL_PROJECTION_MATRIX,matrix);
                var line=new StringBuilder("PROJECTION ").append(i).append(" error=").append(error);
                for(int j=0;j<16;j++)line.append(' ').append(Integer.toHexString(Float.floatToIntBits(matrix.get(j))));
                System.out.println(line);
            }
        }finally{Display.destroy();}
    }
}
