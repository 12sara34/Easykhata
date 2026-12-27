package com.easykhata;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.*;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.UUID;
import javax.imageio.ImageIO;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

@Service
public class KhataService {
  private final SecureRandom random = new SecureRandom();
  private final Domain.Customers customers;
  private final Domain.Otps otps;
  private final Domain.Txns txns;
  private final Domain.Payments payments;
  private final PasswordEncoder enc;
  private final SmsSender sms;
  final Domain.Receipts receipts;

  KhataService(Domain.Customers c, Domain.Otps o, Domain.Txns t, Domain.Payments p, PasswordEncoder e, SmsSender m, Domain.Receipts r) {
    receipts = r;
    sms = m;
    customers = c; otps = o; txns = t; payments = p; enc = e;
  }

  static ResponseStatusException bad(String message) {
    return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
  }

  private static void checkAmount(BigDecimal a) {
    if (a == null || a.signum() <= 0 || a.scale() > 2 || a.compareTo(new BigDecimal("1000000")) > 0)
      throw bad("Enter an amount from 0.01 to 10,00,000 with at most 2 decimals");
  }

  @Transactional
  public Long requestOtp(Long customerId, BigDecimal amount, MultipartFile receipt) throws IOException {
    checkAmount(amount);
    var customer = customers.findById(customerId).orElseThrow(() -> bad("Customer not found"));
    String type = String.valueOf(receipt.getContentType());
    try (var in = receipt.getInputStream()) {
      if (!(type.equals("image/jpeg") || type.equals("image/png")) || ImageIO.read(in) == null)
        throw bad("Upload a JPG or PNG receipt");
    }
    var otp = new Domain.Otp();
    otp.customer = customer;
    otp.amount = amount;
    otp.receiptFile = UUID.randomUUID() + (type.equals("image/png") ? ".png" : ".jpg");
    var image = new Domain.Receipt();
    image.id = otp.receiptFile;
    image.data = receipt.getBytes();
    receipts.save(image);
    send(otp);
    return otps.save(otp).id;
  }

  @Transactional
  public void resend(Long id) {
    var otp = open(id);
    if (otp.sentAt.plusSeconds(30).isAfter(LocalDateTime.now())) throw bad("Wait 30 seconds before resending");
    if (otp.resends >= 3) throw bad("Resend limit reached. Start a new purchase");
    otp.resends++;
    send(otp);
  }

  // noRollbackFor keeps the failed-attempt count when a wrong code is rejected
  @Transactional(noRollbackFor = ResponseStatusException.class)
  public Domain.Txn verify(Long id, String code) {
    var otp = open(id);
    if (otp.expiresAt.isBefore(LocalDateTime.now())) throw bad("OTP expired. Resend a new one");
    if (!enc.matches(code, otp.codeHash)) {
      otp.attempts++;
      throw bad("Wrong OTP. Attempts left: " + (3 - otp.attempts));
    }
    otp.used = true;
    var t = new Domain.Txn();
    t.customer = otp.customer;
    t.amount = otp.amount;
    t.receiptFile = otp.receiptFile;
    return txns.save(t);
  }

  @Transactional
  public Domain.Payment pay(Long txnId, BigDecimal amount) {
    checkAmount(amount);
    var t = txns.lock(txnId).orElseThrow(() -> bad("Transaction not found"));
    if (amount.compareTo(t.amount.subtract(t.paid)) > 0) throw bad("Payment is more than the balance due");
    t.paid = t.paid.add(amount);
    t.status = t.paid.compareTo(t.amount) == 0 ? Domain.Status.PAID : Domain.Status.PARTIALLY_PAID;
    var p = new Domain.Payment();
    p.txn = t;
    p.amount = amount;
    return payments.save(p);
  }

  private Domain.Otp open(Long id) {
    var otp = otps.lock(id).orElseThrow(() -> bad("OTP request not found"));
    if (otp.used) throw bad("This OTP was already used");
    if (otp.attempts >= 3) throw bad("Too many wrong attempts. Start a new purchase");
    return otp;
  }

  private void send(Domain.Otp otp) {
    String code = String.format("%06d", random.nextInt(1_000_000));
    otp.codeHash = enc.encode(code);
    otp.sentAt = LocalDateTime.now();
    otp.expiresAt = otp.sentAt.plusMinutes(5);
    sms.sendOtp(otp.customer.mobile, code, otp.amount);
  }
}
