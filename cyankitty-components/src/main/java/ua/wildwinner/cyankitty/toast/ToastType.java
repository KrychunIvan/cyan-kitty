package ua.wildwinner.cyankitty.toast;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum ToastType {
    INFO("toast-info"),
    WARNING("toast-warning"),
    ERROR("toast-error");

    private final String cssClassName;
}
