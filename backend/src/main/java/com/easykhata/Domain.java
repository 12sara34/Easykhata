package com.easykhata;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.jpa.repository.Query;

public class Domain {
  public enum Status { UNPAID, PARTIALLY_PAID, PAID }

  @Entity(name = "Admin") @Table(name = "admin")
  public static class Admin {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) public Long id;
    @Column(unique = true, nullable = false) public String username;
    @JsonIgnore public String passwordHash;
  }

  @Entity(name = "Customer") @Table(name = "customers")
  public static class Customer {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) public Long id;
    @Column(nullable = false) public String name;
    @Column(unique = true, nullable = false) public String mobile;
    @Column(unique = true, nullable = false) public String email;
    @Column(nullable = false) public String address;
    @JsonIgnore public String passwordHash;
  }

  @Entity(name = "Txn") @Table(name = "transactions")
  public static class Txn {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) public Long id;
    @ManyToOne(optional = false) public Customer customer;
    @Column(nullable = false, precision = 12, scale = 2) public BigDecimal amount;
    @Column(nullable = false, precision = 12, scale = 2) public BigDecimal paid = BigDecimal.ZERO;
    @Enumerated(EnumType.STRING) public Status status = Status.UNPAID;
    @JsonIgnore @Column(nullable = false) public String receiptFile;
    public LocalDateTime createdAt = LocalDateTime.now();
  }

  @Entity(name = "Payment") @Table(name = "payments")
  public static class Payment {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) public Long id;
    @ManyToOne(optional = false) public Txn txn;
    @Column(nullable = false, precision = 12, scale = 2) public BigDecimal amount;
    public LocalDateTime paidAt = LocalDateTime.now();
  }

  @Entity(name = "Otp") @Table(name = "otp_verification")
  public static class Otp {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) public Long id;
    @ManyToOne(optional = false) public Customer customer;
    @Column(precision = 12, scale = 2) public BigDecimal amount;
    public String receiptFile, codeHash;
    public LocalDateTime expiresAt, sentAt;
    public int attempts, resends;
    public boolean used;
  }

  @Entity(name = "Receipt") @Table(name = "receipts")
  public static class Receipt {
    @Id public String id;
    @Lob @Column(columnDefinition = "longblob") public byte[] data;
  }

  public interface Receipts extends JpaRepository<Receipt, String> {}
  public interface Admins extends JpaRepository<Admin, Long> {
    Optional<Admin> findByUsername(String username);
  }
  public interface Customers extends JpaRepository<Customer, Long> {
    Optional<Customer> findByMobile(String mobile);
  }
  public interface Txns extends JpaRepository<Txn, Long> {
    List<Txn> findAllByOrderByCreatedAtDesc();
    List<Txn> findByCustomerMobileOrderByCreatedAtDesc(String mobile);
    @Lock(LockModeType.PESSIMISTIC_WRITE) @Query("select t from Txn t where t.id = ?1")
    Optional<Txn> lock(Long id);
  }
  public interface Payments extends JpaRepository<Payment, Long> {
    List<Payment> findAllByOrderByPaidAtDesc();
    List<Payment> findByTxnCustomerMobileOrderByPaidAtDesc(String mobile);
  }
  public interface Otps extends JpaRepository<Otp, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE) @Query("select o from Otp o where o.id = ?1")
    Optional<Otp> lock(Long id);
  }
}
