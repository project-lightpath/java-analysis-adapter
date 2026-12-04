package demo;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class TransferController {

  @GetMapping("/transfers")
  public String transfers() {
    return "ok";
  }
}
