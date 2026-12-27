package com.easykhata;

import java.math.BigDecimal;
import java.util.Map;
import org.slf4j.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;

@Component
public class SmsSender {
  private static final Logger log = LoggerFactory.getLogger(SmsSender.class);
  @Value("${sms.provider:console}") String provider;   // console or fast2sms
  @Value("${sms.route:q}") String route;               // q (testing) or dlt (production)
  @Value("${sms.api-key:}") String apiKey;
  @Value("${sms.sender-id:}") String senderId;
  @Value("${sms.template-id:}") String templateId;     // Fast2SMS DLT "Message ID"
  @Value("${sms.textbee-key:}") String textbeeKey;
  private final RestClient http;

  SmsSender() {
    var f = new SimpleClientHttpRequestFactory();
    f.setConnectTimeout(5000);
    f.setReadTimeout(10000);
    http = RestClient.builder().requestFactory(f).build();
  }

  void sendOtp(String mobile, String code, BigDecimal amount) {
    if (provider.equals("console")) {
      log.info("DEV SMS to {}: OTP {} for Rs {}", mobile, code, amount);
      return;
    }
    if (provider.equals("textbee")) {
      try {
        http.post().uri("https://api.textbee.dev/api/v1/gateway/send-sms")
          .header("x-api-key", textbeeKey).contentType(MediaType.APPLICATION_JSON)
          .body(Map.of("recipients", java.util.List.of("+91" + mobile), "message",
              "Smart Kirana OTP " + code + " for purchase of Rs " + amount.toPlainString() + ". Valid 5 minutes."))
          .retrieve().toBodilessEntity();
        return;
      } catch (Exception e) {
        log.error("TextBee call failed: {}", e.getMessage());
        throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "SMS could not be sent. Try again");
      }
    }
    Map<String, String> body = route.equals("dlt")
      ? Map.of("route", "dlt", "sender_id", senderId, "message", templateId,
               "variables_values", code + "|" + amount.toPlainString(), "numbers", mobile)
      : Map.of("route", "q", "numbers", mobile, "message",
               "Smart Kirana OTP " + code + " for purchase of Rs " + amount.toPlainString() + ". Valid 5 minutes.");
    try {
      Map<?, ?> reply = http.post().uri("https://www.fast2sms.com/dev/bulkV2")
        .header("authorization", apiKey).contentType(MediaType.APPLICATION_JSON)
        .body(body).retrieve().body(Map.class);
      if (reply != null && Boolean.TRUE.equals(reply.get("return"))) return;
      log.error("Fast2SMS rejected the message: {}", reply);
    } catch (Exception e) {
      log.error("Fast2SMS call failed: {}", e.getMessage());
    }
    throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "SMS could not be sent. Try again");
  }
}
