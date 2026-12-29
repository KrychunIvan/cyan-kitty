package ua.wildwinner.cyankitty.toast;

import io.reactivex.Observable;
import org.eclipse.swt.widgets.Display;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import ua.wildwinner.cyankitty.support.SwtThreadHelper;

/**
 * Toast facade (entry point).
 * <p>
 * Thread-safe API for displaying toast notifications.
 * Usage: Toasts.info(), success(), warning(), error()
 */
public final class Toasts {
    private static final Logger log = LoggerFactory.getLogger(Toasts.class);
    private static final Object LOCK = new Object();
    private static volatile ToastService service;

    public static final int DURATION_INFO = 3000;
    public static final int DURATION_WARNING = 5000;
    public static final int DURATION_ERROR = 5000;

    private Toasts() {
    }

    private static boolean isUIThread() {
        try {
            Display display = Display.getCurrent();
            return display != null;
        } catch (Exception e) {
            return false;
        }
    }

    private static ToastService getService() {
        if (service == null) {
            synchronized (LOCK) {
                if (service == null) {
                    service = new ToastService();
                    log.debug("Toast service initialized");
                }
            }
        }
        return service;
    }

    private static Toast of(String message, ToastType type, int duration) {
        return Toast.builder()
            .message(message)
            .type(type)
            .duration(duration)
            .build();
    }

    public static void info(String message) {
        show(of(message, ToastType.INFO, DURATION_INFO));
    }

    public static void success(String message) {
        show(of(message, ToastType.SUCCESS, DURATION_INFO));
    }

    public static void warning(String message) {
        show(of(message, ToastType.WARNING, DURATION_WARNING));
    }

    public static void error(String message) {
        show(of(message, ToastType.ERROR, DURATION_ERROR));
    }

    public static void show(Toast toast) {
        if (toast == null) {
            log.warn("Cannot show null toast");
            return;
        }

        try {
            if (isUIThread()) {
                getService().show(toast);
            } else {
                SwtThreadHelper.asyncExecutor().execute(() -> getService().show(toast));
            }
        } catch (Exception e) {
            log.error("Error showing toast", e);
        }
    }

    public static void clear() {
        if (service != null) {
            try {
                if (isUIThread()) {
                    service.clear();
                } else {
                    SwtThreadHelper.syncExecutor().execute(service::clear);
                }
            } catch (Exception e) {
                log.error("Error clearing toasts", e);
            }
        }
    }

    public static Toast.ToastBuilder builder() {
        return Toast.builder();
    }

    public static Observable<Toast> getActiveToasts() {
        return getService().getActiveToasts();
    }

    public static void dispose() {
        if (service != null) {
            try {
                if (isUIThread()) {
                    service.dispose();
                } else {
                    SwtThreadHelper.asyncExecutor().execute(service::dispose);
                }
                service = null;
            } catch (Exception e) {
                log.error("Error disposing toast service", e);
            }
        }
    }
}
