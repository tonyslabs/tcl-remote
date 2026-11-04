import android.os.IBinder;
import android.os.SystemClock;
import android.view.InputDevice;
import android.view.InputEvent;
import android.view.KeyCharacterMap;
import android.view.KeyEvent;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.lang.reflect.Method;

/**
 * Agente residente en la TV (corre con app_process como uid shell).
 * Lee comandos de stdin y los inyecta directo en InputManager, sin lanzar `input` por tecla
 * (cada `input keyevent` tarda ~1.2 s en esta TV por el arranque del proceso).
 *
 * Protocolo (una línea por comando; cada comando lleva un id de secuencia y la respuesta lo repite,
 * así una respuesta tardía nunca se confunde con la del comando siguiente):
 *   <id> ping                  -> pong <id>
 *   <id> k  <code...>          -> ok <id>   (pulsaciones normales, en orden)
 *   <id> kl <code>             -> ok <id>   (pulsación larga, con FLAG_LONG_PRESS)
 *   <id> kd <code> / ku <code> -> ok <id>   (down / up por separado, para mantener)
 *   quit                       -> (sale)
 * Al arrancar mata al agente anterior (pidfile) para no dejar procesos huérfanos en la TV.
 */
public class Agent {
    private static Object im;
    private static Method inject;

    public static void main(String[] args) throws Exception {
        Method getService = Class.forName("android.os.ServiceManager").getMethod("getService", String.class);
        IBinder b = (IBinder) getService.invoke(null, "input");
        Class<?> stub = Class.forName("android.hardware.input.IInputManager$Stub");
        im = stub.getMethod("asInterface", IBinder.class).invoke(null, b);
        inject = im.getClass().getMethod("injectInputEvent", InputEvent.class, int.class);

        killPrevious();
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        String line;
        while ((line = in.readLine()) != null) {
            line = line.trim();
            if (line.isEmpty()) continue;
            String[] p = line.split("\\s+");
            if (p[0].equals("quit")) return;
            String id = p[0];
            try {
                switch (p.length > 1 ? p[1] : "") {
                    case "ping": System.out.println("pong " + id); break;
                    case "k":
                        for (int i = 2; i < p.length; i++) press(Integer.parseInt(p[i]));
                        System.out.println("ok " + id);
                        break;
                    case "kl": longPress(Integer.parseInt(p[2])); System.out.println("ok " + id); break;
                    case "kd": send(KeyEvent.ACTION_DOWN, Integer.parseInt(p[2]), 0, 0, SystemClock.uptimeMillis()); System.out.println("ok " + id); break;
                    case "ku": send(KeyEvent.ACTION_UP, Integer.parseInt(p[2]), 0, 0, SystemClock.uptimeMillis()); System.out.println("ok " + id); break;
                    default: System.out.println("err " + id + " unknown");
                }
            } catch (Throwable t) {
                System.out.println("err " + id + " " + t);
            }
            System.out.flush();
        }
    }

    private static void press(int code) throws Exception {
        long t = SystemClock.uptimeMillis();
        send(KeyEvent.ACTION_DOWN, code, 0, 0, t);
        send(KeyEvent.ACTION_UP, code, 0, 0, t);
    }

    private static void longPress(int code) throws Exception {
        long t = SystemClock.uptimeMillis();
        send(KeyEvent.ACTION_DOWN, code, 0, 0, t);
        send(KeyEvent.ACTION_DOWN, code, 1, KeyEvent.FLAG_LONG_PRESS, t);
        Thread.sleep(600);
        send(KeyEvent.ACTION_UP, code, 0, 0, t);
    }

    private static void send(int action, int code, int repeat, int flags, long downTime) throws Exception {
        KeyEvent e = new KeyEvent(downTime, SystemClock.uptimeMillis(), action, code, repeat, 0,
                KeyCharacterMap.VIRTUAL_KEYBOARD, 0, flags, InputDevice.SOURCE_KEYBOARD);
        inject.invoke(im, e, 0); // 0 = INJECT_INPUT_EVENT_MODE_ASYNC
    }

    /** Un solo agente vivo: si quedó uno huérfano (red caída sin cerrar el stdin), este lo mata al arrancar. */
    private static void killPrevious() {
        java.io.File f = new java.io.File("/data/local/tmp/tclagent.pid");
        try {
            if (f.exists()) {
                String old = new String(java.nio.file.Files.readAllBytes(f.toPath())).trim();
                int pid = Integer.parseInt(old);
                if (pid != android.os.Process.myPid()) android.os.Process.killProcess(pid);
            }
        } catch (Throwable ignored) {}
        try {
            java.io.FileWriter w = new java.io.FileWriter(f);
            w.write(Integer.toString(android.os.Process.myPid()));
            w.close();
        } catch (Throwable ignored) {}
    }
}
