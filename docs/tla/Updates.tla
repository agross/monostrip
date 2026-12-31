---------------------------- MODULE Updates ----------------------------
VARIABLES checking, limited, offer, phase, verified, approved, enabled, notice
vars == <<checking, limited, offer, phase, verified, approved, enabled, notice>>
transfer == <<phase, verified, approved>>
versions == {"A", "B"}

Init == /\ checking = FALSE /\ limited = FALSE /\ offer = "none"
        /\ phase = "idle" /\ verified = FALSE /\ approved = FALSE
        /\ enabled \in BOOLEAN /\ notice = "none"

\* Manual and scheduled callers join the same request. Only a successful result can leave a pending alert.
Check == /\ checking = FALSE /\ limited = FALSE /\ checking' = TRUE
         /\ UNCHANGED <<limited, offer, transfer, enabled, notice>>
Success == /\ checking /\ checking' = FALSE /\ limited' \in BOOLEAN
           /\ offer' \in versions \cup {"none"}
           /\ notice' = IF offer' = "none" THEN "none"
                        ELSE IF offer' = offer /\ notice # "none" THEN notice
                        ELSE IF enabled THEN "visible" ELSE "pending"
           /\ UNCHANGED <<transfer, enabled>>
Failure == /\ checking /\ checking' = FALSE /\ limited' \in BOOLEAN
           /\ notice' = IF notice = "pending" THEN "none" ELSE notice
           /\ UNCHANGED <<offer, transfer, enabled>>
Expire == /\ limited /\ limited' = FALSE
          /\ UNCHANGED <<checking, offer, transfer, enabled, notice>>
\* Toggle models the app observing the permission change on resume.
Toggle == /\ enabled' = ~enabled
          /\ notice' = IF notice = "pending" THEN "visible"
                       ELSE IF notice = "visible" THEN "dismissed" ELSE notice
          /\ UNCHANGED <<checking, limited, offer, transfer>>
\* Tapping and swiping both remove the notice without starting a download.
Dismiss == /\ notice = "visible" /\ notice' = "dismissed"
           /\ UNCHANGED <<checking, limited, offer, transfer, enabled>>

\* The transfer pins its selection even if a later check updates the cache.
Request == /\ phase = "idle" /\ offer \in versions /\ phase' = "download"
           /\ UNCHANGED <<checking, limited, offer, verified, approved, enabled, notice>>
Verify == /\ phase = "download" /\ verified' = TRUE /\ phase' = "prompt"
          /\ UNCHANGED <<checking, limited, offer, approved, enabled, notice>>
Confirm == /\ phase = "prompt" /\ approved' = TRUE /\ phase' = "installed"
           /\ offer' = "none" /\ notice' = "none" /\ checking' = FALSE
           /\ UNCHANGED <<verified, limited, enabled>>
Abort == /\ phase \in {"download", "prompt"} /\ phase' = "idle"
         /\ verified' = FALSE /\ UNCHANGED <<checking, limited, offer, approved, enabled, notice>>
Restart == /\ checking' = FALSE /\ phase' = "idle" /\ verified' = FALSE /\ approved' = FALSE
           /\ UNCHANGED <<offer, limited, enabled, notice>>
Next == Restart \/ (phase # "installed" /\ (Check \/ Success \/ Failure \/ Expire \/ Toggle \/ Dismiss
                                          \/ Request \/ Verify \/ Confirm \/ Abort))
Spec == Init /\ [][Next]_vars
RetryGate == limited => checking = FALSE
VerifiedPrompt == phase = "prompt" => verified
ConfirmedUpgrade == phase = "installed" => (verified /\ approved /\ offer = "none")
NoImplicitRetry == phase = "idle" => (verified = FALSE /\ approved = FALSE)
NoticeValid == /\ notice # "none" => offer \in versions
               /\ notice = "visible" => enabled
               /\ notice = "pending" => ~enabled
NotifyOnGrant == [][(notice = "pending" /\ enabled') => notice' = "visible"]_vars
QueueBlocked == [][(Success /\ ~enabled /\ offer' \in versions /\ (offer' # offer \/ notice = "none"))
                   => notice' = "pending"]_vars
NotifyNew == [][(Success /\ enabled /\ offer' \in versions /\ (offer' # offer \/ notice = "none"))
                => notice' = "visible"]_vars
NoRepeat == [][(notice = "dismissed" /\ offer' = offer) => notice' = "dismissed"]_vars
=============================================================================
