-- Run once in the existing GrievTech Supabase SQL editor. Safe to rerun.
begin;
alter table public.complaints add column if not exists duplicate_of uuid references public.complaints(id) on delete set null;
alter table public.complaints add column if not exists report_count int not null default 1;
create index if not exists grievances_duplicate_idx on public.complaints(duplicate_of);
create index if not exists grievances_candidate_idx on public.complaints(category, created_at) where duplicate_of is null;

-- Haversine distance, metres. Clamp for floating-point rounding.
create or replace function public.griev_distance(a double precision,b double precision,c double precision,d double precision)
returns double precision language sql immutable strict set search_path = '' as $$
 select 12742000 * asin(sqrt(least(1.0, greatest(0.0,
 sin(radians(c-a)/2)^2 + cos(radians(a))*cos(radians(c))*sin(radians(d-b)/2)^2))))
$$;
-- Jaccard similarity of distinct words, including Unicode letters supported by database locale.
create or replace function public.griev_similarity(a text,b text)
returns double precision language sql immutable strict set search_path = '' as $$
 with x as (select distinct w from regexp_split_to_table(lower(a), '[[:space:][:punct:]]+') w where length(w)>2),
 y as (select distinct w from regexp_split_to_table(lower(b), '[[:space:][:punct:]]+') w where length(w)>2),
 common as (select w from x intersect select w from y), all_words as (select w from x union select w from y)
 select coalesce((select count(*) from common)::double precision / nullif((select count(*) from all_words),0),0)
$$;
-- Match only open root complaints in the same category, within 100 m, 30 days,
-- with >= 0.50 word overlap. Serialize insert decisions per category.
create or replace function public.griev_group_before_insert()
returns trigger language plpgsql security definer set search_path = '' as $$
declare parent public.complaints%rowtype;
begin
 new.duplicate_of := null; new.report_count := 1;
 if new.latitude is null or new.longitude is null or new.latitude not between -90 and 90 or new.longitude not between -180 and 180 then return new; end if;
 perform pg_catalog.pg_advisory_xact_lock(pg_catalog.hashtextextended('grievtech:'||new.category,0));
 select c.* into parent from public.complaints c
 where c.duplicate_of is null and c.category=new.category
 and c.status in ('Submitted','Assigned','In Progress') and c.created_at >= now()-interval '30 days'
 and public.griev_distance(new.latitude,new.longitude,c.latitude,c.longitude)<=100
 and public.griev_similarity(new.title||' '||new.description,c.title||' '||c.description)>=0.50
 order by public.griev_similarity(new.title||' '||new.description,c.title||' '||c.description) desc,
 public.griev_distance(new.latitude,new.longitude,c.latitude,c.longitude),c.created_at,c.id limit 1 for update;
 if found then new.duplicate_of:=parent.id; end if;
 return new;
end $$;
drop trigger if exists griev_group_insert on public.complaints;
create trigger griev_group_insert before insert on public.complaints for each row execute function public.griev_group_before_insert();

-- Count each report exactly once; keep child counts available to owners without bypassing RLS in the app.
create or replace function public.griev_recount(root_id uuid)
returns void language plpgsql security definer set search_path = '' as $$
declare n integer;
begin
 if root_id is null then return; end if;
 perform 1 from public.complaints where id=root_id for update;
 select (1+count(*))::integer into n from public.complaints where duplicate_of=root_id;
 update public.complaints set report_count=n where (id=root_id or duplicate_of=root_id) and report_count is distinct from n;
end $$;
create or replace function public.griev_group_count()
returns trigger language plpgsql security definer set search_path = '' as $$
begin
 if tg_op='DELETE' then perform public.griev_recount(old.duplicate_of); return old; end if;
 if tg_op='UPDATE' then
   if old.duplicate_of is not null and new.duplicate_of is null then perform public.griev_recount(new.id); end if;
   if old.duplicate_of is distinct from new.duplicate_of then perform public.griev_recount(old.duplicate_of); end if;
 end if;
 perform public.griev_recount(new.duplicate_of); return new;
end $$;
drop trigger if exists griev_group_count_change on public.complaints;
create trigger griev_group_count_change after insert or delete or update of duplicate_of on public.complaints for each row execute function public.griev_group_count();

-- New reports retain Submitted for existing citizen insert RLS. After insertion,
-- inherit root status; subsequent root status changes propagate to linked reports.
create or replace function public.griev_group_status()
returns trigger language plpgsql security definer set search_path = '' as $$
begin
 if tg_op='INSERT' then
   if new.duplicate_of is not null then
     update public.complaints c set status=p.status from public.complaints p where c.id=new.id and p.id=new.duplicate_of and c.status is distinct from p.status;
   end if;
 elsif new.duplicate_of is null and new.status is distinct from old.status then
   update public.complaints set status=new.status where duplicate_of=new.id and status is distinct from new.status;
 end if;
 return new;
end $$;
drop trigger if exists griev_group_status_change on public.complaints;
drop trigger if exists zz_griev_group_status_change on public.complaints;
create trigger zz_griev_group_status_change after insert or update of status on public.complaints for each row execute function public.griev_group_status();

-- Public tracking returns status only and safe timestamps. Owner/admin also gets
-- name, evidence, address, description and internal notes. No other user's details.
create or replace function public.track_complaint_v2(p_tracking_id text)
returns jsonb language sql stable security definer set search_path = '' as $$
 select jsonb_build_object('result', (
 select jsonb_build_object('tracking_id',c.tracking_id,'category',c.category,
 'title', case when c.user_id=auth.uid() or public.is_admin() then c.title else c.category end,
 'status',c.status,'priority',c.priority,'created_at',c.created_at,'updated_at',c.updated_at,'resolved_at',c.resolved_at,
 'grouped',c.duplicate_of is not null or c.report_count>1,'report_count',c.report_count,
 'description',case when c.user_id=auth.uid() or public.is_admin() then c.description end,
 'address',case when c.user_id=auth.uid() or public.is_admin() then c.address end,
 'submitted_by',case when c.user_id=auth.uid() or public.is_admin() then p.full_name end,
 'media_url',case when c.user_id=auth.uid() or public.is_admin() then c.media_url end,
 'media_type',case when c.user_id=auth.uid() or public.is_admin() then c.media_type end,
 'history',coalesce((select jsonb_agg(jsonb_build_object('status',h.status,'at',h.created_at,
 'note',case when c.user_id=auth.uid() or public.is_admin() then h.note end) order by h.created_at,h.id)
 from public.complaint_status_history h where h.complaint_id=c.id),'[]'::jsonb))
 from public.complaints c join public.profiles p on p.id=c.user_id
 where c.tracking_id=upper(trim(p_tracking_id))));
$$;
revoke all on function public.track_complaint_v2(text) from public;
grant execute on function public.track_complaint_v2(text) to anon, authenticated;
-- Disable old public tracking RPC (it disclosed names and attachments).
-- Preserve the old name as a compatibility wrapper if it exists.
create or replace function public.track_complaint(p_tracking_id text)
returns jsonb language sql stable security definer set search_path = '' as $$
 select public.track_complaint_v2(p_tracking_id)->'result'
$$;
revoke all on function public.track_complaint(text) from public;
grant execute on function public.track_complaint(text) to anon, authenticated;
revoke all on function public.griev_recount(uuid) from public, anon, authenticated;
revoke all on function public.griev_group_before_insert() from public, anon, authenticated;
revoke all on function public.griev_group_count() from public, anon, authenticated;
revoke all on function public.griev_group_status() from public, anon, authenticated;
commit;
