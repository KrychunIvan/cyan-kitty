package ua.wildwinner.cyankitty.support;

import com.sun.jna.Native;
import com.sun.jna.Pointer;
import com.sun.jna.ptr.IntByReference;
import com.sun.jna.win32.StdCallLibrary;
import lombok.extern.slf4j.Slf4j;
import org.eclipse.swt.SWT;
import org.eclipse.swt.widgets.Shell;

/**
 * The soft shadow of the system around a window without a title. Windows 11 rounds the corners as well, older ones
 * keep them square. A {@code SWT.TOOL} has a hard shadow of its own there and gets no other.
 */
@Slf4j
public final class WindowShadow {

    private static final int DWMWA_NCRENDERING_POLICY = 2;
    private static final int DWMNCRP_ENABLED = 2;
    private static final int DWMWA_WINDOW_CORNER_PREFERENCE = 33;
    private static final int DWMWCP_ROUND = 2;
    private static final DwmApi DWM = load();

    private interface DwmApi extends StdCallLibrary {
        int DwmSetWindowAttribute(Pointer hwnd, int attribute, IntByReference value, int size);

        /** @param margins left, right, top, bottom */
        int DwmExtendFrameIntoClientArea(Pointer hwnd, int[] margins);
    }

    private WindowShadow() {
    }

    private static DwmApi load() {
        try {
            return Native.load("dwmapi", DwmApi.class);
        } catch (Throwable t) {
            log.debug("dwmapi is unavailable, windows have no shadow", t);
            return null;
        }
    }

    /** For a window that is white above. */
    public static void add(Shell shell) {
        add(shell, SWT.TOP);
    }

    /** @param whiteSide SWT.TOP or SWT.RIGHT, where a white line one pixel thick is not noticed */
    public static void add(Shell shell, int whiteSide) {
        if (DWM == null) {
            return;
        }
        try {
            Pointer hwnd = handle(shell);
            if (set(hwnd, DWMWA_WINDOW_CORNER_PREFERENCE, DWMWCP_ROUND) || (shell.getStyle() & SWT.TOOL) != 0) {
                return; // on Windows 11 the shadow comes with the corners
            }
            set(hwnd, DWMWA_NCRENDERING_POLICY, DWMNCRP_ENABLED);
            // There is no shadow without a frame. It takes one line of the window, which turns white.
            boolean right = whiteSide == SWT.RIGHT;
            DWM.DwmExtendFrameIntoClientArea(hwnd, new int[]{0, right ? 1 : 0, right ? 0 : 1, 0});
        } catch (Throwable t) {
            log.debug("DWM gives no shadow", t);
        }
    }

    /** Read by reflection: it is an int in the 32-bit SWT and a long in the 64-bit one. */
    static Pointer handle(Shell shell) throws ReflectiveOperationException {
        return new Pointer(((Number) shell.getClass().getField("handle").get(shell)).longValue());
    }

    private static boolean set(Pointer hwnd, int attribute, int value) {
        return DWM.DwmSetWindowAttribute(hwnd, attribute, new IntByReference(value), Integer.BYTES) == 0;
    }
}
