package com.healup.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "users")
public class Account {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  public Long id;

  public String name, email, password, role, phone;
  public java.time.LocalDate dob;
  public boolean active = true;
  public int revision;
}
