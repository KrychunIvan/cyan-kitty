package ua.wildwinner.cyankitty.support;

import ua.wildwinner.cyankitty.theme.Styles;
import org.eclipse.swt.SWT;
import org.eclipse.swt.graphics.Point;
import org.eclipse.swt.layout.FormAttachment;
import org.eclipse.swt.layout.FormData;
import org.eclipse.swt.layout.FormLayout;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Control;
import org.eclipse.swt.widgets.Event;
import org.eclipse.swt.widgets.Listener;

import java.util.function.UnaryOperator;


public final class FormDataUtils {
    private FormDataUtils() {
    }

    private static final String KEY_CENTER_W = "FormDataUtils#centerWidth";

    /** Автоцентрирование по собственной prefer-width. */
    public static void bindAutoHCenterPreferred(Control control) {
        Listener updater = e -> {
            if (control.isDisposed()) {
                return;
            }
            int w = control.computeSize(SWT.DEFAULT, SWT.DEFAULT).x;
            Integer old = (Integer) control.getData(KEY_CENTER_W);
            if (old != null && old == w) {
                return;
            }
            control.setData(KEY_CENTER_W, w);

            Object ld = control.getLayoutData();
            FormData formData = (ld instanceof FormData) ? (FormData) ld : new FormData();
            formData.left = new FormAttachment(50, -w / 2);
            formData.right = new FormAttachment(50, (w + 1) / 2);
            control.setLayoutData(formData);

            Composite parent = control.getParent();
            if (parent != null && !parent.isDisposed()) {
                parent.layout(true, true);
            }
        };

        control.addListener(SWT.Paint, updater);
        control.addListener(SWT.Modify, updater);
        control.addListener(SWT.Resize, updater);

        control.addListener(SWT.Dispose, e -> {
            control.removeListener(SWT.Paint, updater);
            control.removeListener(SWT.Modify, updater);
            control.removeListener(SWT.Resize, updater);
        });

        updater.handleEvent(new Event());
    }

    /** Автоцентрирование шириной как у другого контрола (напр. как у numpad). */
    public static void bindAutoHCenterLike(Control target, Control ref) {
        Listener updater = e -> {
            if (target.isDisposed() || ref.isDisposed()) {
                return;
            }
            int w = ref.computeSize(SWT.DEFAULT, SWT.DEFAULT).x;
            Integer old = (Integer) target.getData(KEY_CENTER_W);
            if (old != null && old == w) {
                return;
            }

            target.setData(KEY_CENTER_W, w);
            Object ld = target.getLayoutData();
            FormData formData = (ld instanceof FormData) ? (FormData) ld : new FormData();
            formData.left = new FormAttachment(50, -w / 2);
            formData.right = new FormAttachment(50, (w + 1) / 2);
            target.setLayoutData(formData);

            Composite p = target.getParent();
            if (p != null && !p.isDisposed()) {
                p.layout(true, true);
            }
        };

        ref.addListener(SWT.Paint, updater);
        ref.addListener(SWT.Modify, updater);
        ref.addListener(SWT.Resize, updater);

        target.addListener(SWT.Dispose, e -> {
            ref.removeListener(SWT.Paint, updater);
            ref.removeListener(SWT.Modify, updater);
            ref.removeListener(SWT.Resize, updater);
        });

        updater.handleEvent(new Event());
    }

    public static FormData leftCorner(Control left, Control top, int leftOffset, int topOffset) {
        FormData formData = new FormData();
        formData.left = new FormAttachment(left, leftOffset);
        formData.top = new FormAttachment(top, topOffset);
        return formData;
    }

    public static FormData leftCorner() {
        FormData formData = new FormData();
        formData.left = new FormAttachment(0, 0);
        formData.top = new FormAttachment(0, 0);
        return formData;
    }

    public static FormData fillData() {
        return getBuilder()
                .top(new FormAttachment(0))
                .left(new FormAttachment(0))
                .right(new FormAttachment(100))
                .bottom(new FormAttachment(100))
                .build();
    }

    public static FormLayout getLayoutWithMargin() {
        FormLayout formLayout = new FormLayout();
        formLayout.marginHeight = Styles.pixels("gap");
        formLayout.marginWidth = Styles.pixels("gap");

        return formLayout;
    }

    public static FormLayout getLayoutWithMargin(int marginWidth, int marginHeight) {
        FormLayout formLayout = new FormLayout();
        formLayout.marginWidth = marginWidth;
        formLayout.marginHeight = marginHeight;

        return formLayout;
    }

    public static Builder getBuilder() {
        return new Builder();
    }

    public static class Builder {
        private FormAttachment left;
        private FormAttachment right;
        private FormAttachment top;
        private FormAttachment bottom;

        private Point minSize;

        public Builder() {
        }

        public Builder fillData(int offset) {
            top = new FormAttachment(0, offset);
            left = new FormAttachment(0, offset);
            right = new FormAttachment(100, -offset);
            bottom = new FormAttachment(100, -offset);
            return this;
        }

        public Builder fillData() {
            left = new FormAttachment(0);
            top = new FormAttachment(0);
            right = new FormAttachment(100);
            bottom = new FormAttachment(100);

            return this;
        }

        public Builder leftCorner() {
            left = new FormAttachment(0, 0);
            top = new FormAttachment(0, 0);
            return this;
        }

        public Builder leftCorner(int leftOffset, int topOffset) {
            left = new FormAttachment(0, leftOffset);
            top = new FormAttachment(0, topOffset);
            return this;
        }

        public Builder left(FormAttachment formAttachment) {
            this.left = formAttachment;
            return this;
        }

        public Builder right(FormAttachment formAttachment) {
            this.right = formAttachment;
            return this;
        }

        public Builder top(FormAttachment formAttachment) {
            this.top = formAttachment;
            return this;
        }

        public Builder bottom(FormAttachment formAttachment) {
            this.bottom = formAttachment;
            return this;
        }

        public Builder minSize(int width, int height) {
            minSize = new Point(width, height);
            return this;
        }

        public Builder hcenterWidth(int w) {
            this.left = new FormAttachment(50, -w / 2);
            this.right = new FormAttachment(50, (w + 1) / 2);
            return this;
        }

        public Builder hcenterPreferred(Control control) {
            Point s = control.computeSize(SWT.DEFAULT, SWT.DEFAULT);
            return hcenterWidth(s.x);
        }

        public Builder hcenterLike(Control other) {
            Point s = other.computeSize(SWT.DEFAULT, SWT.DEFAULT);
            return hcenterWidth(s.x);
        }

        public Builder hcenterPreferredAuto(Control control) {
            hcenterPreferred(control);
            FormDataUtils.bindAutoHCenterPreferred(control);
            return this;
        }

        public Builder hcenterLikeAuto(Control control, Control ref) {
            hcenterLike(ref);
            FormDataUtils.bindAutoHCenterLike(control, ref);
            return this;
        }

        public Builder vcenterHeight(int h) {
            this.top = new FormAttachment(50, -h / 2);
            this.bottom = new FormAttachment(50, (h + 1) / 2);
            return this;
        }

        public Builder vcenterPreferred(Control control) {
            Point s = control.computeSize(SWT.DEFAULT, SWT.DEFAULT);
            return vcenterHeight(s.y);
        }

        public Builder vcenterLike(Control other) {
            Point s = other.computeSize(SWT.DEFAULT, SWT.DEFAULT);
            return vcenterHeight(s.y);
        }

        public FormData build() {
            FormData formData = minSize == null ? new FormData() : new FormData(minSize.x, minSize.y);
            formData.left = left;
            formData.right = right;
            formData.top = top;
            formData.bottom = bottom;

            return formData;
        }

        public FormData build(int width, int height) {
            FormData formData = new FormData();
            if (width != -1) {
                formData.width = width;
            }
            if (height != -1) {
                formData.height = height;
            }
            formData.left = left;
            formData.right = right;
            formData.top = top;
            formData.bottom = bottom;

            return formData;
        }

        public FormData build(UnaryOperator<Builder> builderConsumer) {
            Builder builder = new Builder();

            builder.left = this.left;
            builder.right = this.right;
            builder.top = this.top;
            builder.bottom = this.bottom;
            builder.minSize = this.minSize;

            return builderConsumer.apply(builder).build();
        }
    }
}
