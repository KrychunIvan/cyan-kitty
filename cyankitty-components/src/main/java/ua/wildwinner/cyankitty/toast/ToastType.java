package ua.wildwinner.cyankitty.toast;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum ToastType {
    INFO("toast-info"),
    /** Something is done, maybe with a button to take it back. */
    SUCCESS("toast-success"),
    WARNING("toast-warning"),
    ERROR("toast-error");

    private final String cssClassName;
}
