package ua.wildwinner.cyankitty.support;

import org.eclipse.swt.SWTException;
import org.eclipse.swt.widgets.Display;

import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.function.Supplier;

public final class SwtThreadHelper {
    private SwtThreadHelper() {
    }

    public static <T> CompletableFuture<T> asyncCall(Callable<T> callable) {
        Display d = Display.getDefault();
        CompletableFuture<T> ret = new CompletableFuture<>();
        d.asyncExec(() -> {
            try {
                T result = callable.call();
                ret.complete(result);
            } catch (Throwable e) {
                ret.completeExceptionally(e);
            }
        });
        return ret;
    }

    public static CompletableFuture<Boolean> asyncCall(Runnable runnable) {
        CompletableFuture<Boolean> ret = new CompletableFuture<>();
        Display.getDefault().asyncExec(() -> {
            try {
                runnable.run();
                ret.complete(true);
            } catch (Throwable e) {
                ret.completeExceptionally(e);
            }
        });
        return ret;
    }

    public static Executor asyncExecutor() {
        return Display.getDefault()::asyncExec;
    }

    public static <T> CompletableFuture<T> asyncSupply(Supplier<T> q) {
        Display d = Display.getDefault();
        CompletableFuture<T> ret = new CompletableFuture<>();
        d.asyncExec(() -> {
            try {
                T result = q.get();
                ret.complete(result);
            } catch (Throwable e) {
                ret.completeExceptionally(e);
            }
        });
        return ret;
    }


    public static Executor syncExecutor() {
        return Display.getDefault()::syncExec;
    }

    public static <T> T syncSupply(Supplier<T> q) throws SWTException {
        Display d = Display.getDefault();
        @SuppressWarnings("unchecked")
        T[] ret = (T[]) new Object[]{null};
        d.syncExec(() -> {
            ret[0] = q.get();
        });
        return ret[0];
    }
}
