-- CourtPulse v2 Supabase Schema (Organizer-first + Read-Only Web Mode)
-- Run this once in your Supabase Dashboard -> SQL Editor.

-- 1. Players (private per organizer)
create table if not exists public.players (
    id bigserial primary key,
    owner_user_id uuid not null references auth.users (id) on delete cascade,
    local_id bigint not null,
    display_name text not null,
    gender text not null default 'UNSPECIFIED' check (gender in ('MALE', 'FEMALE', 'UNSPECIFIED')),
    elo_tennis integer not null default 1200,
    elo_padel integer not null default 1200,
    matches_played integer not null default 0,
    wins integer not null default 0,
    losses integer not null default 0,
    draws integer not null default 0,
    updated_at timestamptz not null default now(),
    unique (owner_user_id, local_id)
);

-- 2. Completed Matches (private per organizer)
create table if not exists public.matches (
    id bigserial primary key,
    owner_user_id uuid not null references auth.users (id) on delete cascade,
    local_id bigint not null,
    sport text not null check (sport in ('TENNIS', 'PADEL')),
    team_a_name text not null,
    team_b_name text not null,
    winner_team text,
    is_draw boolean not null default false,
    final_score_summary text not null default '0-0',
    format_badge text not null default '',
    duration_seconds bigint not null default 0,
    updated_at timestamptz not null default now(),
    unique (owner_user_id, local_id)
);

-- 3. Live Spectator Rooms (organizer writes, public read-only SELECT)
create table if not exists public.live_rooms (
    room_code text primary key check (char_length(room_code) between 4 and 12),
    owner_user_id uuid not null references auth.users (id) on delete cascade,
    room_type text not null check (room_type in ('MATCH', 'EVENT')),
    title text not null,
    sport text not null check (sport in ('TENNIS', 'PADEL')),
    status text not null default 'LIVE' check (status in ('LIVE', 'COMPLETED')),
    snapshot_json jsonb not null,
    updated_at timestamptz not null default now()
);

create index if not exists idx_live_rooms_updated_at on public.live_rooms (updated_at desc);

-- Enable Row-Level Security (RLS) on every table
alter table public.players enable row level security;
alter table public.matches enable row level security;
alter table public.live_rooms enable row level security;

-- Players: owner-only CRUD
drop policy if exists "players_owner_select" on public.players;
create policy "players_owner_select" on public.players
    for select to authenticated using (auth.uid() = owner_user_id);

drop policy if exists "players_owner_insert" on public.players;
create policy "players_owner_insert" on public.players
    for insert to authenticated with check (auth.uid() = owner_user_id);

drop policy if exists "players_owner_update" on public.players;
create policy "players_owner_update" on public.players
    for update to authenticated using (auth.uid() = owner_user_id) with check (auth.uid() = owner_user_id);

drop policy if exists "players_owner_delete" on public.players;
create policy "players_owner_delete" on public.players
    for delete to authenticated using (auth.uid() = owner_user_id);

-- Matches: owner-only CRUD
drop policy if exists "matches_owner_select" on public.matches;
create policy "matches_owner_select" on public.matches
    for select to authenticated using (auth.uid() = owner_user_id);

drop policy if exists "matches_owner_insert" on public.matches;
create policy "matches_owner_insert" on public.matches
    for insert to authenticated with check (auth.uid() = owner_user_id);

drop policy if exists "matches_owner_update" on public.matches;
create policy "matches_owner_update" on public.matches
    for update to authenticated using (auth.uid() = owner_user_id) with check (auth.uid() = owner_user_id);

drop policy if exists "matches_owner_delete" on public.matches;
create policy "matches_owner_delete" on public.matches
    for delete to authenticated using (auth.uid() = owner_user_id);

-- Live Rooms: zero-login public read-only SELECT, owner-only writes
drop policy if exists "live_rooms_public_read" on public.live_rooms;
create policy "live_rooms_public_read" on public.live_rooms
    for select to anon, authenticated using (true);

drop policy if exists "live_rooms_owner_insert" on public.live_rooms;
create policy "live_rooms_owner_insert" on public.live_rooms
    for insert to authenticated with check (auth.uid() = owner_user_id);

drop policy if exists "live_rooms_owner_update" on public.live_rooms;
create policy "live_rooms_owner_update" on public.live_rooms
    for update to authenticated using (auth.uid() = owner_user_id) with check (auth.uid() = owner_user_id);

drop policy if exists "live_rooms_owner_delete" on public.live_rooms;
create policy "live_rooms_owner_delete" on public.live_rooms
    for delete to authenticated using (auth.uid() = owner_user_id);
