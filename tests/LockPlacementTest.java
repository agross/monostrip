package de.therightstuff.monostrip;

public class LockPlacementTest {
    static void check(int expected, int actual) {
        if (actual != expected) throw new AssertionError(actual);
    }
    public static void main(String[] args) {
        int left=Math.round(LockPlacement.DEFAULT_X_DP*3.5f);
        check(354,left);
        check(3,LockPlacement.fit(8,left,583,18,63));
        check(1,LockPlacement.fit(1,left,583,18,63));
        check(0,LockPlacement.fit(4,500,583,18,63));
        check(3,LockPlacement.fit(4,left,579,18,63));
        check(2,LockPlacement.fit(4,left,578,18,63));
        check(4,LockPlacement.fit(4,left,1272,18,63));
        System.out.println("7 placement checks passed");
    }
}
