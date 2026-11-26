create table guest_session (
    id uuid primary key,
    student_id uuid not null unique,
    mode varchar(16) not null check (mode in ('STUDENT', 'ADMIN')),
    created_at timestamptz not null
);

create table assignment (
    id uuid primary key,
    current_revision_id uuid not null
);

create table assignment_revision (
    id uuid primary key,
    assignment_id uuid not null references assignment(id),
    title varchar(160) not null,
    description text not null,
    material text not null,
    topic varchar(80) not null,
    difficulty varchar(16) not null check (difficulty in ('EASY', 'MEDIUM', 'HARD')),
    kind varchar(16) not null check (kind in ('THEORY', 'PRACTICAL')),
    estimated_minutes integer not null check (estimated_minutes between 6 and 1440),
    template_id varchar(160),
    published boolean not null,
    unique (assignment_id, id)
);

alter table assignment add constraint assignment_current_revision_fk
    foreign key (id, current_revision_id) references assignment_revision(assignment_id, id)
    deferrable initially deferred;

create table question (
    id uuid primary key,
    revision_id uuid not null references assignment_revision(id),
    question_key uuid not null,
    position integer not null,
    prompt text not null,
    kind varchar(24) not null check (kind in ('MULTIPLE_CHOICE', 'SHORT_ANSWER')),
    correct_answer text not null,
    points integer not null check (points between 1 and 1000),
    unique (revision_id, question_key),
    unique (revision_id, position)
);

create table question_option (
    question_id uuid not null references question(id),
    position integer not null,
    option_text varchar(500) not null,
    primary key (question_id, position)
);

create table attempt (
    id uuid primary key,
    student_id uuid not null references guest_session(student_id),
    assignment_id uuid not null,
    revision_id uuid not null,
    started_at timestamptz not null,
    completed_at timestamptz,
    score integer check (score >= 0),
    foreign key (assignment_id, revision_id) references assignment_revision(assignment_id, id),
    unique (student_id, assignment_id)
);

create table attempt_answer (
    attempt_id uuid not null references attempt(id),
    question_key uuid not null,
    answer varchar(4000) not null,
    primary key (attempt_id, question_key)
);

create table lab_record (
    attempt_id uuid primary key references attempt(id),
    slot_id varchar(160),
    lab_status varchar(16),
    student_status varchar(16),
    target_status varchar(16),
    pending_operation varchar(16),
    command_id uuid,
    check ((command_id is null) = (pending_operation is null))
);

