------------------------------ MODULE Overlay ------------------------------
EXTENDS Naturals
VARIABLES screen, connected, eligible, window, pending
vars == <<screen,connected,eligible,window,pending>>
Screens == {"off","locked","unlocked"}
Target == IF ~eligible \/ screen = "off" THEN "none"
          ELSE IF screen = "unlocked" THEN "app"
          ELSE IF connected THEN "filtered" ELSE "none"
Init == /\ screen = "off" /\ connected = FALSE /\ eligible = FALSE
        /\ window = "none" /\ pending = FALSE
\* Invalidate the old row before asynchronous rendering, even on rapid relock.
Invalidate == /\ screen' \in Screens /\ connected' \in BOOLEAN /\ eligible' \in BOOLEAN
              /\ window' = "none" /\ pending' = TRUE
Refresh == /\ pending /\ window' = Target /\ pending' = FALSE
           /\ UNCHANGED <<screen,connected,eligible>>
Spec == Init /\ [][Invalidate \/ Refresh]_vars /\ WF_vars(Refresh)
SafeWindow == /\ (window = "app" => screen = "unlocked")
              /\ (window = "filtered" => connected /\ screen = "locked")
              /\ (~eligible \/ screen = "off" => window = "none")
Settles == (<>[] (screen = "unlocked" /\ eligible)) => []<>(window = "app")
=============================================================================
