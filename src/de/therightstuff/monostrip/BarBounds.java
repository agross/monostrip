package de.therightstuff.monostrip;

import java.io.*;
import java.util.ArrayDeque;
import java.util.regex.*;

// Only retain geometry from the two left-hand SystemUI containers.
final class BarBounds {
    record Edge(int right, int limit) {}
    record Layout(Edge unlocked, Edge locked) {}
    private record Parent(int indent, int x, boolean visible) {}
    private static final Pattern VIEW = Pattern.compile(
        "^( +)[\\w.$]+\\{\\w+ ([VIG])\\S* \\S+ (\\d+),-?\\d+-(\\d+),-?\\d+ ");
    private static final Pattern ID = Pattern.compile(" app:id/(\\w+) ");

    static Layout read(BufferedReader in,int width) throws IOException {
        Edge unlocked=null, locked=null;
        ArrayDeque<Parent> parents=new ArrayDeque<>();
        boolean lock=false;
        int limit=0, start=0, right=0;
        for (String line; (line=in.readLine())!=null;) {
            if (parents.isEmpty() && !line.contains("app:id/status_bar_start_side_container ")
                && !line.contains("app:id/keyguard_status_bar_contents ")) continue;
            Matcher view=VIEW.matcher(line);
            if (!view.find()) continue;
            int indent=view.end(1);
            while (!parents.isEmpty() && parents.peek().indent()>=indent) parents.pop();
            Matcher id=ID.matcher(line);
            String name=id.find()?id.group(1):"";
            int x=Integer.parseInt(view.group(3)), end=Integer.parseInt(view.group(4));
            boolean visible=view.group(2).equals("V") && !line.contains(" alpha=0.0 ");
            if (name.equals("status_bar_start_side_container") || name.equals("keyguard_status_bar_contents")) {
                parents.clear();
                if (end<=x || end>width || !visible) continue;
                lock=name.equals("keyguard_status_bar_contents");
                limit=end;
                right=start=x;
                parents.push(new Parent(indent,x,true));
                continue;
            }
            if (parents.isEmpty()) continue;
            Parent parent=parents.peek();
            visible &= parent.visible();
            parents.push(new Parent(indent,parent.x()+x,visible));
            if (!lock && name.equals("status_bar_start_side_content"))
                start=right=parent.x()+x;
            boolean label=lock ? name.equals("keyguard_carrier_text") || name.equals("keyguard_status_bar_clock")
                               : name.equals("clock") || name.equals("operator_name");
            if (!label) continue;
            if (visible && end>x) right=Math.max(right,parent.x()+end);
            if (right>limit || start>=limit) continue;
            // A hidden clock frees its slot. Missing hierarchy data is unknown, not hidden.
            if (lock) locked=new Edge(right,limit);
            else if (name.equals("clock")) unlocked=new Edge(right,limit);
        }
        return new Layout(unlocked,locked);
    }
}
