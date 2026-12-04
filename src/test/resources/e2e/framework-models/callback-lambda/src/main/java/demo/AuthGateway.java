package demo;

public class AuthGateway {

  public void complete(AuthCallback callback) {
    callback.onAuthenticated("demo-user");
  }
}
