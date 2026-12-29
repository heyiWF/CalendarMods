package org.mods.themes;

import org.json.JSONObject;
import org.junit.Test;

import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.Signature;
import java.util.Base64;

import static org.junit.Assert.*;

public class WeatherJwtRenewalTest {
    @Test public void signsAgainAfterExpiryWithTheSameKey() throws Exception {
        KeyPair pair = KeyPairGenerator.getInstance("Ed25519").generateKeyPair();
        String key = Base64.getEncoder().encodeToString(pair.getPrivate().getEncoded());
        for (long now : new long[] {1000L, 1960L}) {
            String jwt = QWeatherSigner.token("credential", "developer", "project", key, now);
            String[] parts = jwt.split("\\.");
            assertEquals(3, parts.length);
            assertFalse(jwt.contains("="));
            JSONObject header = decode(parts[0]);
            assertEquals("EdDSA", header.getString("alg"));
            assertEquals("credential", header.getString("kid"));
            JSONObject claims = decode(parts[1]);
            assertEquals("developer", claims.getString("iss"));
            assertEquals("project", claims.getString("sub"));
            assertEquals(now - 30L, claims.getLong("iat"));
            assertEquals(now - 30L + 900L, claims.getLong("exp"));
            Signature verifier = Signature.getInstance("Ed25519");
            verifier.initVerify(pair.getPublic());
            verifier.update((parts[0] + "." + parts[1]).getBytes(StandardCharsets.US_ASCII));
            assertTrue(verifier.verify(Base64.getUrlDecoder().decode(parts[2])));
        }
    }

    private static JSONObject decode(String part) throws Exception {
        return new JSONObject(new String(Base64.getUrlDecoder().decode(part), StandardCharsets.UTF_8));
    }
}
