package app.morphe.extension.newx.misc;

import java.util.List;

/** Piko leaves the original actions intact when its inline download patch is absent. */
public final class InlineDownloadButton {
    private InlineDownloadButton() {}

    public static List<?> addAction(List<?> actions, Object presenter) {
        return actions;
    }
}
