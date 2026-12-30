---------------------------- MODULE Updates ----------------------------
VARIABLES checking, limited, offer, phase, verified, approved
vars == <<checking, limited, offer, phase, verified, approved>>

Init == /\ checking = FALSE /\ limited = FALSE /\ offer = FALSE
        /\ phase = "idle" /\ verified = FALSE /\ approved = FALSE

\* Manual and scheduled callers join the same request. Offline failure keeps the cache.
Check == /\ checking = FALSE /\ limited = FALSE /\ checking' = TRUE
         /\ UNCHANGED <<limited, offer, phase, verified, approved>>
Finish == /\ checking /\ checking' = FALSE
          /\ \/ /\ limited' = FALSE /\ offer' \in BOOLEAN
             \/ /\ limited' \in BOOLEAN /\ UNCHANGED offer
          /\ UNCHANGED <<phase, verified, approved>>
Expire == /\ limited /\ limited' = FALSE
          /\ UNCHANGED <<checking, offer, phase, verified, approved>>

\* The transfer pins its selection even if a later check updates the cache.
Request == /\ phase = "idle" /\ offer /\ phase' = "download"
           /\ UNCHANGED <<checking, limited, offer, verified, approved>>
Verify == /\ phase = "download" /\ verified' = TRUE /\ phase' = "prompt"
          /\ UNCHANGED <<checking, limited, offer, approved>>
Confirm == /\ phase = "prompt" /\ approved' = TRUE /\ phase' = "installed"
           /\ offer' = FALSE /\ checking' = FALSE /\ UNCHANGED <<verified, limited>>
Abort == /\ phase \in {"download", "prompt"} /\ phase' = "idle"
         /\ verified' = FALSE /\ UNCHANGED <<checking, limited, offer, approved>>
Restart == /\ checking' = FALSE /\ phase' = "idle" /\ verified' = FALSE /\ approved' = FALSE
           /\ UNCHANGED <<offer, limited>>
Next == Restart \/ (phase # "installed" /\ (Check \/ Finish \/ Expire \/ Request \/ Verify \/ Confirm \/ Abort))
Spec == Init /\ [][Next]_vars
RetryGate == limited => checking = FALSE
VerifiedPrompt == phase = "prompt" => verified
ConfirmedUpgrade == phase = "installed" => (verified /\ approved /\ offer = FALSE)
NoImplicitRetry == phase = "idle" => (verified = FALSE /\ approved = FALSE)
=============================================================================