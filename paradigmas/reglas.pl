permitir(activo, vigente).
acceso(A,V) :- permitir(A,V), !, writeln(permitido).
acceso(_,_) :- writeln(denegado).
