package de.therightstuff.monostrip;

public class TintTest {
    private static void check(String line, Boolean expected) {
        if (!java.util.Objects.equals(BarTint.parse(line), expected)) throw new AssertionError(line);
    }
    public static void main(String[] args) {
        String prefix="onSystemBarAttributesChanged displayId=0 appearance=";
        check(prefix+"0 packageName=test",false);
        check(prefix+"8 packageName=test",true);
        check(prefix+"16",false);
        check(prefix+"24",true);
        check(prefix+"-1",true);
        check(prefix+"8x",null);
        check(prefix+"2147483648",null);
        check(prefix.replace("displayId=0","displayId=1")+"8",null);
        check("unrelated appearance=8",null);
        System.out.println("9 event parsing checks passed");
    }
}
