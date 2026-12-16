alter table workspace drop constraint workspace_owner_id_key;
alter table workspace add column deleted_at timestamptz;
create index workspace_active_owner_idx on workspace(owner_id) where deleted_at is null;

create table workspace_topic (
    workspace_id uuid not null references workspace(id),
    name varchar(80) not null,
    primary key (workspace_id, name)
);

alter table assignment add column topic_name varchar(80);
alter table assignment add column deleted_at timestamptz;

-- Register existing current topics per workspace. Keep revision labels and anonymous records intact.
update assignment a
set topic_name = translate(regexp_replace(btrim(r.topic), ' +', ' ', 'g'),
                           'abcdefghijklmnopqrstuvwxyz', 'ABCDEFGHIJKLMNOPQRSTUVWXYZ')
from assignment_revision r
where r.id = a.current_revision_id and a.workspace_id is not null;

insert into workspace_topic(workspace_id, name)
select distinct workspace_id, topic_name from assignment where workspace_id is not null;

alter table assignment add constraint assignment_topic_fk
    foreign key (workspace_id, topic_name) references workspace_topic(workspace_id, name);
alter table assignment add constraint assignment_topic_lifecycle
    check (workspace_id is null or ((deleted_at is null) = (topic_name is not null)));
create index assignment_topic_idx on assignment(workspace_id, topic_name) where topic_name is not null;
