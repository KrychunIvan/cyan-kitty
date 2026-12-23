package ua.wildwinner.cyankitty.toast;

import lombok.Builder;
import lombok.Getter;
import org.eclipse.swt.graphics.Image;

import java.util.UUID;

@Getter
@Builder
public class Toast {
    private final String id;
    private final String message;
    private final int duration;
    private final ToastType type;
    private final Image icon;

    public static class ToastBuilder {
        public Toast build() {
            if (id == null) {
                id = UUID.randomUUID().toString();
            }
            return new Toast(id, message, duration, type, icon);
        }
    }
}
