-- English app (Fluento): "Learn from anything". A learner gives a PDF, a YouTube link, a video or a photo of
-- notes; the english-study function reads it with Gemini and saves a summary, key words, a quiz and questions
-- for an AI tutor call, in English plus the learner's own language.
-- Applied to the live Sndmart database on 23 Dec 2026 (~05:17 UTC) on the owner's yes.

create table if not exists public.en_studies (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null references auth.users(id) on delete cascade,
  kind text not null check (kind in ('pdf', 'youtube', 'video', 'photo')),
  title text,
  source_url text,                       -- YouTube link only; uploaded files are deleted after reading
  help_language text not null default 'kn-IN',
  level int not null default 0 check (level between 0 and 6),
  status text not null default 'reading' check (status in ('reading', 'ready', 'failed')),
  error text,
  result jsonb,                          -- {title, summary_en, summary_native, points[], words[], quiz[], talk[]}
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now()
);
create index if not exists en_studies_user_time on public.en_studies (user_id, created_at desc);

alter table public.en_studies enable row level security;
-- Learners see and delete only their own. Rows are written only by the server (service role).
create policy en_studies_read_own on public.en_studies for select to authenticated using (user_id = (select auth.uid()));
create policy en_studies_delete_own on public.en_studies for delete to authenticated using (user_id = (select auth.uid()));

-- Private bucket for uploads, one folder per learner ("<user id>/..."). 50 MB per file.
insert into storage.buckets (id, name, public, file_size_limit, allowed_mime_types)
values ('en-study', 'en-study', false, 52428800,
        array['application/pdf', 'image/jpeg', 'image/png', 'image/webp',
              'video/mp4', 'video/3gpp', 'video/webm', 'video/quicktime'])
on conflict (id) do nothing;

create policy en_study_upload_own on storage.objects for insert to authenticated
  with check (bucket_id = 'en-study' and (storage.foldername(name))[1] = (select auth.uid())::text);
create policy en_study_delete_own on storage.objects for delete to authenticated
  using (bucket_id = 'en-study' and (storage.foldername(name))[1] = (select auth.uid())::text);
