create table platform_account (
    id uuid primary key,
    name varchar(100) not null,
    email varchar(254) unique,
    role varchar(16) not null check (role in ('ADMIN', 'STUDENT', 'LEGACY')),
    password_hash varchar(255),
    check ((role = 'LEGACY' and email is null and password_hash is null)
        or (role <> 'LEGACY' and email is not null and password_hash is not null))
);

-- Preserve anonymous history without creating a login or assigning it to any owner.
insert into platform_account(id, name, role)
    select student_id, 'Legacy anonymous student', 'LEGACY' from guest_session;
alter table attempt drop constraint attempt_student_id_fkey;
alter table attempt add constraint attempt_account_fk foreign key (student_id) references platform_account(id);

create table workspace (
    id uuid primary key,
    owner_id uuid not null unique references platform_account(id),
    name varchar(100) not null
);

alter table assignment add column workspace_id uuid references workspace(id);
alter table assignment add constraint assignment_workspace_required check (workspace_id is not null) not valid;
create index assignment_workspace_idx on assignment(workspace_id);
create index attempt_assignment_idx on attempt(assignment_id);

create table membership (
    workspace_id uuid not null references workspace(id),
    student_id uuid not null references platform_account(id),
    removed_at timestamptz,
    cleanup_pending boolean not null default false,
    primary key (workspace_id, student_id),
    check (removed_at is not null or not cleanup_pending)
);
create index membership_student_idx on membership(student_id) where removed_at is null;
create index membership_cleanup_idx on membership(removed_at) where cleanup_pending;

create table account_session (
    token_hash varchar(64) primary key,
    account_id uuid not null references platform_account(id),
    expires_at timestamptz not null
);
create index account_session_expiry_idx on account_session(expires_at);

create table account_throttle (
    bucket varchar(100) primary key,
    expires_at timestamptz not null,
    count integer not null
);
create index account_throttle_expiry_idx on account_throttle(expires_at);
