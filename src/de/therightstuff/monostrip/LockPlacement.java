package de.therightstuff.monostrip;

final class LockPlacement {
    // At 560 dpi this starts just beyond the OnePlus 15 carrier label.
    static final int DEFAULT_X_DP = 101;

    static int fit(int count, int left, int end, int padding, int iconWidth) {
        return Math.min(count, Math.max(0, end - left - 2*padding) / iconWidth);
    }
}
