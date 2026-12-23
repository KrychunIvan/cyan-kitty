package ua.wildwinner.cyankitty.toast;

import io.reactivex.Observable;
import io.reactivex.disposables.CompositeDisposable;
import io.reactivex.disposables.Disposable;
import io.reactivex.subjects.PublishSubject;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import ua.wildwinner.cyankitty.support.SwtThreadHelper;

import java.util.*;
import java.util.concurrent.TimeUnit;

/**
 * Toast service: manages queue, display, and lifecycle.
 * Max 3 concurrent toasts, thread-safe via synchronized blocks.
 */
public class ToastService {
    private static final Logger log = LoggerFactory.getLogger(ToastService.class);
    private static final int MAX_CONCURRENT_TOASTS = 3;

    private final Queue<Toast> toastQueue = new LinkedList<>();
    private final Map<String, ToastShellContext> activeToasts = new HashMap<>();
    private final PublishSubject<Toast> toastSubject = PublishSubject.create();
    private final CompositeDisposable compositeDisposable = new CompositeDisposable();

    private static class ToastShellContext {
        final ToastShell shell;
        final Disposable autoHideDisposable;

        ToastShellContext(ToastShell shell, Disposable autoHideDisposable) {
            this.shell = shell;
            this.autoHideDisposable = autoHideDisposable;
        }
    }

    public synchronized void show(Toast toast) {
        if (toast == null || toast.getMessage() == null || toast.getMessage().isEmpty()) {
            log.warn("Cannot show toast: message is null or empty");
            return;
        }

        try {
            toastQueue.offer(toast);
            log.trace("Toast queued: {} (queue size: {})", toast.getId(), toastQueue.size());
            if (activeToasts.size() < MAX_CONCURRENT_TOASTS) {
                displayNextToast();
            }
        } catch (Exception e) {
            log.error("Error showing toast: {}", toast.getId(), e);
        }
    }

    private void displayNextToast() {
        if (toastQueue.isEmpty() || activeToasts.size() >= MAX_CONCURRENT_TOASTS) {
            return;
        }

        Toast toast = toastQueue.poll();
        if (toast == null) {
            return;
        }

        try {
            // Create ToastShell on SWT UI thread
            SwtThreadHelper.asyncCall(() -> {
                try {
                    ToastShell shell = new ToastShell(toast, () -> onToastClosed(toast.getId()), null);
                    Disposable autoHideDisposable = Observable.timer(toast.getDuration(), TimeUnit.MILLISECONDS)
                            .subscribe(
                                    ignore -> onToastAutoHide(toast.getId()),
                                    error -> log.error("Error in toast auto-hide timer: {}", toast.getId(), error)
                            );

                    synchronized (this) {
                        activeToasts.put(toast.getId(), new ToastShellContext(shell, autoHideDisposable));
                        compositeDisposable.add(autoHideDisposable);
                    }
                    toastSubject.onNext(toast);
                    log.trace("Toast displayed: {} (active: {})", toast.getId(), activeToasts.size());
                } catch (Exception e) {
                    log.error("Error displaying toast: {}", toast.getId(), e);
                }
            });
        } catch (Exception e) {
            log.error("Error scheduling toast display: {}", toast.getId(), e);
        }
    }

    private synchronized void onToastAutoHide(String toastId) {
        ToastShellContext context = activeToasts.get(toastId);
        if (context != null) {
            try {
                // Fade out shell on UI thread
                SwtThreadHelper.asyncCall(() -> {
                    try {
                        if (!context.shell.isDisposed()) {
                            context.shell.fadeOut();
                        }
                    } catch (Exception e) {
                        log.error("Error fading out toast shell: {}", toastId, e);
                        try {
                            if (!context.shell.isDisposed()) {
                                context.shell.hideAndDispose();
                            }
                        } catch (Exception e2) {
                            log.error("Error disposing toast after fadeOut failure: {}", toastId, e2);
                        }
                    }
                });
            } catch (Exception e) {
                log.error("Error scheduling toast auto-hide: {}", toastId, e);
            }
            removeToastFromActive(toastId);
        }
    }

    private synchronized void onToastClosed(String toastId) {
        removeToastFromActive(toastId);
    }

    private void removeToastFromActive(String toastId) {
        ToastShellContext context = activeToasts.remove(toastId);
        if (context != null) {
            context.autoHideDisposable.dispose();
            compositeDisposable.remove(context.autoHideDisposable);
            log.trace("Toast removed: {} (remaining: {})", toastId, activeToasts.size());
        }

        if (!toastQueue.isEmpty() && activeToasts.size() < MAX_CONCURRENT_TOASTS) {
            displayNextToast();
        }
    }

    public synchronized void clear() {
        log.trace("Clearing all {} active toasts", activeToasts.size());
        toastQueue.clear();
        for (ToastShellContext context : new ArrayList<>(activeToasts.values())) {
            try {
                // Dispose shells immediately on UI thread (synchronized)
                context.shell.hideAndDispose();
                context.autoHideDisposable.dispose();
                compositeDisposable.remove(context.autoHideDisposable);
            } catch (Exception e) {
                log.error("Error clearing toast", e);
            }
        }
        activeToasts.clear();
    }

    public Observable<Toast> getActiveToasts() {
        return toastSubject.hide();
    }

    public int getMaxConcurrentToasts() {
        return MAX_CONCURRENT_TOASTS;
    }

    public synchronized void dispose() {
        clear();
        compositeDisposable.dispose();
        toastSubject.onComplete();
    }

    public int getActiveCount() {
        return activeToasts.size();
    }

    public int getQueueSize() {
        return toastQueue.size();
    }
}
