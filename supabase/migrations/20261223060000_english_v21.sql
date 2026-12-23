-- Fluento 2.1: tutor memory, mistake lessons and article links.
-- Applied live 23 Dec 2026 ~06:06 UTC on the owner's "Live karo".

-- Tutor memory: a two-sentence note per call (written by the tutor agent with the service key).
alter table public.en_calls add column if not exists summary text;
-- Learners can delete their own call records ("Forget" in the app).
create policy en_calls_delete_own on public.en_calls for delete to authenticated using (user_id = (select auth.uid()));

-- Mistake lesson: the learner says a saved mistake the right way; the count goes up only for their own rows.
create or replace function public.en_mistake_practised(p_id bigint)
returns int language sql security definer set search_path = public as $$
  update public.en_mistakes set times_right = least(times_right + 1, 3)
   where id = p_id and user_id = (select auth.uid())
  returning times_right;
$$;
revoke all on function public.en_mistake_practised(bigint) from public, anon;
grant execute on function public.en_mistake_practised(bigint) to authenticated;

-- Learn from anything: news and article links.
alter table public.en_studies drop constraint if exists en_studies_kind_check;
alter table public.en_studies add constraint en_studies_kind_check check (kind in ('pdf', 'youtube', 'video', 'photo', 'article'));
