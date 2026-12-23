package ua.wildwinner.cyankitty.card;

import lombok.RequiredArgsConstructor;
import org.eclipse.core.databinding.observable.Realm;
import org.eclipse.swt.widgets.Display;

/** The thread of a display; a program needs no default realm for the sake of a card. */
@RequiredArgsConstructor
class DisplayRealm extends Realm {

    private final Display display;

    @Override
    public boolean isCurrent() {
        return Display.getCurrent() == display;
    }

    @Override
    public void asyncExec(Runnable runnable) {
        display.asyncExec(() -> safeRun(runnable));
    }

    @Override
    protected void syncExec(Runnable runnable) {
        display.syncExec(() -> safeRun(runnable));
    }
}
