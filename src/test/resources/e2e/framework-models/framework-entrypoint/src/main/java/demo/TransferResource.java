package demo;

import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;

@Path("/transfers")
public class TransferResource {

  @POST
  public String transfer() {
    return "ok";
  }
}
