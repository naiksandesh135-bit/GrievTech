-- Run after migration; raises an exception if an algorithm assertion fails.
do $$ begin
 if abs(public.griev_distance(12.97,77.59,12.97,77.59))>0.001 then raise exception 'zero distance failed'; end if;
 if public.griev_distance(12.97,77.59,12.9701,77.59)>100 then raise exception 'nearby failed'; end if;
 if public.griev_distance(12.97,77.59,12.98,77.59)<100 then raise exception 'far away failed'; end if;
 if public.griev_similarity('Broken streetlight near school','Broken streetlight near school')<>1 then raise exception 'exact match failed'; end if;
 if public.griev_similarity('Broken streetlight','Water leakage')<>0 then raise exception 'unrelated failed'; end if;
 if public.griev_similarity('','')<>0 then raise exception 'empty failed'; end if;
 if public.griev_similarity('Broken streetlight near school','Broken streetlight near park')<0.5 then raise exception 'similar failed'; end if;
end $$;
