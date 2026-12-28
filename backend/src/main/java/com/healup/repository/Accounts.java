package com.healup.repository;

import com.healup.entity.Account;

public interface Accounts
  extends org.springframework.data.jpa.repository.JpaRepository<Account, Long>
{
  Account findByEmail(String email);
}
