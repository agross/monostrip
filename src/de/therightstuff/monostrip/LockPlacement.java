package de.therightstuff.monostrip;

final class LockPlacement {
    // At 560 dpi this starts just beyond the OnePlus 15 carrier label.
    static final int DEFAULT_X_DP = 101;

    // Transparent auto placement starts at the first icon box. Manual and pill
    // layouts retain their padded cells so existing offsets keep their meaning.
    record Row(int padding, int cell, int spacing) {
        static Row create(boolean automatic, boolean pill, int padding, int size, int stride) {
            return automatic && !pill ? new Row(0,size,stride-size) : new Row(padding,stride,0);
        }

        int width(int count) {
            return 2*padding + count*cell + Math.max(0,count-1)*spacing;
        }

        int fit(int count,int left,int end) {
            int available=Math.max(0,end-left-2*padding);
            return Math.min(count,(available+spacing)/(cell+spacing));
        }
    }
}
