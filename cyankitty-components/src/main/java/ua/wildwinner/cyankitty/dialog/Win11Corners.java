package ua.wildwinner.cyankitty.dialog;

import com.sun.jna.Native;
import com.sun.jna.Pointer;
import com.sun.jna.ptr.IntByReference;
import com.sun.jna.win32.StdCallLibrary;
import lombok.extern.slf4j.Slf4j;
import org.eclipse.swt.widgets.Shell;

/**
 * Asks DWM to round a window without a title the way Windows 11 rounds its own, with the shadow of the system.
 * Windows 10 and older refuse, the window keeps its square corners.
 */
@Slf4j
final class Win11Corners {

    private static final int DWMWA_WINDOW_CORNER_PREFERENCE = 33;
    private static final int DWMWCP_ROUND = 2;
    private static final DwmApi DWM = load();

    private interface DwmApi extends StdCallLibrary {
        int DwmSetWindowAttribute(Pointer hwnd, int attribute, IntByReference value, int size);
    }

    private Win11Corners() {
    }

    private static DwmApi load() {
        try {
            return Native.load("dwmapi", DwmApi.class);
        } catch (Throwable t) {
            log.debug("dwmapi is unavailable, dialogs keep square corners", t);
            return null;
        }
    }

    /** The handle is read by reflection: it is an int in the 32-bit SWT and a long in the 64-bit one. */
    static void round(Shell shell) {
        if (DWM == null) {
            return;
        }
        try {
            long handle = ((Number) shell.getClass().getField("handle").get(shell)).longValue();
            DWM.DwmSetWindowAttribute(new Pointer(handle), DWMWA_WINDOW_CORNER_PREFERENCE,
                    new IntByReference(DWMWCP_ROUND), Integer.BYTES);
        } catch (Throwable t) {
            log.debug("DWM corner preference failed", t);
        }
    }
}
