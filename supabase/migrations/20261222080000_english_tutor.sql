-- English speaking app: learner profile, AI tutor calls and the mistake notebook.
-- Applied to the live Sndmart database on 22 Dec 2026 (~07:18 UTC) on the owner's yes.

create table if not exists public.en_learners (
  user_id uuid primary key references auth.users(id) on delete cascade,
  help_language text not null default 'kn-IN',
  goal text not null default 'Daily',
  daily_minutes int not null default 10 check (daily_minutes between 1 and 120),
  tutor text not null default 'female' check (tutor in ('female', 'male')),
  level int not null default 0 check (level between 0 and 6),
  step int not null default 1 check (step between 1 and 5),
  plan text not null default 'free' check (plan in ('free', 'starter', 'plus', 'pro')),
  paid_seconds_left int not null default 0 check (paid_seconds_left >= 0),
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now()
);

create table if not exists public.en_calls (
  id bigserial primary key,
  user_id uuid not null references auth.users(id) on delete cascade,
  room text,
  started_at timestamptz not null default now(),
  seconds int not null default 0,
  help_language text,
  level int,
  transcript jsonb not null default '[]',
  corrections jsonb not null default '[]'
);
create index if not exists en_calls_user_time on public.en_calls (user_id, started_at desc);

create table if not exists public.en_mistakes (
  id bigserial primary key,
  user_id uuid not null references auth.users(id) on delete cascade,
  said text not null,
  better text not null,
  why text,
  native_why text,
  times_right int not null default 0,
  created_at timestamptz not null default now()
);
create index if not exists en_mistakes_user_open on public.en_mistakes (user_id, times_right, created_at desc);

alter table public.en_learners enable row level security;
alter table public.en_calls enable row level security;
alter table public.en_mistakes enable row level security;

-- Learners read their own rows. The plan and paid minutes are written only by the server (service role).
create policy en_learners_read_own on public.en_learners for select to authenticated using (user_id = (select auth.uid()));
create policy en_calls_read_own on public.en_calls for select to authenticated using (user_id = (select auth.uid()));
create policy en_mistakes_read_own on public.en_mistakes for select to authenticated using (user_id = (select auth.uid()));

-- Seconds of AI calling the learner has used today (India time). Used by the token function.
create or replace function public.en_seconds_used_today(p_user uuid)
returns int language sql stable security definer set search_path = public as $$
  select coalesce(sum(seconds), 0)::int from public.en_calls
  where user_id = p_user
    and started_at >= (date_trunc('day', now() at time zone 'Asia/Kolkata') at time zone 'Asia/Kolkata');
$$;
revoke all on function public.en_seconds_used_today(uuid) from public, anon, authenticated;
grant execute on function public.en_seconds_used_today(uuid) to service_role;

-- After a call: take the minutes beyond today's free ones from the learner's paid balance.
create or replace function public.en_use_paid_seconds(p_user uuid, p_seconds int)
returns void language sql security definer set search_path = public as $$
  update public.en_learners
     set paid_seconds_left = greatest(0, paid_seconds_left - greatest(p_seconds, 0)), updated_at = now()
   where user_id = p_user;
$$;
revoke all on function public.en_use_paid_seconds(uuid, int) from public, anon, authenticated;
grant execute on function public.en_use_paid_seconds(uuid, int) to service_role;
