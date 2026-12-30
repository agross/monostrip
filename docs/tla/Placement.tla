----------------------------- MODULE Placement -----------------------------
EXTENDS Naturals
VARIABLES mode, pending, reading, stale, applied, rotation
Rotations == {"portrait", "left", "right"}
Modes == {"manual","locked","unlocked"}
Init == /\ rotation = "portrait"
        /\ mode = "manual" /\ pending = "none" /\ reading = "none"
        /\ stale = FALSE /\ applied = "none"
\* Refresh requests replace pending clock reads. An in-flight result becomes stale.
Change == /\ mode' \in Modes
          /\ rotation' \in Rotations
          /\ pending' = IF mode' = "manual" THEN "none" ELSE "both"
          /\ stale' = (reading # "none")
          /\ applied' = "none"
          /\ UNCHANGED reading
Minute == /\ mode = "unlocked" /\ pending = "none" /\ reading = "none"
          /\ pending' = "clock" /\ UNCHANGED <<mode,reading,stale,applied,rotation>>
Start == /\ pending # "none" /\ reading = "none"
         /\ reading' = pending /\ pending' = "none"
         /\ UNCHANGED <<mode,stale,applied,rotation>>
Finish == /\ reading # "none"
          /\ applied' = IF stale THEN "none" ELSE reading
          /\ reading' = "none" /\ stale' = FALSE
          /\ UNCHANGED <<mode,pending,rotation>>
Next == Change \/ Minute \/ Start \/ Finish
FlipClears == [][(rotation' # rotation) => (applied' = "none" /\ (reading # "none" => stale'))]_rotation
ManualStops == mode = "manual" => pending = "none" /\ applied = "none"
ClockOnlyUnlocked == (applied = "clock" \/ pending = "clock") => mode = "unlocked"
ReplaceStale == (stale /\ mode # "manual") => pending = "both"
=============================================================================
