----------------------------- MODULE Placement -----------------------------
EXTENDS Naturals
VARIABLES mode, pending, reading, stale, applied
Modes == {"manual","locked","unlocked"}
Init == /\ mode = "manual" /\ pending = "none" /\ reading = "none"
        /\ stale = FALSE /\ applied = "none"
\* Refresh requests replace pending clock reads. An in-flight result becomes stale.
Change == /\ mode' \in Modes
          /\ pending' = IF mode' = "manual" THEN "none" ELSE "both"
          /\ stale' = (reading # "none")
          /\ applied' = "none"
          /\ UNCHANGED reading
Minute == /\ mode = "unlocked" /\ pending = "none" /\ reading = "none"
          /\ pending' = "clock" /\ UNCHANGED <<mode,reading,stale,applied>>
Start == /\ pending # "none" /\ reading = "none"
         /\ reading' = pending /\ pending' = "none"
         /\ UNCHANGED <<mode,stale,applied>>
Finish == /\ reading # "none"
          /\ applied' = IF stale THEN "none" ELSE reading
          /\ reading' = "none" /\ stale' = FALSE
          /\ UNCHANGED <<mode,pending>>
Next == Change \/ Minute \/ Start \/ Finish
ManualStops == mode = "manual" => pending = "none" /\ applied = "none"
ClockOnlyUnlocked == (applied = "clock" \/ pending = "clock") => mode = "unlocked"
ReplaceStale == (stale /\ mode # "manual") => pending = "both"
=============================================================================
