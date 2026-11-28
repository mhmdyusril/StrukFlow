-- Jalankan script ini di Supabase SQL Editor untuk mengaktifkan Cloud Sync StrukFlow.

create table if not exists public.transactions (
    id uuid primary key,
    user_id uuid not null references auth.users(id) on delete cascade,
    merchant_name text not null,
    amount bigint not null,
    type text not null default 'EXPENSE',
    category text not null,
    transaction_date bigint not null,
    items_json text,
    note text,
    is_deleted boolean not null default false,
    updated_at bigint not null
);

create index if not exists idx_transactions_user_updated
    on public.transactions(user_id, updated_at desc);

alter table public.transactions enable row level security;

create policy "Users can view their own transactions"
    on public.transactions for select
    using (auth.uid() = user_id);

create policy "Users can insert their own transactions"
    on public.transactions for insert
    with check (auth.uid() = user_id);

create policy "Users can update their own transactions"
    on public.transactions for update
    using (auth.uid() = user_id)
    with check (auth.uid() = user_id);

