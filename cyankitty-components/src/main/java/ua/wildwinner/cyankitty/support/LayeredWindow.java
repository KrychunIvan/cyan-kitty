package ua.wildwinner.cyankitty.support;

import com.sun.jna.Native;
import com.sun.jna.Pointer;
import com.sun.jna.ptr.IntByReference;
import com.sun.jna.ptr.PointerByReference;
import com.sun.jna.win32.StdCallLibrary;
import com.sun.jna.win32.W32APIOptions;
import lombok.extern.slf4j.Slf4j;
import org.eclipse.swt.widgets.Shell;

/**
 * Shows a shell as a picture with a transparency of its own in every pixel: smooth corners, a soft shadow. The system
 * keeps the picture and lays it over whatever is under the window at the moment. The controls in the shell are not
 * painted any more, but are still tapped.
 */
@Slf4j
public class LayeredWindow {

    private static final int GWL_EXSTYLE = -20;
    private static final int WS_EX_LAYERED = 0x80000;
    private static final int ULW_ALPHA = 2;
    private static final int AC_SRC_ALPHA = 1;

    private interface User32 extends StdCallLibrary {
        User32 API = Native.load("user32", User32.class, W32APIOptions.DEFAULT_OPTIONS);

        int GetWindowLong(Pointer hwnd, int index);

        int SetWindowLong(Pointer hwnd, int index, int value);

        boolean UpdateLayeredWindow(Pointer hwnd, Pointer screen, int[] position, int[] size, Pointer source, int[] from,
                                    int key, IntByReference blend, int flags);
    }

    private interface Gdi32 extends StdCallLibrary {
        Gdi32 API = Native.load("gdi32", Gdi32.class);

        Pointer CreateCompatibleDC(Pointer hdc);

        Pointer CreateDIBSection(Pointer hdc, int[] header, int usage, PointerByReference bits, Pointer section, int offset);

        Pointer SelectObject(Pointer hdc, Pointer object);

        boolean DeleteObject(Pointer object);

        boolean DeleteDC(Pointer hdc);
    }

    private final Shell shell;
    private final int[] pixels;
    private final int width;

    /** @param pixels ARGB of the whole shell, line by line, the colours already multiplied by the alpha */
    public LayeredWindow(Shell shell, int[] pixels, int width) {
        this.shell = shell;
        this.pixels = pixels;
        this.width = width;
    }

    /**
     * @param alpha of the whole window, 255 is as in the picture
     * @return false when the system refuses, the shell paints itself as usual then
     */
    public boolean show(int alpha) {
        try {
            Pointer hwnd = WindowShadow.handle(shell);
            int style = User32.API.GetWindowLong(hwnd, GWL_EXSTYLE);
            User32.API.SetWindowLong(hwnd, GWL_EXSTYLE, style | WS_EX_LAYERED);
            boolean done = update(hwnd, alpha);
            if (!done) {
                User32.API.SetWindowLong(hwnd, GWL_EXSTYLE, style & ~WS_EX_LAYERED);
            }
            return done;
        } catch (Throwable t) {
            log.debug("No layered windows", t);
            return false;
        }
    }

    private boolean update(Pointer hwnd, int alpha) {
        int height = pixels.length / width;
        int[] header = {40, width, -height, 1 | 32 << 16, 0, 0, 0, 0, 0, 0}; // from top to bottom, 32 bits a pixel
        PointerByReference bits = new PointerByReference();
        Pointer hdc = Gdi32.API.CreateCompatibleDC(null);
        Pointer bitmap = Gdi32.API.CreateDIBSection(hdc, header, 0, bits, null, 0);
        if (bitmap == null) {
            Gdi32.API.DeleteDC(hdc);
            return false;
        }
        bits.getValue().write(0, pixels, 0, pixels.length);
        Pointer before = Gdi32.API.SelectObject(hdc, bitmap);
        boolean done = User32.API.UpdateLayeredWindow(hwnd, null, null, new int[]{width, height}, hdc, new int[]{0, 0}, 0,
                new IntByReference(alpha << 16 | AC_SRC_ALPHA << 24), ULW_ALPHA);
        Gdi32.API.SelectObject(hdc, before);
        Gdi32.API.DeleteObject(bitmap);
        Gdi32.API.DeleteDC(hdc);
        return done;
    }
}
