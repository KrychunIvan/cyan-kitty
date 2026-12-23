package ua.wildwinner.cyankitty.support;

import org.eclipse.jface.action.ActionContributionItem;
import org.eclipse.jface.action.IAction;
import org.eclipse.jface.action.ToolBarManager;
import org.eclipse.swt.SWT;

public class TextToolBarManager extends ToolBarManager {

    public TextToolBarManager() {
        this.setStyle(SWT.FLAT | SWT.WRAP);
    }

    @Override
    public void add(IAction action) {
        ActionContributionItem item = new ActionContributionItem(action);
        item.setMode(ActionContributionItem.MODE_FORCE_TEXT);
        add(item);
    }
}
