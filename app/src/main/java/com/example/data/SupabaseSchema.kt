package com.example.data

object SupabaseSchema {

    const val COMPLETE_SQL_SCHEMA: String = """-- ============================================================================
-- HELPRIDE — COMPLETE SUPABASE POSTGRESQL SCHEMA & STORAGE BUCKETS
-- Run this script in your Supabase Dashboard -> SQL Editor
-- ============================================================================

create extension if not exists "pgcrypto";

-- 1. PLATFORM SETTINGS (Single-row global configuration)
create table if not exists public.platform_settings (
    id smallint primary key default 1 check (id = 1),
    bank_upi_id text not null default 'helpride.ops@hdfcbank',
    bank_account_label text not null default 'HelpRide Operations Account',
    bank_upi_qr_url text,
    commission_percent integer not null default 10 check (commission_percent between 1 and 35),
    search_radius_km integer not null default 10 check (search_radius_km between 5 and 15),
    commission_block_limit_inr numeric(10,2) not null default 300.00,
    admin_pin_hash text,
    updated_at timestamptz not null default now()
);

insert into public.platform_settings (id)
values (1)
on conflict (id) do nothing;

-- 2. SERVICE CATEGORIES & BASE CHARGES
create table if not exists public.service_categories (
    id uuid primary key default gen_random_uuid(),
    name text not null unique,
    description text not null default '',
    icon_key text not null default 'build',
    base_charge_inr numeric(10,2) not null check (base_charge_inr > 0),
    is_active boolean not null default true,
    created_at timestamptz not null default now(),
    updated_at timestamptz not null default now()
);

-- 3. PARTNERS (KYC Verification Queue, Online Status & Cash Commission Auto-Block)
create table if not exists public.partners (
    id uuid primary key default gen_random_uuid(),
    full_name text not null,
    email text,
    phone text not null unique,
    is_student boolean not null default false,
    college_name text not null default '',
    category_name text not null,
    is_online boolean not null default true,
    kyc_status text not null default 'PENDING'
        check (kyc_status in ('PENDING', 'APPROVED', 'REJECTED')),
    rejection_reason text,
    aadhaar_masked text not null,
    aadhaar_doc_url text,
    college_id_doc_url text,
    live_selfie_url text,
    due_commission_balance numeric(10,2) not null default 0.00 check (due_commission_balance >= 0),
    is_auto_blocked boolean generated always as (due_commission_balance > 300.00) stored,
    completed_cash_jobs integer not null default 0,
    completed_upi_jobs integer not null default 0,
    rating_average numeric(3,2) not null default 5.00,
    distance_km numeric(5,2) not null default 2.50,
    created_at timestamptz not null default now(),
    updated_at timestamptz not null default now()
);

create index if not exists idx_partners_kyc_status on public.partners (kyc_status);
create index if not exists idx_partners_due_balance on public.partners (due_commission_balance desc);

-- 4. BOOKINGS (Start OTP, Urgent +Rs 50, Live Monitoring, Ratings & Dispute Control)
create table if not exists public.bookings (
    id uuid primary key default gen_random_uuid(),
    booking_code text not null unique,
    category_id uuid references public.service_categories(id) on delete set null,
    category_name text not null,
    customer_name text not null,
    customer_phone text not null,
    customer_address text not null,
    distance_km numeric(5,2) not null default 3.00,
    partner_id uuid references public.partners(id) on delete set null,
    partner_name text,
    status text not null default 'REQUESTED'
        check (status in ('REQUESTED', 'ASSIGNED', 'IN_PROGRESS', 'AWAITING_PAYMENT', 'STUCK', 'COMPLETED', 'CANCELLED', 'FORCE_CANCELLED')),
    payment_method text not null default 'CASH'
        check (payment_method in ('CASH', 'UPI_ADMIN_QR')),
    base_charge_inr numeric(10,2) not null check (base_charge_inr >= 0),
    urgent_fee_inr numeric(10,2) not null default 0.00 check (urgent_fee_inr >= 0),
    extras_total_inr numeric(10,2) not null default 0.00 check (extras_total_inr >= 0),
    total_bill_inr numeric(10,2) generated always as (base_charge_inr + urgent_fee_inr + extras_total_inr) stored,
    start_otp char(4) not null default '4829',
    otp_verified boolean not null default false,
    commission_percent_applied integer not null default 10,
    rating smallint check (rating between 1 and 5),
    complaint_note text,
    dispute_resolved boolean not null default false,
    created_at timestamptz not null default now(),
    updated_at timestamptz not null default now()
);

create index if not exists idx_bookings_status on public.bookings (status);
create index if not exists idx_bookings_disputes on public.bookings (rating) where rating <= 2 and dispute_resolved = false;

-- 5. ITEMIZED BILL LINE ITEMS (Labour = Commissionable, Spare Parts = 0% Commission)
create table if not exists public.booking_bill_items (
    id uuid primary key default gen_random_uuid(),
    booking_id uuid not null references public.bookings(id) on delete cascade,
    label text not null,
    work_type text not null default 'LABOUR' check (work_type in ('LABOUR', 'SPARE_PARTS')),
    approval_status text not null default 'PENDING' check (approval_status in ('PENDING', 'APPROVED', 'DECLINED')),
    amount_inr numeric(10,2) not null check (amount_inr >= 0),
    created_at timestamptz not null default now()
);

create index if not exists idx_bill_items_booking on public.booking_bill_items (booking_id);

-- 6. CASH COMMISSION LEDGER
create table if not exists public.commission_ledger (
    id uuid primary key default gen_random_uuid(),
    partner_id uuid not null references public.partners(id) on delete cascade,
    partner_name text not null,
    booking_id uuid references public.bookings(id) on delete set null,
    booking_code text,
    entry_type text not null
        check (entry_type in ('CASH_COMMISSION_DEBIT', 'UPI_SETTLEMENT_CREDIT')),
    amount_inr numeric(10,2) not null check (amount_inr > 0),
    balance_after_inr numeric(10,2) not null check (balance_after_inr >= 0),
    reference_note text not null default '',
    created_at timestamptz not null default now()
);

create index if not exists idx_ledger_partner on public.commission_ledger (partner_id, created_at desc);

-- 7. TRIGGER: Auto-apply Cash Commission & enforce ₹300 Auto-Block on new job acceptance
create or replace function public.enforce_partner_job_eligibility()
returns trigger
language plpgsql
as $$
declare
    v_due numeric(10,2);
    v_kyc text;
    v_limit numeric(10,2);
begin
    if new.partner_id is not null and (old.partner_id is distinct from new.partner_id) then
        select due_commission_balance, kyc_status into v_due, v_kyc
        from public.partners where id = new.partner_id;

        select commission_block_limit_inr into v_limit
        from public.platform_settings where id = 1;

        if v_kyc <> 'APPROVED' then
            raise exception 'Partner is not KYC approved';
        end if;

        if v_due > coalesce(v_limit, 300.00) then
            raise exception 'Partner blocked: unpaid cash commission (Rs %) exceeds limit (Rs %)', v_due, v_limit;
        end if;
    end if;
    return new;
end;
$$;

drop trigger if exists trg_enforce_partner_eligibility on public.bookings;
create trigger trg_enforce_partner_eligibility
before insert or update of partner_id on public.bookings
for each row execute function public.enforce_partner_job_eligibility();

create or replace function public.record_cash_job_commission()
returns trigger
language plpgsql
as $$
declare
    v_commission numeric(10,2);
    v_new_balance numeric(10,2);
    v_partner_name text;
begin
    if new.status = 'COMPLETED'
       and old.status is distinct from 'COMPLETED'
       and new.payment_method = 'CASH'
       and new.partner_id is not null then

        v_commission := round((new.base_charge_inr + new.extras_total_inr) * (new.commission_percent_applied / 100.0), 2);

        update public.partners
        set due_commission_balance = due_commission_balance + v_commission,
            completed_cash_jobs = completed_cash_jobs + 1,
            updated_at = now()
        where id = new.partner_id
        returning due_commission_balance, full_name into v_new_balance, v_partner_name;

        insert into public.commission_ledger (
            partner_id, partner_name, booking_id, booking_code,
            entry_type, amount_inr, balance_after_inr, reference_note
        ) values (
            new.partner_id, v_partner_name, new.id, new.booking_code,
            'CASH_COMMISSION_DEBIT', v_commission, v_new_balance,
            'Auto ' || new.commission_percent_applied || '% commission on Cash booking ' || new.booking_code
        );
    end if;
    return new;
end;
$$;

drop trigger if exists trg_record_cash_commission on public.bookings;
create trigger trg_record_cash_commission
after update of status on public.bookings
for each row execute function public.record_cash_job_commission();

-- 8. ROW LEVEL SECURITY (RLS)
alter table public.platform_settings enable row level security;
alter table public.service_categories enable row level security;
alter table public.partners enable row level security;
alter table public.bookings enable row level security;
alter table public.booking_bill_items enable row level security;
alter table public.commission_ledger enable row level security;

-- Starter policies for authenticated / anon client testing (tighten with JWT role claims before public launch)
create policy "Public read platform settings" on public.platform_settings for select using (true);
create policy "Manage platform settings" on public.platform_settings for all using (true) with check (true);

create policy "Public read active categories" on public.service_categories for select using (true);
create policy "Manage service categories" on public.service_categories for all using (true) with check (true);

create policy "Read and manage partners" on public.partners for all using (true) with check (true);
create policy "Read and manage bookings" on public.bookings for all using (true) with check (true);
create policy "Read and manage bill items" on public.booking_bill_items for all using (true) with check (true);
create policy "Read and manage commission ledger" on public.commission_ledger for all using (true) with check (true);

-- 9. SUPABASE STORAGE BUCKETS (KYC Docs & Admin UPI QR)
insert into storage.buckets (id, name, public)
values ('partner-kyc-docs', 'partner-kyc-docs', false)
on conflict (id) do nothing;

insert into storage.buckets (id, name, public)
values ('admin-assets', 'admin-assets', true)
on conflict (id) do nothing;

-- Storage Policies
create policy "Public read admin assets"
on storage.objects for select
using (bucket_id = 'admin-assets');

create policy "Upload admin assets"
on storage.objects for insert
with check (bucket_id = 'admin-assets');

create policy "Update admin assets"
on storage.objects for update
using (bucket_id = 'admin-assets');

create policy "Authenticated access partner KYC docs"
on storage.objects for all
using (bucket_id = 'partner-kyc-docs')
with check (bucket_id = 'partner-kyc-docs');
"""
}
