package ua.wildwinner.cyankitty.support;

import com.sun.jna.Function;
import com.sun.jna.Native;
import com.sun.jna.Pointer;
import com.sun.jna.ptr.PointerByReference;
import com.sun.jna.win32.StdCallLibrary;
import lombok.extern.slf4j.Slf4j;
import org.eclipse.swt.graphics.Rectangle;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.UUID;

/** What of the screen the touch keyboard of Windows (TabTip) covers now. For the UI thread: SWT has started COM there. */
@Slf4j
public class TouchKeyboardArea {

    private static final String FRAMEWORK_INPUT_PANE = "D5120AA3-46BA-44C5-822D-CA8092C1FC72";
    private static final String I_FRAMEWORK_INPUT_PANE = "5752238B-24F0-495A-82F1-2FD593056796";
    private static final int CLSCTX_INPROC_SERVER = 1;
    private static final int RELEASE = 2;
    private static final int LOCATION = 6;

    private interface Ole32 extends StdCallLibrary {
        Ole32 API = Native.load("ole32", Ole32.class);

        int CoCreateInstance(byte[] clsid, Pointer outer, int context, byte[] iid, PointerByReference result);
    }

    private Pointer pane;

    public TouchKeyboardArea() {
        try {
            PointerByReference result = new PointerByReference();
            int code = Ole32.API.CoCreateInstance(guid(FRAMEWORK_INPUT_PANE), null, CLSCTX_INPROC_SERVER, guid(I_FRAMEWORK_INPUT_PANE), result);
            pane = code == 0 ? result.getValue() : null;
            if (pane == null) {
                log.debug("No input pane: {}", Integer.toHexString(code));
            }
        } catch (Throwable t) {
            log.debug("No input pane", t);
        }
    }

    /** False on a Windows that does not tell. */
    public boolean isKnown() {
        return pane != null;
    }

    /** On the display; empty when there is no keyboard. */
    public Rectangle get() {
        int[] sides = new int[4]; // left, top, right, bottom
        if (pane == null || call(LOCATION, pane, sides) != 0) {
            return new Rectangle(0, 0, 0, 0);
        }

        return new Rectangle(sides[0], sides[1], sides[2] - sides[0], sides[3] - sides[1]);
    }

    public void dispose() {
        if (pane != null) {
            call(RELEASE, pane);
            pane = null;
        }
    }

    private int call(int method, Object... arguments) {
        Pointer table = pane.getPointer(0);

        return Function.getFunction(table.getPointer((long) method * Native.POINTER_SIZE), Function.ALT_CONVENTION).invokeInt(arguments);
    }

    /** The first three parts of a GUID lie in memory from the lowest byte, the rest as written. */
    private static byte[] guid(String text) {
        UUID uuid = UUID.fromString(text);
        long high = uuid.getMostSignificantBits();

        return ByteBuffer.allocate(16).order(ByteOrder.LITTLE_ENDIAN)
                .putInt((int) (high >>> 32)).putShort((short) (high >>> 16)).putShort((short) high)
                .order(ByteOrder.BIG_ENDIAN).putLong(uuid.getLeastSignificantBits()).array();
    }
}
