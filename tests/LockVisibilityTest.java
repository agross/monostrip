package de.therightstuff.monostrip;

import static de.therightstuff.monostrip.LockVisibility.Result.*;

public class LockVisibilityTest {
    private static final int NONE=-1000, SECRET=-1, PRIVATE=0, PUBLIC=1;
    private static void check(LockVisibility.Result expected, LockVisibility.Result result) {
        if (expected!=result) throw new AssertionError("Expected "+expected+" got "+result);
    }
    public static void main(String[] args) {
        LockVisibility allow=new LockVisibility(true,true,true);
        LockVisibility redact=new LockVisibility(true,false,false);
        LockVisibility disabled=new LockVisibility(false,true,true);
        check(HIDE,disabled.evaluate(PUBLIC,NONE,NONE,4));
        check(HIDE,allow.evaluate(SECRET,NONE,NONE,4));
        check(HIDE,allow.evaluate(PUBLIC,SECRET,NONE,4));
        check(HIDE,allow.evaluate(PRIVATE,NONE,SECRET,4));
        check(HIDE,redact.evaluate(PUBLIC,NONE,NONE,2));
        check(SHOW,allow.evaluate(PUBLIC,NONE,NONE,2));
        check(SHOW,allow.evaluate(PRIVATE,NONE,NONE,3));
        check(REDACT,redact.evaluate(PRIVATE,NONE,NONE,3));
        check(SHOW,redact.evaluate(PUBLIC,NONE,NONE,3));
        check(REDACT,allow.evaluate(PUBLIC,PRIVATE,NONE,3));
        check(REDACT,allow.evaluate(PUBLIC,NONE,PRIVATE,3));
        check(HIDE,allow.evaluate(SECRET,PUBLIC,PUBLIC,3));
        System.out.println("12 lock screen checks passed");
    }
}
