------------------------------ MODULE Overlay ------------------------------
EXTENDS Naturals
VARIABLES screen, connected, eligible, barVisible, window, pending, registered
vars == <<screen,connected,eligible,barVisible,window,pending,registered>>
Screens == {"off","locked","unlocked"}
Target == IF ~eligible \/ screen = "off" THEN "none"
          ELSE IF screen = "unlocked" THEN (IF barVisible THEN "app" ELSE "none")
          ELSE IF connected THEN "filtered" ELSE "none"
Init == /\ screen = "off" /\ connected = FALSE /\ eligible = FALSE
        /\ barVisible = FALSE /\ window = "none" /\ pending = FALSE /\ registered = FALSE
\* Invalidate the old row before asynchronous rendering, even on rapid relock.
Invalidate == /\ screen' \in Screens /\ connected' \in BOOLEAN /\ eligible' \in BOOLEAN
              /\ barVisible' \in BOOLEAN /\ window' = "none" /\ pending' = TRUE /\ registered' = FALSE
\* A second refresh updates the registered row before its first frame.
Refresh == /\ pending /\ registered' = (Target # "none") /\ pending' = FALSE
           /\ UNCHANGED <<screen,connected,eligible,barVisible,window>>
RefreshAgain == /\ registered /\ window = "none" /\ ~pending
                /\ pending' = TRUE
                /\ UNCHANGED <<screen,connected,eligible,barVisible,window,registered>>
Attach == /\ registered /\ window = "none" /\ window' = Target
          /\ UNCHANGED <<screen,connected,eligible,barVisible,pending,registered>>
Spec == Init /\ [][Invalidate \/ Refresh \/ RefreshAgain \/ Attach]_vars
        /\ WF_vars(Refresh) /\ SF_vars(Attach)
Registration == /\ (registered => Target # "none")
                /\ (window # "none" => registered)
                /\ (~pending /\ Target # "none" => registered)
SafeWindow == /\ (window = "app" => screen = "unlocked")
              /\ (window = "filtered" => connected /\ screen = "locked")
              /\ (~eligible \/ screen = "off" => window = "none")
BarHidden == screen = "unlocked" /\ ~barVisible => window = "none"
LockedSettles == (<>[] (screen = "locked" /\ connected /\ eligible)) => []<>(window = "filtered")
Settles == (<>[] (screen = "unlocked" /\ eligible /\ barVisible)) => []<>(window = "app")
=============================================================================
