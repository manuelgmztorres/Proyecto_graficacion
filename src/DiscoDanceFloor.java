import com.jogamp.opengl.glu.GLU;
import com.jogamp.opengl.util.gl2.GLUT;
import com.jogamp.opengl.GL;
import static com.jogamp.opengl.GL.GL_DEPTH_TEST;
import static com.jogamp.opengl.GL.GL_LEQUAL;
import com.jogamp.opengl.GL2;
import com.jogamp.opengl.GLAutoDrawable;
import com.jogamp.opengl.GLEventListener;
import com.jogamp.opengl.awt.GLJPanel;
import static com.jogamp.opengl.fixedfunc.GLLightingFunc.GL_SMOOTH;
import static com.jogamp.opengl.fixedfunc.GLMatrixFunc.GL_MODELVIEW;
import static com.jogamp.opengl.fixedfunc.GLMatrixFunc.GL_PROJECTION;
import com.jogamp.opengl.util.FPSAnimator;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.event.KeyEvent;
import java.awt.event.KeyListener;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.awt.event.MouseEvent;
import java.awt.event.MouseListener;
import java.awt.event.MouseMotionListener;
import javax.swing.JFrame;
import javax.swing.SwingUtilities;
import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.Clip;
import java.util.Random;

import com.jogamp.opengl.util.texture.Texture;
import com.jogamp.opengl.util.texture.awt.AWTTextureIO;
import com.jogamp.opengl.GLProfile;

@SuppressWarnings("serial")
public class DiscoDanceFloor extends GLJPanel 
    implements GLEventListener, KeyListener, MouseListener, MouseMotionListener 
{
    private static String TITLE = "Disco 3D";
    private static final int CANVAS_WIDTH = 1024;
    private static final int CANVAS_HEIGHT = 768;
    private static final int FPS = 60;
    
    // --- Variables de Cámara ---
    float camX = 0.0f;
    float camY = 3.0f; 
    float camZ = 15.0f; 
    
    float viewRotX = 0.0f; // Pitch
    float viewRotY = 0.0f; // Yaw
    
    private int prevMouseX, prevMouseY; 
    private final float mouseSensitivity = 0.3f;
    private final float moveSpeed = 0.5f;

    // --- Variables de Animación ---
    float animTimer = 0.0f;
    float beatPulse = 0.0f;
    
    // --- SISTEMA DE HUMO (PARTÍCULAS) ---
    private static final int MAX_PARTICLES = 300; 
    private Particle[] particles;
    private Random random = new Random();

    private class Particle {
        float x, y, z;
        float vy;
        float life;
        float fade;
        float size;
        
        public void reset() {
            // Salir de las esquinas
            int corner = random.nextInt(4);
            float offset = 9.0f;
            
            switch(corner) {
                case 0: x = -offset; z = -offset; break;
                case 1: x =  offset; z = -offset; break;
                case 2: x =  offset; z =  offset; break;
                case 3: x = -offset; z =  offset; break;
            }
            
            x += (random.nextFloat() - 0.5f) * 3.0f;
            z += (random.nextFloat() - 0.5f) * 3.0f;
            y = 0.0f; 
            
            vy = 0.02f + random.nextFloat() * 0.03f;
            life = 1.0f;
            fade = 0.003f + random.nextFloat() * 0.005f;
            size = 0.5f + random.nextFloat() * 0.5f;
        }
    }
    
    // --- Materiales y Luces ---
    final float ambientLight[] = {0.2f, 0.2f, 0.2f, 1.0f}; 
    final float diffuseLight[] = {0.8f, 0.8f, 0.8f, 1.0f}; 
    final float specularLight[] = {1.0f, 1.0f, 1.0f, 1.0f};
    
    final float redLight[] = {1.0f, 0.0f, 0.0f, 1.0f};
    final float blueLight[] = {0.0f, 0.0f, 1.0f, 1.0f};
    final float greenLight[] = {0.0f, 1.0f, 0.0f, 1.0f};
    final float yellowLight[] = {1.0f, 1.0f, 0.0f, 1.0f};

    // --- Objetos JOGL ---
    private float fovy = 60.0f;
    private GLU glu;
    private GLUT glut;
    private AudioPlayer audioPlayer;
    
    private Texture discoTexture;
    private Texture skyTexture;
    private Texture dancerTexture;

    // --- Clase de Audio ---
    private static class AudioPlayer {
        private Clip clip;
        public AudioPlayer(String fileName) {
            try {
                File f = new File(fileName);
                if(f.exists()) {
                    AudioInputStream audioStream = AudioSystem.getAudioInputStream(f);
                    this.clip = AudioSystem.getClip();
                    this.clip.open(audioStream);
                } else {
                    System.out.println("Audio no encontrado: " + fileName);
                }
            } catch (Exception ex) {
                System.out.println("Error cargando audio: " + ex.getMessage());
            }
        }
        public void loop() {
            if (this.clip != null) {
                this.clip.loop(Clip.LOOP_CONTINUOUSLY);
                this.clip.start();
            }
        }
        public void stop() {
            if (this.clip != null) {
                this.clip.stop();
                this.clip.close();
            }
        }
    }

    public DiscoDanceFloor() {
        this.addGLEventListener(this);
        this.addKeyListener(this);
        this.addMouseListener(this);
        this.addMouseMotionListener(this);
        
        // Inicializar humo
        particles = new Particle[MAX_PARTICLES];
        for(int i=0; i<MAX_PARTICLES; i++) {
            particles[i] = new Particle();
            particles[i].reset();
            particles[i].y = random.nextFloat() * 5.0f; 
            particles[i].life = random.nextFloat();
        }
        
        audioPlayer = new AudioPlayer("musica.wav"); 
        audioPlayer.loop();
    }
    
    private Texture loadTexture(GL2 gl, String filename) {
        try {
            File f = new File(filename);
            if(f.exists()) {
                BufferedImage img = ImageIO.read(f);
                Texture t = AWTTextureIO.newTexture(GLProfile.getDefault(), img, false); 
                t.setTexParameteri(gl, GL2.GL_TEXTURE_MIN_FILTER, GL2.GL_LINEAR);
                t.setTexParameteri(gl, GL2.GL_TEXTURE_MAG_FILTER, GL2.GL_LINEAR);
                t.setTexParameteri(gl, GL2.GL_TEXTURE_WRAP_S, GL2.GL_CLAMP_TO_EDGE);
                t.setTexParameteri(gl, GL2.GL_TEXTURE_WRAP_T, GL2.GL_CLAMP_TO_EDGE);
                return t;
            }
        } catch(Exception e) {}
        return null;
    }

    @Override
    public void init(GLAutoDrawable drawable) {
        GL2 gl = drawable.getGL().getGL2();
        
        gl.glClearColor(0.0f, 0.0f, 0.0f, 1.0f);
        gl.glClearDepth(1.0f);
        gl.glEnable(GL_DEPTH_TEST);
        gl.glDepthFunc(GL_LEQUAL);
        gl.glShadeModel(GL_SMOOTH);
        
        gl.glEnable(GL2.GL_LIGHTING);
        gl.glEnable(GL2.GL_TEXTURE_2D);
        gl.glEnable(GL2.GL_NORMALIZE);

        // --- Luces ---
        gl.glLightfv(GL2.GL_LIGHT0, GL2.GL_AMBIENT, ambientLight, 0);
        gl.glLightfv(GL2.GL_LIGHT0, GL2.GL_DIFFUSE, diffuseLight, 0);
        gl.glLightfv(GL2.GL_LIGHT0, GL2.GL_SPECULAR, specularLight, 0);
        gl.glEnable(GL2.GL_LIGHT0);

        gl.glLightfv(GL2.GL_LIGHT1, GL2.GL_DIFFUSE, redLight, 0);
        gl.glEnable(GL2.GL_LIGHT1);
        gl.glLightfv(GL2.GL_LIGHT2, GL2.GL_DIFFUSE, blueLight, 0);
        gl.glEnable(GL2.GL_LIGHT2);
        gl.glLightfv(GL2.GL_LIGHT3, GL2.GL_DIFFUSE, greenLight, 0);
        gl.glEnable(GL2.GL_LIGHT3);
        gl.glLightfv(GL2.GL_LIGHT4, GL2.GL_DIFFUSE, yellowLight, 0);
        gl.glEnable(GL2.GL_LIGHT4);
        
        // Texturas
        discoTexture = loadTexture(gl, "imagenes/disco.jpg");
        skyTexture = loadTexture(gl, "imagenes/background.jpg"); 
        dancerTexture = loadTexture(gl, "imagenes/dancer.png"); 

        glu = new GLU();
        glut = new GLUT();
    }

    @Override
    public void reshape(GLAutoDrawable glad, int x, int y, int width, int height) {
        GL2 gl = glad.getGL().getGL2();
        if (height == 0) height = 1;
        float aspect = (float) width / height;

        gl.glViewport(0, 0, width, height);

        gl.glMatrixMode(GL_PROJECTION);
        gl.glLoadIdentity();
        glu.gluPerspective(fovy, aspect, 0.1, 200.0);

        gl.glMatrixMode(GL_MODELVIEW);
        gl.glLoadIdentity();
    }

    @Override
    public void display(GLAutoDrawable glad) {
        GL2 gl = glad.getGL().getGL2();
        gl.glClear(GL.GL_COLOR_BUFFER_BIT | GL.GL_DEPTH_BUFFER_BIT);
        
        beatPulse = (float)Math.abs(Math.sin(animTimer * 2.0));
        
        // 1. SKYBOX
        gl.glMatrixMode(GL_MODELVIEW);
        gl.glLoadIdentity();
        gl.glRotatef(viewRotX, 1.0f, 0.0f, 0.0f);
        gl.glRotatef(viewRotY, 0.0f, 1.0f, 0.0f);
        drawSkybox(gl);
        
        // 2. ESCENA
        gl.glClear(GL.GL_DEPTH_BUFFER_BIT); 
        gl.glLoadIdentity();
        
        gl.glRotatef(viewRotX, 1.0f, 0.0f, 0.0f);
        gl.glRotatef(viewRotY, 0.0f, 1.0f, 0.0f);
        
        // Posicionar Luces
        gl.glLightfv(GL2.GL_LIGHT0, GL2.GL_POSITION, new float[]{0f, 10f, 0f, 1f}, 0);
        float rad = 12.0f;
        gl.glLightfv(GL2.GL_LIGHT1, GL2.GL_POSITION, new float[]{(float)Math.cos(animTimer)*rad, 5f, (float)Math.sin(animTimer)*rad, 1f}, 0);
        gl.glLightfv(GL2.GL_LIGHT2, GL2.GL_POSITION, new float[]{(float)Math.cos(animTimer+Math.PI)*rad, 5f, (float)Math.sin(animTimer+Math.PI)*rad, 1f}, 0);
        gl.glLightfv(GL2.GL_LIGHT3, GL2.GL_POSITION, new float[]{0f, 5f + (float)Math.sin(animTimer*2)*4, -8f, 1f}, 0);
        gl.glLightfv(GL2.GL_LIGHT4, GL2.GL_POSITION, new float[]{(float)Math.sin(animTimer)*8, 8f, 0f, 1f}, 0);

        gl.glTranslatef(-camX, -camY, -camZ);

        // Objetos Solidos
        drawDiscoGrid(gl); 
        drawDiscoBall(gl, glut);
        drawEnvironment(gl);
        
        // Objetos Transparentes (Bailarín + Humo)
        // Importante: El bailarín primero, luego el humo
        drawDancer(gl, 0.0f, 0.0f, 0.0f);
        drawSmoke(gl);

        animTimer += 0.05f;
    }
    
    private void drawDancer(GL2 gl, float x, float y, float z) {
        if (dancerTexture == null) return;

        gl.glPushMatrix();
        gl.glTranslatef(x, y, z);

        // Billboarding
        float modelview[] = new float[16];
        gl.glGetFloatv(GL2.GL_MODELVIEW_MATRIX, modelview, 0);
        for(int i=0; i<3; i++) {
            for(int j=0; j<3; j++) {
                if(i==j) modelview[i*4+j] = 1.0f;
                else modelview[i*4+j] = 0.0f;
            }
        }
        gl.glLoadMatrixf(modelview, 0);

        gl.glEnable(GL2.GL_BLEND);
        gl.glBlendFunc(GL2.GL_SRC_ALPHA, GL2.GL_ONE_MINUS_SRC_ALPHA);
        gl.glDisable(GL2.GL_LIGHTING);
        gl.glColor3f(1.0f, 1.0f, 1.0f); 
        
        dancerTexture.bind(gl);
        dancerTexture.enable(gl);
        
        float width = 1.5f;
        float height = 3.0f; 

        // Coordenadas corregidas (Invertidas verticalmente para que no salga de cabeza)
        gl.glBegin(GL2.GL_QUADS);
            gl.glTexCoord2f(0, 1); gl.glVertex3f(-width/2, 0, 0); 
            gl.glTexCoord2f(1, 1); gl.glVertex3f( width/2, 0, 0); 
            gl.glTexCoord2f(1, 0); gl.glVertex3f( width/2, height, 0); 
            gl.glTexCoord2f(0, 0); gl.glVertex3f(-width/2, height, 0); 
        gl.glEnd();

        dancerTexture.disable(gl);
        gl.glEnable(GL2.GL_LIGHTING);
        gl.glDisable(GL2.GL_BLEND);
        gl.glPopMatrix();
    }
    
    private void drawSmoke(GL2 gl) {
        gl.glEnable(GL2.GL_BLEND);
        gl.glBlendFunc(GL2.GL_SRC_ALPHA, GL2.GL_ONE); // Additive blending
        gl.glDepthMask(false);
        gl.glDisable(GL2.GL_LIGHTING);
        gl.glDisable(GL2.GL_TEXTURE_2D);

        for (Particle p : particles) {
            if (p.life > 0.0f) {
                gl.glPushMatrix();
                gl.glTranslatef(p.x, p.y, p.z);
                gl.glColor4f(0.8f, 0.8f, 0.9f, p.life * 0.3f); 
                glut.glutSolidSphere(p.size, 8, 8); 
                gl.glPopMatrix();
                
                p.y += p.vy;
                p.life -= p.fade;
                p.size += 0.005f;
            } else {
                p.reset();
            }
        }

        gl.glEnable(GL2.GL_LIGHTING);
        gl.glDepthMask(true);
        gl.glDisable(GL2.GL_BLEND);
    }
    
    private void drawEnvironment(GL2 gl) {
        gl.glDisable(GL2.GL_TEXTURE_2D);
        
        // Escenario
        gl.glPushMatrix();
        gl.glTranslatef(0f, 1f, -10f);
        gl.glScalef(8f, 2f, 3f);
        setMaterialColor(gl, 0.1f, 0.1f, 0.1f);
        glut.glutSolidCube(1.0f);
        gl.glPopMatrix();
        
        // Mesa DJ
        gl.glPushMatrix();
        gl.glTranslatef(0f, 2.5f, -10f);
        gl.glScalef(3f, 0.1f, 1f);
        setMaterialColor(gl, 0.3f, 0.3f, 0.3f);
        glut.glutSolidCube(1.0f);
        gl.glPopMatrix();
        
        drawSpeaker(gl, -6f, 1.5f, -9f);
        drawSpeaker(gl,  6f, 1.5f, -9f);
        drawEqualizer(gl, 0f, 2f, -11.5f);
        
        gl.glEnable(GL2.GL_TEXTURE_2D);
    }
    
    private void drawSpeaker(GL2 gl, float x, float y, float z) {
        gl.glPushMatrix();
        gl.glTranslatef(x, y, z);
        
        gl.glPushMatrix();
        gl.glScalef(1.5f, 3f, 1.5f);
        setMaterialColor(gl, 0.05f, 0.05f, 0.05f); 
        glut.glutSolidCube(1.0f);
        gl.glPopMatrix();
        
        gl.glPushMatrix();
        gl.glTranslatef(0f, 0.5f, 0.8f);
        float pulseScale = 1.0f + (beatPulse * 0.2f); 
        gl.glScalef(pulseScale, pulseScale, 0.2f);
        setMaterialColor(gl, 0.2f, 0.2f, 0.2f); 
        glut.glutSolidSphere(0.5f, 16, 16);
        gl.glPopMatrix();
        
        gl.glPushMatrix();
        gl.glTranslatef(0f, -0.8f, 0.8f);
        gl.glScalef(1f, 1f, 0.2f);
        setMaterialColor(gl, 0.2f, 0.2f, 0.2f);
        glut.glutSolidSphere(0.2f, 16, 16);
        gl.glPopMatrix();
        
        gl.glPopMatrix();
    }
    
    private void drawEqualizer(GL2 gl, float x, float y, float z) {
        gl.glPushMatrix();
        gl.glTranslatef(x, y, z);
        
        float barWidth = 0.4f;
        int numBars = 10;
        float startX = -(numBars * barWidth) / 2.0f;
        
        for(int i=0; i<numBars; i++) {
            gl.glPushMatrix();
            float bx = startX + i * (barWidth + 0.1f);
            float height = 0.5f + (float)Math.abs(Math.sin(animTimer * 2 + i)) * 2.0f;
            
            gl.glTranslatef(bx, height/2, 0f); 
            gl.glScalef(barWidth, height, 0.2f);
            
            float r = (float)Math.abs(Math.sin(animTimer + i));
            float g = (float)Math.abs(Math.cos(animTimer + i));
            setMaterialEmissive(gl, r, g, 1.0f); 
            
            glut.glutSolidCube(1.0f);
            gl.glPopMatrix();
        }
        gl.glMaterialfv(GL.GL_FRONT, GL2.GL_EMISSION, new float[]{0,0,0,1}, 0);
        gl.glPopMatrix();
    }
    
    private void setMaterialColor(GL2 gl, float r, float g, float b) {
        float[] color = {r, g, b, 1.0f};
        gl.glMaterialfv(GL.GL_FRONT, GL2.GL_AMBIENT_AND_DIFFUSE, color, 0);
        gl.glMaterialfv(GL.GL_FRONT, GL2.GL_SPECULAR, new float[]{0.1f,0.1f,0.1f,1f}, 0);
        gl.glMaterialf(GL.GL_FRONT, GL2.GL_SHININESS, 10.0f);
    }
    
    private void setMaterialEmissive(GL2 gl, float r, float g, float b) {
        float[] color = {r, g, b, 1.0f};
        gl.glMaterialfv(GL.GL_FRONT, GL2.GL_AMBIENT_AND_DIFFUSE, color, 0);
        gl.glMaterialfv(GL.GL_FRONT, GL2.GL_EMISSION, color, 0);
    }

    private void drawDiscoGrid(GL2 gl) {
        gl.glDisable(GL2.GL_TEXTURE_2D);
        int gridSize = 20; 
        float tileSize = 1.0f;
        float start = -gridSize * tileSize / 2.0f; 
        
        for(int x=0; x<gridSize; x++) {
            for(int z=0; z<gridSize; z++) {
                float r = (float)(Math.sin(x * 0.3 + animTimer) * 0.5 + 0.5);
                float g = (float)(Math.cos(z * 0.3 + animTimer) * 0.5 + 0.5);
                float b = (float)(Math.sin((x+z) * 0.2 + animTimer * 2) * 0.5 + 0.5);
                float[] color = {r, g, b, 1.0f};
                gl.glMaterialfv(GL.GL_FRONT, GL2.GL_AMBIENT_AND_DIFFUSE, color, 0);
                gl.glMaterialfv(GL.GL_FRONT, GL2.GL_EMISSION, new float[]{r*0.6f, g*0.6f, b*0.6f, 1f}, 0);
                
                float px = start + x * tileSize;
                float pz = start + z * tileSize;
                
                gl.glBegin(GL2.GL_QUADS);
                gl.glNormal3f(0, 1, 0);
                gl.glVertex3f(px, 0, pz);
                gl.glVertex3f(px + tileSize, 0, pz);
                gl.glVertex3f(px + tileSize, 0, pz + tileSize);
                gl.glVertex3f(px, 0, pz + tileSize);
                gl.glEnd();
            }
        }
        gl.glMaterialfv(GL.GL_FRONT, GL2.GL_EMISSION, new float[]{0,0,0,1}, 0);
    }
    
    private void drawSkybox(GL2 gl) {
        gl.glDisable(GL2.GL_LIGHTING);
        gl.glDisable(GL.GL_DEPTH_TEST);
        gl.glColor3f(1f, 1f, 1f); 

        if(skyTexture != null) {
            skyTexture.bind(gl);
            skyTexture.enable(gl);
        } else {
            gl.glDisable(GL2.GL_TEXTURE_2D);
            gl.glColor3f(0.1f, 0.1f, 0.1f); 
        }
        
        float s = 80.0f; 
        
        gl.glBegin(GL2.GL_QUADS);
            gl.glTexCoord2f(0,0); gl.glVertex3f(-s, s, -s); gl.glTexCoord2f(1,0); gl.glVertex3f( s, s, -s);
            gl.glTexCoord2f(1,1); gl.glVertex3f( s, s,  s); gl.glTexCoord2f(0,1); gl.glVertex3f(-s, s,  s);
            gl.glTexCoord2f(0,0); gl.glVertex3f(-s, -s, -s); gl.glTexCoord2f(1,0); gl.glVertex3f( s, -s, -s);
            gl.glTexCoord2f(1,1); gl.glVertex3f( s,  s, -s); gl.glTexCoord2f(0,1); gl.glVertex3f(-s,  s, -s); 
            gl.glTexCoord2f(0,0); gl.glVertex3f(-s, -s,  s); gl.glTexCoord2f(1,0); gl.glVertex3f( s, -s,  s);
            gl.glTexCoord2f(1,1); gl.glVertex3f( s,  s,  s); gl.glTexCoord2f(0,1); gl.glVertex3f(-s,  s,  s);
            gl.glTexCoord2f(0,0); gl.glVertex3f(-s, -s, -s); gl.glTexCoord2f(1,0); gl.glVertex3f(-s, -s,  s);
            gl.glTexCoord2f(1,1); gl.glVertex3f(-s,  s,  s); gl.glTexCoord2f(0,1); gl.glVertex3f(-s,  s, -s); 
            gl.glTexCoord2f(0,0); gl.glVertex3f( s, -s, -s); gl.glTexCoord2f(1,0); gl.glVertex3f( s, -s,  s);
            gl.glTexCoord2f(1,1); gl.glVertex3f( s,  s,  s); gl.glTexCoord2f(0,1); gl.glVertex3f( s,  s, -s); 
        gl.glEnd();

        if(skyTexture != null) skyTexture.disable(gl);
        gl.glEnable(GL.GL_DEPTH_TEST);
        gl.glEnable(GL2.GL_LIGHTING);
    }
    
    private void drawDiscoBall(GL2 gl, GLUT glut) {
        gl.glPushMatrix();
        gl.glTranslatef(0f, 6f, 0f);
        gl.glRotatef(animTimer * 50, 0, 1, 0); 
        
        float matSpec[] = {1.0f, 1.0f, 1.0f, 1.0f};
        float shine[] = {100.0f};
        gl.glMaterialfv(GL.GL_FRONT, GL2.GL_SPECULAR, matSpec, 0);
        gl.glMaterialfv(GL.GL_FRONT, GL2.GL_SHININESS, shine, 0);
        gl.glColor3f(1.0f, 1.0f, 1.0f);

        if(discoTexture != null) {
            discoTexture.bind(gl);
            discoTexture.enable(gl);
            gl.glEnable(GL2.GL_TEXTURE_GEN_S);
            gl.glEnable(GL2.GL_TEXTURE_GEN_T);
            gl.glTexGeni(GL2.GL_S, GL2.GL_TEXTURE_GEN_MODE, GL2.GL_SPHERE_MAP);
            gl.glTexGeni(GL2.GL_T, GL2.GL_TEXTURE_GEN_MODE, GL2.GL_SPHERE_MAP);
        }
        
        glut.glutSolidSphere(1.5, 32, 32);
        
        if(discoTexture != null) {
            gl.glDisable(GL2.GL_TEXTURE_GEN_S);
            gl.glDisable(GL2.GL_TEXTURE_GEN_T);
            discoTexture.disable(gl);
        }
        gl.glPopMatrix();
    }

    @Override
    public void dispose(GLAutoDrawable glad) {
        if(audioPlayer != null) audioPlayer.stop();
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            GLJPanel canvas = new DiscoDanceFloor();
            canvas.setPreferredSize(new Dimension(CANVAS_WIDTH, CANVAS_HEIGHT));
            FPSAnimator animator = new FPSAnimator(canvas, FPS, true);
            JFrame frame = new JFrame(TITLE);
            frame.setLayout(new FlowLayout());
            frame.getContentPane().add(canvas);
            frame.addKeyListener((KeyListener)canvas);
            frame.addWindowListener(new WindowAdapter() {
                public void windowClosing(WindowEvent e) {
                    new Thread(() -> {
                        if(animator.isStarted()) animator.stop();
                        if (canvas instanceof DiscoDanceFloor) {
                             ((DiscoDanceFloor) canvas).dispose((GLAutoDrawable) null); 
                        }
                        System.exit(0);
                    }).start();
                }
            });
            frame.pack();
            frame.setVisible(true);
            animator.start();
        });
    }

    @Override
    public void keyPressed(KeyEvent e) {
        double rad = Math.toRadians(viewRotY);
        float sin = (float)Math.sin(rad);
        float cos = (float)Math.cos(rad);
        
        switch(e.getKeyCode()) {
            case KeyEvent.VK_W: camX += sin*moveSpeed; camZ -= cos*moveSpeed; break;
            case KeyEvent.VK_S: camX -= sin*moveSpeed; camZ += cos*moveSpeed; break;
            case KeyEvent.VK_A: camX -= cos*moveSpeed; camZ -= sin*moveSpeed; break;
            case KeyEvent.VK_D: camX += cos*moveSpeed; camZ += sin*moveSpeed; break;
            case KeyEvent.VK_UP: camY += moveSpeed; break;
            case KeyEvent.VK_DOWN: camY -= moveSpeed; break;
        }
    }
    
    @Override public void keyTyped(KeyEvent e) {}
    @Override public void keyReleased(KeyEvent e) {}

    @Override
    public void mousePressed(MouseEvent e) {
        prevMouseX = e.getX();
        prevMouseY = e.getY();
    }

    @Override
    public void mouseDragged(MouseEvent e) {
        int x = e.getX();
        int y = e.getY();
        viewRotY += (x - prevMouseX) * mouseSensitivity; 
        viewRotX += (y - prevMouseY) * mouseSensitivity; 
        
        if(viewRotX > 89f) viewRotX = 89f;
        if(viewRotX < -89f) viewRotX = -89f;
        
        prevMouseX = x;
        prevMouseY = y;
    }
    
    @Override public void mouseMoved(MouseEvent e) {}
    @Override public void mouseClicked(MouseEvent e) {}
    @Override public void mouseReleased(MouseEvent e) {}
    @Override public void mouseEntered(MouseEvent e) {}
    @Override public void mouseExited(MouseEvent e) {}
}