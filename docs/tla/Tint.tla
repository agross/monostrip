------------------------------- MODULE Tint --------------------------------
EXTENDS Naturals
VARIABLES source, readers, visible, permitted, notice, interval, confirmed, sample
Sources == {"logs","shizuku","poll","manual","pill"}
Events == {"logs","shizuku"}
Intervals == {200,800,1200,5000}
Init == /\ sample = "none"
        /\ source = "manual" /\ readers = {} /\ visible = FALSE
        /\ permitted = FALSE /\ notice = FALSE /\ interval = 800 /\ confirmed = FALSE
\* visible means an unlocked, interactive row. Permission includes consent
\* for events or both DUMP and notification availability for polling.
Select == /\ sample' = "none"
          /\ source' \in Sources /\ visible' \in BOOLEAN /\ permitted' \in BOOLEAN
          /\ readers' = {} /\ notice' = FALSE /\ confirmed' = FALSE
          /\ UNCHANGED interval
Start == /\ permitted /\ (source \in Events \/ (source = "poll" /\ visible))
         /\ readers' = {source} /\ notice' = (source = "poll")
         /\ UNCHANGED <<source,visible,permitted,interval,confirmed,sample>>
Event == /\ readers \cap Events # {} /\ confirmed' = TRUE
         /\ UNCHANGED <<source,readers,visible,permitted,notice,interval,sample>>
Adjust == /\ interval' \in Intervals
          /\ UNCHANGED <<source,readers,visible,permitted,notice,confirmed,sample>>
Stop == /\ sample' = "none"
        /\ readers' = {} /\ notice' = FALSE /\ confirmed' = FALSE
        /\ source' = IF source = "logs" THEN "logs" ELSE "manual"
        /\ UNCHANGED <<visible,permitted,interval>>
Session == <<source,readers,visible,permitted,notice,interval,confirmed>>
Read == /\ "poll" \in readers /\ sample \in {"none", "applied"} /\ sample' = "pending"
        /\ UNCHANGED Session
Move == /\ sample' = IF sample = "pending" THEN "stale" ELSE sample
        /\ UNCHANGED Session
Finish == /\ sample \in {"pending", "stale"}
          /\ sample' = IF sample = "pending" THEN "applied" ELSE "none"
          /\ UNCHANGED Session
Next == Select \/ Start \/ Event \/ Adjust \/ Stop \/ Read \/ Move \/ Finish
DiscardLate == [][sample = "stale" => sample' # "applied"]_sample
Exclusive == readers = {} \/ (permitted /\ readers = {source})
Disclosed == (notice = ("poll" \in readers)) /\ (notice => visible)
ValidSession == /\ (confirmed => readers \cap Events # {})
                /\ (source \in {"manual","pill"} => readers = {})
                /\ interval \in 200..5000 /\ interval % 100 = 0
=============================================================================
