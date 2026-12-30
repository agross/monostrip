package de.therightstuff.monostrip;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

public final class Replay {
    public static void main(String[] args) throws Exception {
        Set<String> seen = new HashSet<>();
        for (String state : Files.readString(Path.of(args[0])).split("State [0-9]+:")) {
            if (state.isBlank()) continue;
            Map<String,String> values = new HashMap<>();
            for (String line : state.lines().filter(s -> s.startsWith("/\\ ")).toList()) {
                String[] pair = line.substring(3).split(" = ", 2);
                values.put(pair[0], pair[1].replace("<<","").replace(">>","").replace("\"",""));
            }
            String prefs = values.get("prefs");
            String visibility = values.get("visibility");
            int importance = Integer.parseInt(values.get("importance"));
            seen.add(prefs + "/" + visibility + "/" + importance);
            String[] p = prefs.split(", ");
            int[] v = Arrays.stream(visibility.split(", ")).mapToInt(Integer::parseInt).toArray();
            LockVisibility policy = new LockVisibility(Boolean.parseBoolean(p[0]),
                Boolean.parseBoolean(p[1]), Boolean.parseBoolean(p[2]));
            var actual = policy.evaluate(v[0], v[1], v[2], importance);
            if (!actual.name().equals(values.get("result")))
                throw new AssertionError("Kotlin returned " + actual + " for TLC state " + state);
        }
        if (seen.size() != 768) throw new AssertionError("Expected 768 inputs, got " + seen.size());
        System.out.println("All 768 lock policy inputs agree with Kotlin");
    }
}
