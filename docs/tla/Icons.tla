------------------------------ MODULE Icons --------------------------------
EXTENDS Naturals, Sequences
VARIABLES input, row, originals, capacity
\* Each ID represents a user/package pair. 0 is MonoStrip or its overlay alert.
Items == [id: 0..2, suppressed: BOOLEAN, glyph: {"original","fallback","missing"}]
Init == /\ input \in Items \X Items \X Items
        /\ row = <<>> /\ originals \in BOOLEAN /\ capacity \in 0..2
Ids(s) == {s[n].id : n \in 1..Len(s)}
Accept(x) == /\ x.id # 0 /\ ~x.suppressed /\ x.id \notin Ids(row)
             /\ x.glyph # "missing" /\ (~originals \/ x.glyph = "original")
             /\ Len(row) < capacity
Consume == /\ input # <<>>
           /\ row' = IF Accept(Head(input)) THEN Append(row,Head(input)) ELSE row
           /\ input' = Tail(input) /\ UNCHANGED <<originals,capacity>>
Next == Consume \/ (input = <<>> /\ UNCHANGED <<input,row,originals,capacity>>)
Fits == Len(row) <= capacity
Unique == \A i,j \in 1..Len(row) : i # j => row[i].id # row[j].id
Eligible == \A i \in 1..Len(row) :
    /\ row[i].id > 0 /\ ~row[i].suppressed /\ row[i].glyph # "missing"
    /\ (originals => row[i].glyph = "original")
=============================================================================
