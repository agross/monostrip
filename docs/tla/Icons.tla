------------------------------ MODULE Icons --------------------------------
EXTENDS Naturals, Sequences
VARIABLES input, row, originals, capacity, locked
\* Each ID represents a user/package pair. 0 is self, 1 and 2 are the same package in personal and work.
Items == [id: 0..2, suppressed: BOOLEAN, glyph: {"original","fallback","missing"}]
         \cup [id: {2}, suppressed: BOOLEAN, glyph: {"profileOriginal"}]
Recovered(x) == x.glyph \in {"original", "profileOriginal"}
Init == /\ input \in Items \X Items \X Items
        /\ locked \in BOOLEAN /\ row = <<>> /\ originals \in BOOLEAN /\ capacity \in 0..2
Ids(s) == {s[n].id : n \in 1..Len(s)}
Accept(x) == /\ x.id # 0 /\ ~(locked /\ x.id = 2) /\ ~x.suppressed /\ x.id \notin Ids(row)
             /\ x.glyph # "missing" /\ (~originals \/ Recovered(x))
             /\ Len(row) < capacity
Consume == /\ input # <<>>
           /\ row' = IF Accept(Head(input)) THEN Append(row,Head(input)) ELSE row
           /\ input' = Tail(input) /\ UNCHANGED <<originals,capacity,locked>>
Next == Consume \/ (input = <<>> /\ UNCHANGED <<input,row,originals,capacity,locked>>)
Private == locked => 2 \notin Ids(row)
Fits == Len(row) <= capacity
Unique == \A i,j \in 1..Len(row) : i # j => row[i].id # row[j].id
Eligible == \A i \in 1..Len(row) :
    /\ row[i].id > 0 /\ ~row[i].suppressed /\ row[i].glyph # "missing"
    /\ (originals => Recovered(row[i]))
=============================================================================
