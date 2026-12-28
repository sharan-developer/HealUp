create table departments (
 id bigint primary key auto_increment,
 name varchar(100) not null unique,
 created_at datetime default current_timestamp,
 updated_at datetime default current_timestamp on update current_timestamp
);
create table treatments (
 id bigint primary key auto_increment,
 department bigint not null,
 name varchar(120) not null unique,
 description text not null,
 foreign key (department) references departments(id),
 created_at datetime default current_timestamp,
 updated_at datetime default current_timestamp on update current_timestamp
);
create table users (
 id bigint primary key auto_increment,
 email varchar(180) not null unique,
 password varchar(100) not null,
 name varchar(120) not null,
 role varchar(20) not null,
 phone varchar(25),
 dob date,
 active boolean not null default true,
 revision int not null default 0,
 created_at datetime default current_timestamp,
 updated_at datetime default current_timestamp on update current_timestamp
);
create table doctors (
 id bigint primary key auto_increment,
 user_id bigint not null unique,
 department bigint not null,
 specialty varchar(100) not null,
 qualification varchar(120) not null,
 experience int not null,
 fee decimal(10,2) not null,
 photo int not null default 0,
 foreign key (user_id) references users(id),
 foreign key (department) references departments(id),
 created_at datetime default current_timestamp,
 updated_at datetime default current_timestamp on update current_timestamp
);
create table schedules (
 id bigint primary key auto_increment,
 doctor bigint not null,
 weekday int not null,
 start_time time not null,
 end_time time not null,
 minutes int not null,
 unique(doctor,weekday),
 foreign key (doctor) references users(id),
 created_at datetime default current_timestamp,
 updated_at datetime default current_timestamp on update current_timestamp
);
create table breaks (
 id bigint primary key auto_increment,
 schedule_id bigint not null,
 start_time time not null,
 end_time time not null,
 foreign key (schedule_id) references schedules(id),
 created_at datetime default current_timestamp,
 updated_at datetime default current_timestamp on update current_timestamp
);
create table policy (
 id bigint primary key auto_increment,
 annual int not null,
 consecutive int not null,
 created_at datetime default current_timestamp,
 updated_at datetime default current_timestamp on update current_timestamp
);
create table leave_requests (
 id bigint primary key auto_increment,
 doctor bigint not null,
 starts date not null,
 ends date not null,
 reason text not null,
 status varchar(24) not null,
 remarks text,
 index(doctor,starts,ends),
 foreign key (doctor) references users(id),
 created_at datetime default current_timestamp,
 updated_at datetime default current_timestamp on update current_timestamp
);
create table appointments (
 id bigint primary key auto_increment,
 doctor bigint not null,
 patient bigint not null,
 treatment bigint not null,
 starts datetime not null,
 ends datetime not null,
 reason text not null,
 status varchar(32) not null,
 ref varchar(50) not null unique,
 occupied datetime generated always as (if(status in ('BOOKED','CHECKED_IN','IN_CONSULTATION'),starts,null)) stored,
 unique(doctor,occupied),
 index(patient,starts),
 index(doctor,starts),
 foreign key (doctor) references users(id),
 foreign key (patient) references users(id),
 foreign key (treatment) references treatments(id),
 created_at datetime default current_timestamp,
 updated_at datetime default current_timestamp on update current_timestamp
);
create table history (
 id bigint primary key auto_increment,
 appointment bigint not null,
 actor bigint not null,
 event varchar(100) not null,
 doctor bigint not null,
 starts datetime not null,
 foreign key (appointment) references appointments(id),
 foreign key (actor) references users(id),
 foreign key (doctor) references users(id),
 created_at datetime default current_timestamp,
 updated_at datetime default current_timestamp on update current_timestamp
);
create table proposals (
 id bigint primary key auto_increment,
 appointment bigint not null,
 doctor bigint not null,
 starts datetime not null,
 status varchar(25) not null,
 foreign key (appointment) references appointments(id),
 foreign key (doctor) references users(id),
 created_at datetime default current_timestamp,
 updated_at datetime default current_timestamp on update current_timestamp
);
create table consultations (
 id bigint primary key auto_increment,
 appointment bigint not null unique,
 symptoms text not null,
 diagnosis text not null,
 notes text not null,
 advice text not null,
 follow_up date,
 foreign key (appointment) references appointments(id),
 created_at datetime default current_timestamp,
 updated_at datetime default current_timestamp on update current_timestamp
);
create table medicines (
 id bigint primary key auto_increment,
 consultation bigint not null,
 name varchar(150) not null,
 dosage varchar(120) not null,
 frequency varchar(120) not null,
 duration varchar(120) not null,
 instructions text not null,
 foreign key (consultation) references consultations(id),
 created_at datetime default current_timestamp,
 updated_at datetime default current_timestamp on update current_timestamp
);
create table payments (
 id bigint primary key auto_increment,
 appointment bigint not null unique,
 amount decimal(10,2) not null,
 method varchar(20) not null,
 paid_at datetime,
 foreign key (appointment) references appointments(id),
 created_at datetime default current_timestamp,
 updated_at datetime default current_timestamp on update current_timestamp
);
create table queue_entries (
 id bigint primary key auto_increment,
 appointment bigint not null unique,
 doctor bigint not null,
 day_of_visit date not null,
 ticket int not null,
 unique(doctor,day_of_visit,ticket),
 foreign key (appointment) references appointments(id),
 foreign key (doctor) references users(id),
 created_at datetime default current_timestamp,
 updated_at datetime default current_timestamp on update current_timestamp
);
create table notifications (
 id bigint primary key auto_increment,
 recipient bigint not null,
 message varchar(250) not null,
 page varchar(50) not null,
 seen boolean not null default false,
 index(recipient,seen),
 foreign key (recipient) references users(id),
 created_at datetime default current_timestamp,
 updated_at datetime default current_timestamp on update current_timestamp
);
create table audit_logs (
 id bigint primary key auto_increment,
 actor bigint not null,
 event varchar(255) not null,
 foreign key (actor) references users(id),
 created_at datetime default current_timestamp,
 updated_at datetime default current_timestamp on update current_timestamp
);
insert into policy(annual,consecutive) values(12,3);
