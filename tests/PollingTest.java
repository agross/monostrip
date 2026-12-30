package de.therightstuff.monostrip;

import java.io.*;
import java.util.Objects;

public class PollingTest {
    static void check(String lines,int center,Boolean expected) throws IOException {
        Boolean result=Polling.parse(new BufferedReader(new StringReader(lines)),center);
        if (!Objects.equals(result,expected)) throw new AssertionError(result);
    }
    public static void main(String[] args) throws IOException {
        String regions="mLastStatusBarAppearanceRegions=\n"+
            "AppearanceRegion{LIGHT_STATUS_BARS bounds=[0,0][600,2772]}\n"+
            "AppearanceRegion{ bounds=[600,0][1272,2772]}\n";
        check(regions,300,true);
        check(regions,600,false);
        check(regions,1272,null);
        check("mLastStatusBarAppearanceRegions=\nother",0,null);
        System.out.println("4 polling checks passed");
    }
}
