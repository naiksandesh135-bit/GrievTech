-- Run as project owner in SQL Editor, ideally on a test database.
-- Requires two existing citizen profiles. No permanent rows: always ROLLBACK.
-- Do not replace ROLLBACK with COMMIT. No real evidence or citizen content is used.
begin;
do $$
declare
  u1 uuid; u2 uuid;
  root_id uuid; child_id uuid; distant_id uuid; different_id uuid; unrelated_id uuid; later_id uuid;
  root_tracking text; child_tracking text;
  tag text := replace(gen_random_uuid()::text,'-','');
  sample text; tracked jsonb;
begin
  select id into u1 from public.profiles where role='citizen' order by id limit 1;
  select id into u2 from public.profiles where role='citizen' and id<>u1 order by id limit 1;
  if u1 is null or u2 is null then raise exception 'Need two existing citizen test profiles'; end if;
  sample := 'test'||tag||' defect'||tag||' road'||tag;
  -- owner-run fixture inserts validate the real triggers, not direct citizen RLS writes.
  insert into public.complaints(user_id,category,title,description,latitude,longitude)
    values(u1,'Road',sample,sample,12.97,77.59) returning id,tracking_id into root_id,root_tracking;
  insert into public.complaints(user_id,category,title,description,latitude,longitude)
    values(u2,'Road',sample,sample,12.9701,77.59) returning id,tracking_id into child_id,child_tracking;
  if root_tracking is null or child_tracking is null or root_tracking=child_tracking then raise exception 'Tracking IDs failed'; end if;
  if not exists(select 1 from public.complaints where id=root_id and duplicate_of is null and report_count=2) then raise exception 'Root count failed'; end if;
  if not exists(select 1 from public.complaints where id=child_id and duplicate_of=root_id and report_count=2 and user_id=u2) then raise exception 'Child grouping failed'; end if;
  insert into public.complaints(user_id,category,title,description,latitude,longitude)
    values(u2,'Road',sample,sample,12.98,77.59) returning id into distant_id;
  insert into public.complaints(user_id,category,title,description,latitude,longitude)
    values(u2,'Water',sample,sample,12.97,77.59) returning id into different_id;
  insert into public.complaints(user_id,category,title,description,latitude,longitude)
    values(u2,'Road','unrelated'||tag,'unrelated'||tag,12.97,77.59) returning id into unrelated_id;
  if exists(select 1 from public.complaints where id in (distant_id,different_id,unrelated_id) and duplicate_of is not null) then raise exception 'False grouping'; end if;
  update public.complaints set status='Assigned' where id=root_id;
  update public.complaints set status='In Progress' where id=root_id;
  update public.complaints set status='Resolved' where id=root_id;
  if not exists(select 1 from public.complaints where id=child_id and status='Resolved' and resolved_at is not null) then raise exception 'Status synchronization failed'; end if;
  if (select count(distinct status) from public.complaint_status_history where complaint_id=child_id and status in ('Submitted','Assigned','In Progress','Resolved')) <> 4 then raise exception 'History failed'; end if;
  insert into public.complaints(user_id,category,title,description,latitude,longitude)
    values(u2,'Road',sample,sample,12.97,77.59) returning id into later_id;
  if exists(select 1 from public.complaints where id=later_id and duplicate_of is not null) then raise exception 'Resolved root matched'; end if;
  -- Simulate request claims for RPC privacy logic. This is not an RLS role test.
  perform set_config('request.jwt.claim.sub',u1::text,true);
  perform set_config('request.jwt.claims',jsonb_build_object('sub',u1,'role','authenticated')::text,true);
  tracked := public.track_complaint_v2(root_tracking)->'result';
  if tracked->>'description' is distinct from sample or tracked->>'status' is distinct from 'Resolved' then raise exception 'Owner tracking failed'; end if;
  tracked := public.track_complaint_v2(child_tracking)->'result';
  if tracked->>'description' is not null or tracked->>'submitted_by' is not null then raise exception 'Non-owner privacy failed'; end if;
  perform set_config('request.jwt.claim.sub','',true);
  perform set_config('request.jwt.claims','{}',true);
  tracked := public.track_complaint_v2(root_tracking)->'result';
  if tracked->>'tracking_id' is distinct from root_tracking or tracked->>'description' is not null or tracked->>'submitted_by' is not null or tracked->>'media_url' is not null then raise exception 'Public tracking failed'; end if;
  if public.track_complaint_v2('NOT-A-TRACKING-ID')->'result' is distinct from 'null'::jsonb then raise exception 'Unknown tracking failed'; end if;
  raise notice 'Phase 5/6 integration assertions passed; rolling back test data.';
end $$;
rollback;
