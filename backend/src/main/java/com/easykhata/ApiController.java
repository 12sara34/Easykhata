package com.easykhata;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.io.IOException;
import java.math.BigDecimal;
import java.util.*;
import org.springframework.core.io.*;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.*;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api")
public class ApiController {
  record NewCustomer(@NotBlank String name,
      @Pattern(regexp = "[6-9]\\d{9}", message = "Enter a 10-digit mobile number") String mobile,
      @NotBlank @Email String email, @NotBlank String address,
      @Size(min = 8, max = 60, message = "Password needs 8 to 60 characters") @NotNull String password) {}
  record Code(@NotNull String code) {}
  record Amount(@NotNull BigDecimal amount) {}

  private final KhataService service;
  private final Domain.Customers customers;
  private final Domain.Txns txns;
  private final Domain.Payments payments;
  private final PasswordEncoder enc;

  ApiController(KhataService s, Domain.Customers c, Domain.Txns t, Domain.Payments p, PasswordEncoder e) {
    service = s; customers = c; txns = t; payments = p; enc = e;
  }

  private static boolean isAdmin(Authentication a) {
    return a.getAuthorities().stream().anyMatch(g -> g.getAuthority().equals("ROLE_ADMIN"));
  }

  @PostMapping({"/register", "/admin/customers"})
  Domain.Customer register(@Valid @RequestBody NewCustomer in) {
    var c = new Domain.Customer();
    c.name = in.name(); c.mobile = in.mobile(); c.email = in.email(); c.address = in.address();
    c.passwordHash = enc.encode(in.password());
    return customers.save(c);
  }

  @GetMapping("/me")
  Map<String, Object> me(Authentication a) {
    if (isAdmin(a)) return Map.of("role", "ADMIN", "name", "Store admin");
    var c = customers.findByMobile(a.getName()).orElseThrow();
    return Map.of("role", "CUSTOMER", "name", c.name, "mobile", c.mobile, "email", c.email, "address", c.address);
  }

  @GetMapping("/admin/customers") List<Domain.Customer> allCustomers() { return customers.findAll(); }
  @GetMapping("/admin/transactions") List<Domain.Txn> allTxns() { return txns.findAllByOrderByCreatedAtDesc(); }
  @GetMapping("/admin/payments") List<Domain.Payment> allPayments() { return payments.findAllByOrderByPaidAtDesc(); }
  @GetMapping("/my/transactions") List<Domain.Txn> myTxns(Authentication a) {
    return txns.findByCustomerMobileOrderByCreatedAtDesc(a.getName());
  }
  @GetMapping("/my/payments") List<Domain.Payment> myPayments(Authentication a) {
    return payments.findByTxnCustomerMobileOrderByPaidAtDesc(a.getName());
  }

  @PostMapping("/admin/otp")
  Map<String, Long> otp(@RequestParam Long customerId, @RequestParam BigDecimal amount,
      @RequestParam MultipartFile receipt) throws IOException {
    return Map.of("otpId", service.requestOtp(customerId, amount, receipt));
  }
  @PostMapping("/admin/otp/{id}/resend") void resend(@PathVariable Long id) { service.resend(id); }
  @PostMapping("/admin/otp/{id}/verify") Domain.Txn verify(@PathVariable Long id, @Valid @RequestBody Code in) {
    return service.verify(id, in.code());
  }
  @PostMapping("/admin/transactions/{id}/payments") Domain.Payment pay(@PathVariable Long id, @Valid @RequestBody Amount in) {
    return service.pay(id, in.amount());
  }

  @GetMapping("/receipts/{id}")
  ResponseEntity<byte[]> receipt(@PathVariable Long id, Authentication a) {
    var t = txns.findById(id)
      .filter(x -> isAdmin(a) || x.customer.mobile.equals(a.getName()))
      .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Receipt not found"));
    var image = service.receipts.findById(t.receiptFile)
      .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Receipt not found"));
    return ResponseEntity.ok()
      .contentType(t.receiptFile.endsWith(".png") ? MediaType.IMAGE_PNG : MediaType.IMAGE_JPEG).body(image.data);
  }

  @ExceptionHandler(ResponseStatusException.class)
  ResponseEntity<Map<String, String>> status(ResponseStatusException e) {
    return ResponseEntity.status(e.getStatusCode()).body(Map.of("message", String.valueOf(e.getReason())));
  }
  @ExceptionHandler(MethodArgumentNotValidException.class)
  ResponseEntity<Map<String, String>> invalid(MethodArgumentNotValidException e) {
    var f = e.getBindingResult().getFieldErrors().get(0);
    return ResponseEntity.badRequest().body(Map.of("message", f.getField() + ": " + f.getDefaultMessage()));
  }
  @ExceptionHandler(DataIntegrityViolationException.class)
  ResponseEntity<Map<String, String>> duplicate() {
    return ResponseEntity.status(409).body(Map.of("message", "Mobile number or email is already registered"));
  }
}
