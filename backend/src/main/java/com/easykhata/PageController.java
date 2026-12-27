package com.easykhata;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class PageController {
  // lets a page refresh on a React route load the app
  @GetMapping({"/customers", "/new", "/transactions", "/payments", "/profile"})
  String page() { return "forward:/index.html"; }
}
