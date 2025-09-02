package coffee.astroneko.backend.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * Configuration properties for JWT settings. Exposes keys under prefix "app.jwt" so IDE
 * validation for application.properties recognizes them.
 */
@Component
@ConfigurationProperties(prefix = "app.jwt")
public class JwtProperties {

  /** Secret used to sign JWTs. Application property: app.jwt.secret */
  private String secret = "mySecretKey";

  /** Expiration in milliseconds. Application property: app.jwt.expiration */
  private int expiration = 7200000; // 2 hours

  public String getSecret() {
    return secret;
  }

  public void setSecret(String secret) {
    this.secret = secret;
  }

  public int getExpiration() {
    return expiration;
  }

  public void setExpiration(int expiration) {
    this.expiration = expiration;
  }
}
