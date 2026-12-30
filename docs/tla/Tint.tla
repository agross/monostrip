------------------------------- MODULE Tint --------------------------------
EXTENDS Naturals
VARIABLES source, readers, visible, permitted, notice, interval, confirmed
Sources == {"logs","shizuku","poll","manual","pill"}
Events == {"logs","shizuku"}
Intervals == {200,800,1200,5000}
Init == /\ source = "manual" /\ readers = {} /\ visible = FALSE
        /\ permitted = FALSE /\ notice = FALSE /\ interval = 800 /\ confirmed = FALSE
\* visible means an unlocked, interactive row. Permission includes consent
\* for events or both DUMP and notification availability for polling.
Select == /\ source' \in Sources /\ visible' \in BOOLEAN /\ permitted' \in BOOLEAN
          /\ readers' = {} /\ notice' = FALSE /\ confirmed' = FALSE
          /\ UNCHANGED interval
Start == /\ permitted /\ (source \in Events \/ (source = "poll" /\ visible))
         /\ readers' = {source} /\ notice' = (source = "poll")
         /\ UNCHANGED <<source,visible,permitted,interval,confirmed>>
Event == /\ readers \cap Events # {} /\ confirmed' = TRUE
         /\ UNCHANGED <<source,readers,visible,permitted,notice,interval>>
Adjust == /\ interval' \in Intervals
          /\ UNCHANGED <<source,readers,visible,permitted,notice,confirmed>>
Stop == /\ readers' = {} /\ notice' = FALSE /\ confirmed' = FALSE
        /\ source' = IF source = "logs" THEN "logs" ELSE "manual"
        /\ UNCHANGED <<visible,permitted,interval>>
Next == Select \/ Start \/ Event \/ Adjust \/ Stop
Exclusive == readers = {} \/ (permitted /\ readers = {source})
Disclosed == (notice = ("poll" \in readers)) /\ (notice => visible)
ValidSession == /\ (confirmed => readers \cap Events # {})
                /\ (source \in {"manual","pill"} => readers = {})
                /\ interval \in 200..5000 /\ interval % 100 = 0
=============================================================================
