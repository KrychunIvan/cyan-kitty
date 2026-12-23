package ua.wildwinner.cyankitty.support;

import org.eclipse.jface.action.Action;
import org.eclipse.jface.action.IAction;
import org.eclipse.jface.resource.ImageDescriptor;
import ua.wildwinner.cyankitty.svg.SvgDescription;
import ua.wildwinner.cyankitty.svg.SvgImageDescriptor;

import java.util.Objects;

public class ActionBuilder {
    private String name;
    private Runnable doAction;
    private int style;
    private ImageDescriptor imageDescriptor;

    private ActionBuilder(String name) {
        assert Objects.nonNull(name);
        this.name = name;
    }

    public ActionBuilder doAction(Runnable doAction) {
        this.doAction = doAction;

        return this;
    }

    public ActionBuilder style(int style) {
        this.style = style;

        return this;
    }

    public ActionBuilder image(ImageDescriptor imageDescriptor) {
        this.imageDescriptor = imageDescriptor;

        return this;
    }

    public ActionBuilder svg(SvgDescription svgDescription) {
        this.imageDescriptor = SvgImageDescriptor.of(svgDescription);

        return this;
    }

    public Action build() {
        Action action = new Action(name, style) {
            @Override
            public void run() {
                doAction.run();
            }
        };
        if (imageDescriptor != null) {
            action.setImageDescriptor(imageDescriptor);
        }
        return action;
    }

    public static ActionBuilder builder(String name) {
        return new ActionBuilder(name);
    }

    public static Action create(String name, Runnable runnable) {
        return new ActionBuilder(name).doAction(runnable).build();
    }

    public static Action create(String name, SvgDescription svgDescription, Runnable runnable) {
        return new ActionBuilder(name).doAction(runnable).svg(svgDescription).build();
    }

    public static Action createToggle(String name, Runnable runnable) {
        return new ActionBuilder(name).style(IAction.AS_CHECK_BOX).doAction(runnable).build();
    }

    public static Action createToggle(String name, SvgDescription svgDescription, Runnable runnable) {
        return new ActionBuilder(name).style(IAction.AS_CHECK_BOX).doAction(runnable).svg(svgDescription).build();
    }
}
