create table if not exists person (
    id        bigint generated always as identity primary key,
    name      varchar(40)  not null unique,
    password  varchar(200) not null,              -- salted and hashed, never the password itself
    keeper    boolean      not null default false, -- keepers check new entries before everyone sees them
    joined    timestamp    not null default current_timestamp
);

create table if not exists session (
    token     char(64)  primary key,              -- a hash: a stolen copy of the database cannot be used to sign in
    person_id bigint    not null references person on delete cascade,
    expires   timestamp not null
);

-- One row for each different pattern. Turning or flipping a kolam does not make a new row.
create table if not exists kolam (
    id        bigint generated always as identity primary key,
    code      varchar(500) not null unique,
    layout    varchar(100) not null,
    style     varchar(6)   not null check (style in ('NER', 'IDUKKU')),
    dots      int not null,
    crossings int not null,
    lines     int not null,
    turns     int not null,
    mirrors   int not null
);
create index if not exists kolam_by_layout on kolam (layout);

-- One row for each time somebody wrote a kolam down. Two people can record the same pattern
-- under different names, and that is exactly what a notebook like this should show.
create table if not exists entry (
    id          bigint generated always as identity primary key,
    kolam_id    bigint not null references kolam,
    code        varchar(500) not null,            -- the way up it was drawn this time
    name        varchar(80),
    name_tamil  varchar(80),
    source      varchar(10) not null check (source in ('told', 'seen', 'photo', 'published', 'own', 'starter', 'random')),
    citation    varchar(400),
    taught_by   varchar(80),
    relation    varchar(60),
    credit      varchar(8) not null default 'none' check (credit in ('name', 'relation', 'none')),
    place       varchar(80),
    district    varchar(60),
    learnt      varchar(40),
    occasion    varchar(60),
    notes       varchar(2000),
    strokes     varchar(8000),                    -- the order the hand moved in, if someone recorded it
    added_by    bigint references person on delete set null,
    added       timestamp not null default current_timestamp,
    status      varchar(8) not null default 'waiting' check (status in ('waiting', 'shown', 'returned')),
    reply       varchar(300)                      -- what the keeper said when sending it back
);
create index if not exists entry_by_kolam on entry (kolam_id);
create index if not exists entry_by_district on entry (district);

create table if not exists photo (
    entry_id  bigint primary key references entry on delete cascade,
    jpeg      blob not null,
    credit    varchar(200)
);
