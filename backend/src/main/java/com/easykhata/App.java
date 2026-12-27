package com.easykhata;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.*;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.userdetails.*;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;

@SpringBootApplication
@EnableJpaRepositories(considerNestedRepositories = true)
public class App {
  public static void main(String[] args) { SpringApplication.run(App.class, args); }

  @Bean PasswordEncoder encoder() { return new BCryptPasswordEncoder(); }

  @Bean SecurityFilterChain security(HttpSecurity http) throws Exception {
    // CSRF is off because credentials travel in a header set by our code, never in a cookie
    return http.csrf(c -> c.disable())
      .authorizeHttpRequests(a -> a
        .requestMatchers("/api/register", "/error").permitAll()
        .requestMatchers("/api/admin/**").hasRole("ADMIN")
        .requestMatchers("/api/my/**").hasRole("CUSTOMER")
        .requestMatchers("/api/**").authenticated()
        .anyRequest().permitAll())
      .httpBasic(b -> b.authenticationEntryPoint((q, r, e) -> r.sendError(401)))
      .build();
  }

  @Bean UserDetailsService users(Domain.Admins admins, Domain.Customers customers) {
    return name -> admins.findByUsername(name)
      .map(a -> User.withUsername(name).password(a.passwordHash).roles("ADMIN").build())
      .or(() -> customers.findByMobile(name)
        .map(c -> User.withUsername(name).password(c.passwordHash).roles("CUSTOMER").build()))
      .orElseThrow(() -> new UsernameNotFoundException("Unknown user"));
  }

  @Bean CommandLineRunner seed(Domain.Admins admins, PasswordEncoder enc, @Value("${app.admin.password}") String pw) {
    return args -> {
      if (admins.findByUsername("admin").isEmpty()) {
        var a = new Domain.Admin();
        a.username = "admin";
        a.passwordHash = enc.encode(pw);
        admins.save(a);
      }
    };
  }
}
