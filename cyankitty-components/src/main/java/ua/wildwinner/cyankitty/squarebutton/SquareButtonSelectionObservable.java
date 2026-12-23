package ua.wildwinner.cyankitty.squarebutton;

import org.eclipse.core.databinding.observable.Diffs;
import org.eclipse.core.databinding.observable.Realm;
import org.eclipse.core.databinding.observable.value.AbstractObservableValue;
import org.eclipse.swt.SWT;
import org.eclipse.swt.widgets.Event;
import org.eclipse.swt.widgets.Listener;
import ua.wildwinner.cyankitty.squarebutton.SquareButton;

import java.util.Objects;

public final class SquareButtonSelectionObservable extends AbstractObservableValue<Boolean> {
    private final SquareButton button;
    private final Listener selListener;

    private boolean cached;
    private boolean updatingProgrammatically = false;

    public SquareButtonSelectionObservable(SquareButton button) {
        super(Realm.getDefault());
        this.button = button;
        this.cached = safeGet();

        this.selListener = this::handleEvent;
        button.addListener(SWT.Selection, selListener);
        button.addListener(SWT.Dispose, e -> button.removeListener(SWT.Selection, selListener));
    }

    private void handleEvent(Event e) {
        if (updatingProgrammatically) {
            return;
        }
        boolean now = safeGet();
        if (!Objects.equals(cached, now)) {
            fireValueChange(Diffs.createValueDiff(cached, now));
            cached = now;
        }
    }

    private boolean safeGet() {
        return !button.isDisposed() && button.getSelection();
    }

    @Override
    public Object getValueType() {
        return Boolean.TYPE;
    }

    @Override
    protected Boolean doGetValue() {
        return safeGet();
    }

    @Override
    protected void doSetValue(Boolean value) {
        boolean newVal = Boolean.TRUE.equals(value);
        boolean oldVal = cached;

        if (Objects.equals(oldVal, newVal)) {
            return;
        }

        updatingProgrammatically = true;
        try {
            if (!button.isDisposed()) {
                button.setSelection(newVal);
            }
            cached = newVal;
        } finally {
            updatingProgrammatically = false;
        }

        fireValueChange(Diffs.createValueDiff(oldVal, newVal));
    }

    @Override
    public synchronized void dispose() {
        if (!button.isDisposed()) {
            button.removeListener(SWT.Selection, selListener);
        }
        super.dispose();
    }
}
