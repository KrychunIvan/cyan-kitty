package ua.wildwinner.cyankitty.builder;

import org.eclipse.swt.events.SelectionAdapter;
import org.eclipse.swt.events.SelectionEvent;
import org.slf4j.Logger;
import ua.wildwinner.cyankitty.utils.functional.ThrowingSupplier;
import ua.wildwinner.cyankitty.utils.functional.VoidCallable;

import java.util.function.BiConsumer;
import java.util.function.Consumer;

public class SelectionAdapterFactory {

    public static SelectionAdapter create(Consumer<SelectionEvent> consumer) {
        return new SelectionAdapter() {
            @Override
            public void widgetSelected(SelectionEvent e) {
                consumer.accept(e);
            }
        };
    }

    public static <T> SelectionAdapter create(T value, Consumer<? super T> consumer) {
        return new SelectionAdapter() {
            @Override
            public void widgetSelected(SelectionEvent e) {
                consumer.accept(value);
            }
        };
    }

    public static <T> SelectionAdapter create(T value, BiConsumer<? super T, SelectionEvent> consumer) {
        return new SelectionAdapter() {
            @Override
            public void widgetSelected(SelectionEvent e) {
                consumer.accept(value, e);
            }
        };
    }

    public static SelectionAdapter createExceptionHandle(VoidCallable supplier) {
        return new SelectionAdapter() {
            @Override
            public void widgetSelected(SelectionEvent evt) {
                try {
                    supplier.call();
                } catch (Exception e) {
                    throw new RuntimeException(e);
                }
            }
        };
    }

    public static SelectionAdapter createExceptionLog(Logger log, VoidCallable supplier) {
        return new SelectionAdapter() {
            @Override
            public void widgetSelected(SelectionEvent e) {
                try {
                    supplier.call();
                } catch (Exception ex) {
                    log.error("", ex);
                }
            }
        };
    }

    public static SelectionAdapter createExceptionHandle(ThrowingSupplier<?> supplier) {
        return new SelectionAdapter() {
            @Override
            public void widgetSelected(SelectionEvent e) {
                supplier.get();
            }
        };
    }

}
