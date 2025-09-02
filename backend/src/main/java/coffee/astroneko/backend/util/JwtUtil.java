package coffee.astroneko.backend.util;

import coffee.astroneko.backend.config.JwtProperties;
import io.jsonwebtoken.*;
import io.jsonwebtoken.security.Keys;
import java.util.Date;
import javax.crypto.SecretKey;
import org.springframework.stereotype.Component;

@Component
public class JwtUtil {

  private final JwtProperties jwtProperties;

  public JwtUtil(JwtProperties jwtProperties) {
    this.jwtProperties = jwtProperties;
  }

  private SecretKey getSigningKey() {
    return Keys.hmacShaKeyFor(jwtProperties.getSecret().getBytes());
  }

  public String generateJwtToken(String email, String role, Long userId) {
    // Use compact builder with HS256 signature via secret bytes for broader compatibility
    return Jwts.builder()
      .claim("role", role)
      .claim("userId", userId)
      // prefer explicit claims to avoid deprecated convenience setters
      .claim(Claims.SUBJECT, email)
      .claim(Claims.ISSUED_AT, new Date())
      .claim(
        Claims.EXPIRATION,
        new Date((new Date()).getTime() + jwtProperties.getExpiration())
      )
      // choose the signWith(Key) overload so we don't reference the deprecated SignatureAlgorithm
      .signWith(getSigningKey())
      .compact();
  }

  private Claims parseClaims(String token) {
    // Use the modern parser API: verifyWith(...) + parseSignedClaims(...) + getPayload()
    // verifyWith accepts a SecretKey (HMAC) or PublicKey (RSA/EC) as appropriate.
    return Jwts.parser()
      .verifyWith(getSigningKey())
      .build()
      .parseSignedClaims(token)
      .getPayload();
  }

  public String getEmailFromJwtToken(String token) {
    return parseClaims(token).getSubject();
  }

  public String getRoleFromJwtToken(String token) {
    Object val = parseClaims(token).get("role");
    return val != null ? val.toString() : null;
  }

  public Long getUserIdFromJwtToken(String token) {
    Object val = parseClaims(token).get("userId");
    if (val instanceof Number) {
      return ((Number) val).longValue();
    }
    try {
      return Long.valueOf(String.valueOf(val));
    } catch (Exception e) {
      return null;
    }
  }

  public boolean validateJwtToken(String authToken) {
    try {
      parseClaims(authToken);
      return true;
    } catch (MalformedJwtException e) {
      System.err.println("Invalid JWT token: " + e.getMessage());
    } catch (ExpiredJwtException e) {
      System.err.println("JWT token is expired: " + e.getMessage());
    } catch (UnsupportedJwtException e) {
      System.err.println("JWT token is unsupported: " + e.getMessage());
    } catch (IllegalArgumentException e) {
      System.err.println("JWT claims string is empty: " + e.getMessage());
    }
    return false;
  }
}
