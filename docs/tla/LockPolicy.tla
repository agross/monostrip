----------------------------- MODULE LockPolicy -----------------------------
EXTENDS Integers
VARIABLES prefs, visibility, importance, result
Levels == {-1, 0, 1}
Overrides == Levels \cup {-1000}
Policies == BOOLEAN \X BOOLEAN \X BOOLEAN
Inputs == Levels \X Overrides \X Overrides

Hidden(p,v,i) == ~p[1] \/ (~p[3] /\ i < 3) \/ \E n \in 1..3 : v[n] = -1
Sensitive(p,v) == (~p[2] /\ v[1] = 0) \/ v[2] = 0 \/ v[3] = 0
Decision(p,v,i) ==
    IF Hidden(p,v,i) THEN "HIDE"
    ELSE IF Sensitive(p,v) THEN "REDACT" ELSE "SHOW"

Init == /\ prefs \in Policies /\ visibility \in Inputs /\ importance \in {2,3}
        /\ result = Decision(prefs,visibility,importance)
Next == /\ prefs' \in Policies
        /\ UNCHANGED <<visibility,importance>>
        /\ result' = Decision(prefs',visibility,importance)
NeverExposeSecret == (\E n \in 1..3 : visibility[n] = -1) => result = "HIDE"
RespectPolicy == result # "HIDE" => prefs[1] /\ (prefs[3] \/ importance >= 3)
ProtectPrivate == result = "SHOW" =>
    /\ visibility[2] # 0 /\ visibility[3] # 0
    /\ (prefs[2] \/ visibility[1] = 1)
=============================================================================
